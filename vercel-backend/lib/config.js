const num = (name, def) => {
  const v = Number(process.env[name]);
  return Number.isFinite(v) && process.env[name] !== '' && process.env[name] != null ? v : def;
};

// Money is tracked as integers in 1/10,000 rupee so there is no floating-point drift.
export const UNITS = 10_000;

// Defaults are deliberately a bit below the local backend's 80: the Sarvam account is shared with it.
export const limits = () => ({
  budgetUnits: Math.round(num('APP_BUDGET_INR', 70) * UNITS),
  maxInputChars: num('APP_MAX_INPUT_CHARS', 2000),
  maxTtsCharsPerRequest: 2500, // hard API limit of bulbul:v4-flash
  maxTranslationChars: num('APP_MAX_TRANSLATION_CHARS', 20000),
  maxTtsChars: num('APP_MAX_TTS_CHARS', 20000),
  requestsPerMinute: num('APP_REQUESTS_PER_MINUTE', 10),
  translatePer1000Units: Math.round(num('PRICE_TRANSLATE_PER_1000', 2.0) * UNITS),
  ttsPer1000Units: Math.round(num('PRICE_TTS_PER_1000', 2.0) * UNITS),
});
