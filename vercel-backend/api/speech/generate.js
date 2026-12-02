import { route, sendJson } from '../../lib/http.js';
import { generate } from '../../lib/speech.js';

export default route('POST', async (req, res, body) => sendJson(res, 200, await generate(body)));
