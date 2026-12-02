import { limits, UNITS } from './config.js';
import { ApiError } from './http.js';
import { redis, unavailable } from './redis.js';

export const LIMIT_REACHED_MESSAGE = 'Demo usage limit reached. No further API requests will be made.';
const KEY = 'bhashavoice:usage';

// Atomically applies a delta to the counters, refusing (and changing nothing) if `enforce` is set and the
// result would break the budget or a character cap. Returns {ok, wasAlreadyAtLimit, totalUnits}.
const ADJUST = `
local v = redis.call('HMGET', KEYS[1], 'tc', 'sc', 'tcost', 'scost')
local tc, sc, tcost, scost = tonumber(v[1]) or 0, tonumber(v[2]) or 0, tonumber(v[3]) or 0, tonumber(v[4]) or 0
local isT = ARGV[1] == 'T'
local dChars, dCost, dReq = tonumber(ARGV[2]), tonumber(ARGV[3]), tonumber(ARGV[4])
local budget, maxT, maxS = tonumber(ARGV[5]), tonumber(ARGV[6]), tonumber(ARGV[7])
local total = tcost + scost
local atLimit = (total >= budget or tc >= maxT or sc >= maxS) and 1 or 0
local ntc, nsc = tc, sc
local ntcost, nscost = tcost, scost
if isT then ntc = tc + dChars; ntcost = tcost + dCost else nsc = sc + dChars; nscost = scost + dCost end
if ARGV[8] == '1' and (ntcost + nscost > budget or ntc > maxT or nsc > maxS) then
  return {0, atLimit, total}
end
redis.call('HSET', KEYS[1], 'tc', ntc, 'sc', nsc, 'tcost', ntcost, 'scost', nscost)
redis.call('HINCRBY', KEYS[1], 'reqs', dReq)
return {1, atLimit, ntcost + nscost}
`;

const cost = (kind, chars) => {
  const l = limits();
  const per1000 = kind === 'T' ? l.translatePer1000Units : l.ttsPer1000Units;
  return Math.ceil((per1000 * chars) / 1000);
};

async function adjust(kind, dChars, dCost, dReq, enforce) {
  const l = limits();
  try {
    const [ok, atLimit, total] = await redis().eval(
      ADJUST, [KEY],
      [kind, dChars, dCost, dReq, l.budgetUnits, l.maxTranslationChars, l.maxTtsChars, enforce ? 1 : 0],
    );
    return { ok: ok === 1, atLimit: atLimit === 1, total };
  } catch (e) {
    if (e instanceof ApiError) throw e;
    console.error('Redis error:', e?.name);
    throw unavailable();
  }
}

function refuse(r) {
  if (r.atLimit) throw new ApiError(403, 'USAGE_LIMIT_REACHED', LIMIT_REACHED_MESSAGE);
  const left = Math.max(0, limits().budgetUnits - r.total);
  const rupees = (Math.floor(left / 100) / 100).toFixed(2);
  throw new ApiError(403, 'USAGE_LIMIT_REACHED',
    `This request would exceed the remaining demo allowance (₹${rupees} left). Try shorter text.`);
}

/** kind: 'T' (translation) or 'S' (speech). A reservation counts as spent immediately. */
export async function reserve(kind, chars) {
  const r = { kind, chars, cost: cost(kind, chars) };
  const res = await adjust(kind, r.chars, r.cost, 1, true);
  if (!res.ok) refuse(res);
  return r;
}

/** Re-price a reservation to its real size; throws (leaving it untouched) if that no longer fits. */
export async function resize(r, actualChars) {
  const actual = { kind: r.kind, chars: actualChars, cost: cost(r.kind, actualChars) };
  const res = await adjust(r.kind, actual.chars - r.chars, actual.cost - r.cost, 0, true);
  if (!res.ok) refuse(res);
  return actual;
}

/** Refund a reservation whose request Sarvam rejected (so it was not billed). */
export const release = (r) => adjust(r.kind, -r.chars, -r.cost, -1, false);

export async function snapshot() {
  const l = limits();
  let h;
  try {
    h = (await redis().hgetall(KEY)) ?? {};
  } catch (e) {
    if (e instanceof ApiError) throw e;
    throw unavailable();
  }
  const tc = Number(h.tc ?? 0), sc = Number(h.sc ?? 0);
  const tcost = Number(h.tcost ?? 0), scost = Number(h.scost ?? 0);
  const total = tcost + scost;
  const inr = (u) => Math.round(u) / UNITS;
  return {
    translationChars: tc, ttsChars: sc, apiRequests: Number(h.reqs ?? 0),
    translationCostInr: inr(tcost), ttsCostInr: inr(scost), totalCostInr: inr(total),
    budgetInr: inr(l.budgetUnits), remainingInr: inr(Math.max(0, l.budgetUnits - total)),
    maxTranslationChars: l.maxTranslationChars, maxTtsChars: l.maxTtsChars, maxInputChars: l.maxInputChars,
    limitReached: total >= l.budgetUnits || tc >= l.maxTranslationChars || sc >= l.maxTtsChars,
  };
}

export async function ensureNotExhausted() {
  if ((await snapshot()).limitReached) throw new ApiError(403, 'USAGE_LIMIT_REACHED', LIMIT_REACHED_MESSAGE);
}

/** Global per-minute cap on paid calls. ponytail: fixed window (not sliding), fine for a single-user demo. */
export async function rateLimit() {
  const slot = Math.floor(Date.now() / 60_000);
  let n;
  try {
    const key = `bhashavoice:rl:${slot}`;
    n = await redis().incr(key);
    if (n === 1) await redis().expire(key, 120);
  } catch (e) {
    if (e instanceof ApiError) throw e;
    throw unavailable();
  }
  if (n > limits().requestsPerMinute) {
    throw new ApiError(429, 'RATE_LIMITED', 'Too many requests. Please wait a minute and try again.');
  }
}
