import { route, sendJson } from '../lib/http.js';
import { isConfigured } from '../lib/sarvam.js';

// Public (no app key): reveals only whether the key is configured, never any value.
export default route('GET', (req, res) =>
  sendJson(res, 200, { status: 'UP', apiKeyConfigured: isConfigured(), usageLimitReached: false }), { public: true });
