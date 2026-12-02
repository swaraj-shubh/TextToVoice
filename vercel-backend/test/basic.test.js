import assert from 'node:assert/strict';
import test from 'node:test';
import { concat, isWav } from '../lib/wav.js';
import { generate } from '../lib/speech.js';

test('wav concat keeps one header and all samples', () => {
  const wav = (n) => { const b = Buffer.alloc(44 + n); b.write('RIFF', 0); b.writeUInt32LE(36 + n, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.write('data', 36); b.writeUInt32LE(n, 40); return b; };
  const out = concat([wav(10), wav(6)]);
  assert.ok(isWav(out)); assert.equal(out.length, 44 + 16);
});

test('invalid requests fail before any paid call or storage access', async () => {
  const bad = (body, code) => assert.rejects(generate(body), (e) => e.code === code);
  await bad({ text: 'hi', sourceLanguage: 'xx', targetLanguage: 'hi-IN' }, 'UNSUPPORTED_LANGUAGE');
  await bad({ text: 'hi', sourceLanguage: 'en-IN', targetLanguage: 'hi-IN', voice: 'nope' }, 'INVALID_VOICE');
  await bad({ text: '   ', sourceLanguage: 'en-IN', targetLanguage: 'hi-IN' }, 'VALIDATION_ERROR');
  await bad({ text: 'hi', sourceLanguage: 'en-IN', targetLanguage: 'hi-IN', speed: 5 }, 'VALIDATION_ERROR');
});
