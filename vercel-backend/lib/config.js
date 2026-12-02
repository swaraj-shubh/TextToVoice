// Per-request limits only (no spend tracking on the hosted backend).
export const limits = () => ({
  maxInputChars: Number(process.env.APP_MAX_INPUT_CHARS) || 2000,
  maxTtsCharsPerRequest: 2500, // hard API limit of bulbul:v4-flash
});
