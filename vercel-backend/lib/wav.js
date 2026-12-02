export const isWav = (b) =>
  b.length >= 12 && b.toString('latin1', 0, 4) === 'RIFF' && b.toString('latin1', 8, 12) === 'WAVE';

/** Body of the named chunk. A streaming-style data size (0 or 0xFFFFFFFF) is clamped to the bytes present. */
export function chunk(wav, id) {
  let pos = 12;
  while (pos + 8 <= wav.length) {
    const name = wav.toString('latin1', pos, pos + 4);
    const size = wav.readUInt32LE(pos + 4);
    const start = pos + 8;
    let end = Math.min(wav.length, start + size);
    if (name === id) {
      if (id === 'data' && size === 0) end = wav.length;
      return wav.subarray(start, end);
    }
    pos = end + (size & 1); // chunks are word-aligned
  }
  throw new Error(`WAV chunk not found: ${id}`);
}

/** Joins WAV clips of the same format into one (keeps the first clip's fmt chunk). */
export function concat(wavs) {
  if (wavs.length === 1) return wavs[0];
  const fmt = chunk(wavs[0], 'fmt ');
  const pcm = Buffer.concat(wavs.map((w) => chunk(w, 'data')));
  const out = Buffer.alloc(12 + 8 + fmt.length + 8 + pcm.length);
  let o = 0;
  o += out.write('RIFF', o, 'latin1');
  o = out.writeUInt32LE(4 + 8 + fmt.length + 8 + pcm.length, o);
  o += out.write('WAVE', o, 'latin1');
  o += out.write('fmt ', o, 'latin1');
  o = out.writeUInt32LE(fmt.length, o);
  o += fmt.copy(out, o);
  o += out.write('data', o, 'latin1');
  o = out.writeUInt32LE(pcm.length, o);
  pcm.copy(out, o);
  return out;
}
