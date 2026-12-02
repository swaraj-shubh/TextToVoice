import { ApiError } from './http.js';
import { concat, isWav } from './wav.js';

const BASE = process.env.SARVAM_BASE_URL || 'https://api.sarvam.ai';
const TRANSLATE_MODEL = 'sarvam-translate:v1';
const TTS_MODEL = 'bulbul:v4-flash';
const TIMEOUT_MS = 55_000;

// `notBilled: true` means Sarvam definitely rejected the call, so the reserved charge is refunded.
const malformed = () =>
  new ApiError(502, 'MALFORMED_RESPONSE', 'The voice service returned an unexpected response.');

export const isConfigured = () => Boolean(process.env.SARVAM_API_KEY);

export async function translate(text, source, target) {
  const res = await post('/translate', {
    input: text,
    source_language_code: source,
    target_language_code: target,
    model: TRANSLATE_MODEL,
    mode: 'formal', // the only mode sarvam-translate:v1 supports
  });
  if (typeof res.translated_text !== 'string' || !res.translated_text.trim()) throw malformed();
  return res.translated_text;
}

/** Returns WAV bytes (output_audio_codec=wav is requested explicitly and the RIFF header verified). */
export async function textToSpeech(text, language, speaker, pace) {
  const res = await post('/text-to-speech', {
    text, language_code: language, model: TTS_MODEL, speaker, pace, output_audio_codec: 'wav',
  });
  if (!Array.isArray(res.audios) || res.audios.length === 0) throw malformed();
  const clips = res.audios.map((a) => {
    if (typeof a !== 'string') throw malformed();
    const wav = Buffer.from(a, 'base64');
    if (!isWav(wav)) throw malformed();
    return wav;
  });
  try {
    return concat(clips);
  } catch {
    throw malformed();
  }
}

async function post(path, body) {
  const key = process.env.SARVAM_API_KEY;
  if (!key) throw new ApiError(503, 'API_KEY_MISSING', 'The server has no Sarvam API key configured.', { notBilled: true });
  let res;
  try {
    res = await fetch(BASE + path, {
      method: 'POST',
      headers: { 'api-subscription-key': key, 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
  } catch (e) {
    // We cannot know whether Sarvam processed (and billed) it, so the charge is kept.
    if (e?.name === 'TimeoutError') {
      throw new ApiError(504, 'UPSTREAM_TIMEOUT', 'The voice service took too long to respond. Please try again.');
    }
    throw new ApiError(503, 'UPSTREAM_UNAVAILABLE', 'Could not reach the voice service. Please try again later.');
  }
  if (!res.ok) throw await mapError(path, res);
  try {
    return await res.json();
  } catch {
    throw malformed();
  }
}

async function mapError(path, res) {
  const status = res.status;
  let code = 'unknown';
  try { code = (await res.json())?.error?.code ?? 'unknown'; } catch { /* non-JSON body */ }
  // Log status + Sarvam's error code only: never the body (may echo input) or headers (contain the key).
  console.warn(`Sarvam ${path} failed: HTTP ${status} (${code})`);
  const nb = { notBilled: true };
  if (status === 402) return new ApiError(402, 'INSUFFICIENT_CREDITS', 'The Sarvam account has no credits left.', nb);
  if (status === 401 || status === 403) return new ApiError(503, 'INVALID_API_KEY', "The server's Sarvam API key is invalid.", nb);
  if (status === 429) {
    return code === 'seat_budget_exhausted_error'
      ? new ApiError(402, 'INSUFFICIENT_CREDITS', 'The Sarvam spending limit has been reached.', nb)
      : new ApiError(429, 'UPSTREAM_RATE_LIMITED', 'The voice service is busy. Please wait a moment and try again.', nb);
  }
  return status >= 400 && status < 500
    ? new ApiError(502, 'UPSTREAM_REJECTED', 'The voice service could not process this text.', nb)
    : new ApiError(503, 'UPSTREAM_UNAVAILABLE', 'The voice service is temporarily unavailable. Please try again later.');
}
