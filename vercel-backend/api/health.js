import { route, sendJson } from '../lib/http.js';
import { isConfigured } from '../lib/sarvam.js';
import { snapshot } from '../lib/usage.js';

// Public (no app key): reveals only whether things are configured, never any value.
export default route('GET', async (req, res) => {
  let usageLimitReached = false, status = 'UP';
  try { usageLimitReached = (await snapshot()).limitReached; } catch { status = 'DEGRADED'; }
  sendJson(res, 200, { status, apiKeyConfigured: isConfigured(), usageLimitReached });
}, { public: true });
