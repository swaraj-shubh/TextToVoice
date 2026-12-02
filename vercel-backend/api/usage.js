import { route, sendJson } from '../lib/http.js';
import { snapshot } from '../lib/usage.js';

export default route('GET', async (req, res) => sendJson(res, 200, await snapshot()));
