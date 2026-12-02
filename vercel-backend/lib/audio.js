import { randomUUID } from 'node:crypto';
import { del, list, put } from '@vercel/blob';

const TTL_MS = 30 * 60_000;

/** Stores the WAV in Vercel Blob (unguessable URL, no 4.5 MB function-response cap) and returns its URL. */
export async function saveAudio(wav) {
  const blob = await put(`audio/${randomUUID()}.wav`, wav, {
    access: 'public', contentType: 'audio/wav', cacheControlMaxAge: 60,
  });
  await sweep().catch(() => {}); // best-effort; never fail a request over housekeeping
  return blob.url;
}

/** Deletes audio older than 30 minutes (runs on each generate, so no cron job is needed). */
async function sweep() {
  const { blobs } = await list({ prefix: 'audio/', limit: 100 });
  const old = blobs.filter((b) => Date.now() - new Date(b.uploadedAt).getTime() > TTL_MS).map((b) => b.url);
  if (old.length) await del(old);
}
