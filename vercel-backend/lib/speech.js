import { saveAudio } from './audio.js';
import { limits } from './config.js';
import { ApiError } from './http.js';
import { findLanguage } from './languages.js';
import * as sarvam from './sarvam.js';
import * as usage from './usage.js';

const bad = (message, code = 'VALIDATION_ERROR') => new ApiError(400, code, message);
const count = (s) => [...s].length; // code points, like the Java backend

function text(body) {
  if (typeof body.text !== 'string' || !body.text.trim()) throw bad('Text is required.');
  if (body.text.length > 5000) throw bad('Text is too long.');
  const t = body.text.trim();
  const chars = count(t);
  if (chars > limits().maxInputChars) {
    throw bad(`Text is too long. Maximum is ${limits().maxInputChars} characters.`, 'TEXT_TOO_LONG');
  }
  return { t, chars };
}

function language(code, label) {
  if (typeof code !== 'string' || !code.trim()) throw bad(`${label} language is required.`);
  const l = findLanguage(code);
  if (!l) throw bad(`Unsupported language: ${code.replace(/[^A-Za-z-]/g, '').slice(0, 10)}`, 'UNSUPPORTED_LANGUAGE');
  return l;
}

/** Cheap checks that make no paid call: key present, budget left, rate limit. */
async function guard() {
  if (!sarvam.isConfigured()) throw new ApiError(503, 'API_KEY_MISSING', 'The server has no Sarvam API key configured.');
  await usage.ensureNotExhausted();
  await usage.rateLimit();
}

async function translateTracked(t, chars, src, tgt) {
  const r = await usage.reserve('T', chars);
  try {
    return await sarvam.translate(t, src.code, tgt.code);
  } catch (e) {
    if (e.notBilled) await usage.release(r);
    throw e;
  }
}

export async function translate(body) {
  const src = language(body.sourceLanguage, 'Source');
  const tgt = language(body.targetLanguage, 'Target');
  if (src === tgt) throw bad('Source and target languages must be different.');
  const { t, chars } = text(body);
  await guard();
  return { translatedText: await translateTracked(t, chars, src, tgt), sourceLanguage: src.code, targetLanguage: tgt.code };
}

export async function generate(body) {
  const src = language(body.sourceLanguage, 'Source');
  const tgt = language(body.targetLanguage, 'Target');
  let voice = tgt.defaultVoice;
  if (body.voice != null && body.voice !== '') {
    if (typeof body.voice !== 'string' || body.voice.length > 64) throw bad('Invalid voice.');
    if (!tgt.voices.includes(body.voice)) throw bad(`That voice is not available for ${tgt.name}.`, 'INVALID_VOICE');
    voice = body.voice;
  }
  let pace = 1.0;
  if (body.speed != null) {
    if (typeof body.speed !== 'number' || body.speed < 0.5) throw bad('Speed must be at least 0.5.');
    if (body.speed > 2.0) throw bad('Speed must be at most 2.0.');
    pace = body.speed;
  }
  const { t, chars } = text(body);
  await guard();

  // Reserve speech first (at the input length), so we never translate and then find no budget for speech.
  const hold = await usage.reserve('S', chars);
  let spoken;
  try {
    spoken = src !== tgt ? await translateTracked(t, chars, src, tgt) : t;
  } catch (e) {
    await usage.release(hold);
    throw e;
  }

  const spokenChars = count(spoken);
  if (spokenChars > limits().maxTtsCharsPerRequest) {
    await usage.release(hold);
    throw new ApiError(422, 'TEXT_TOO_LONG', `The translation is ${spokenChars} characters, but speech supports at most ${limits().maxTtsCharsPerRequest}. Please use shorter text.`);
  }
  let actual;
  try {
    actual = await usage.resize(hold, spokenChars);
  } catch (e) {
    await usage.release(hold);
    throw e;
  }

  let wav;
  try {
    wav = await sarvam.textToSpeech(spoken, tgt.code, voice, pace);
  } catch (e) {
    if (e.notBilled) await usage.release(actual);
    throw e;
  }
  const audioUrl = await saveAudio(wav);
  return {
    translatedText: spoken, sourceLanguage: src.code, targetLanguage: tgt.code, voice,
    audioId: audioUrl.split('/').pop().replace('.wav', ''), audioUrl, contentType: 'audio/wav', sizeBytes: wav.length,
  };
}
