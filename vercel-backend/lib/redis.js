import { Redis } from '@upstash/redis';
import { ApiError } from './http.js';

let client;
/** Works with the Vercel Marketplace names (KV_REST_API_*) and Upstash's own (UPSTASH_REDIS_REST_*). */
export function redis() {
  if (!client) {
    const url = process.env.KV_REST_API_URL || process.env.UPSTASH_REDIS_REST_URL;
    const token = process.env.KV_REST_API_TOKEN || process.env.UPSTASH_REDIS_REST_TOKEN;
    if (!url || !token) throw unavailable();
    client = new Redis({ url, token });
  }
  return client;
}

// If spending cannot be recorded, it must not happen.
export const unavailable = () =>
  new ApiError(503, 'INTERNAL_ERROR', 'Usage tracking is unavailable, so no API request was made.');
