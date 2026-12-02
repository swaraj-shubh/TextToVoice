import { saveAudio } from './audio.js';
import { limits } from './config.js';
import { ApiError } from './http.js';
import { findLanguage } from './languages.js';
import * as sarvam from './sarvam.js';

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

const requireKey = () => {
  if (!sarvam.isConfigured()) throw new ApiError(503, 'API_KEY_MISSING', 'The server has no Sarvam API key configured.');
};

export async function translate(body) {
  const src = language(body.sourceLanguage, 'Source');
  const tgt = language(body.targetLanguage, 'Target');
  if (src === tgt) throw bad('Source and target languages must be different.');
  const { t } = text(body);
  requireKey();
  return { translatedText: await sarvam.translate(t, src.code, tgt.code), sourceLanguage: src.code, targetLanguage: tgt.code };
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
  const { t } = text(body);
  requireKey();

  const spoken = src !== tgt ? await sarvam.translate(t, src.code, tgt.code) : t;
  const spokenChars = count(spoken);
  if (spokenChars > limits().maxTtsCharsPerRequest) {
    throw new ApiError(422, 'TEXT_TOO_LONG', `The translation is ${spokenChars} characters, but speech supports at most ${limits().maxTtsCharsPerRequest}. Please use shorter text.`);
  }
  const wav = await sarvam.textToSpeech(spoken, tgt.code, voice, pace);
  const audioUrl = await saveAudio(wav);
  return {
    translatedText: spoken, sourceLanguage: src.code, targetLanguage: tgt.code, voice,
    audioId: audioUrl.split('/').pop().replace('.wav', ''), audioUrl, contentType: 'audio/wav', sizeBytes: wav.length,
  };
}
