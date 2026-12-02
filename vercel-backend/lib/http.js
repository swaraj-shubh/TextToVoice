import { timingSafeEqual } from 'node:crypto';

/** Error with an HTTP status and an app-level code; serialised as {code, message} like the Java backend. */
export class ApiError extends Error {
  constructor(status, code, message, { notBilled = false } = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.notBilled = notBilled;
  }
}

export const MAX_BODY_BYTES = 32 * 1024;

export function sendJson(res, status, body) {
  res.status(status).setHeader('Content-Type', 'application/json; charset=utf-8').send(JSON.stringify(body));
}

/** Wraps a handler: method check, shared-secret check, JSON body parsing and uniform error output. */
export function route(method, handler, { public: isPublic = false } = {}) {
  return async (req, res) => {
    try {
      if (req.method !== method) throw new ApiError(405, 'VALIDATION_ERROR', 'Method not allowed.');
      if (!isPublic) requireAppKey(req);
      const body = method === 'POST' ? readBody(req) : undefined;
      await handler(req, res, body);
    } catch (e) {
      if (e instanceof ApiError) return sendJson(res, e.status, { code: e.code, message: e.message });
      // Log the error type only: messages may echo request text.
      console.error('Unexpected error:', e?.name);
      sendJson(res, 500, { code: 'INTERNAL_ERROR', message: 'Something went wrong. Please try again.' });
    }
  };
}

/** The app sends X-App-Key; without it, strangers who find the URL could spend the credits. */
function requireAppKey(req) {
  const expected = process.env.APP_KEY;
  if (!expected) throw new ApiError(503, 'INTERNAL_ERROR', 'Server is not configured.');
  const given = Buffer.from(String(req.headers['x-app-key'] ?? ''));
  const want = Buffer.from(expected);
  if (given.length !== want.length || !timingSafeEqual(given, want)) {
    throw new ApiError(401, 'UNAUTHORIZED', 'This app is not authorised to use the server.');
  }
}

function readBody(req) {
  if (Number(req.headers['content-length'] ?? 0) > MAX_BODY_BYTES) {
    throw new ApiError(413, 'PAYLOAD_TOO_LARGE', 'Request body is too large.');
  }
  const body = req.body;
  if (body === null || typeof body !== 'object' || Array.isArray(body)) {
    throw new ApiError(400, 'VALIDATION_ERROR', 'Request body must be valid JSON.');
  }
  return body;
}
