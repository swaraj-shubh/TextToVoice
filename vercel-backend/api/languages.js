import { route, sendJson } from '../lib/http.js';
import { LANGUAGES } from '../lib/languages.js';

// Every language works for both translation and speech, so both lists are the same.
export default route('GET', (req, res) =>
  sendJson(res, 200, { sourceLanguages: LANGUAGES, targetLanguages: LANGUAGES }));
