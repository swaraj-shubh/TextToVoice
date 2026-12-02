package com.bhashavoice.service;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;

/** Minimal RIFF/WAVE helpers for the WAV audio Sarvam returns. */
final class WavUtil {
    private WavUtil() { }

    static boolean isWav(byte[] b) {
        return b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E';
    }

    /** Joins WAV clips of the same format into one (keeps the first clip's fmt chunk). */
    static byte[] concat(List<byte[]> wavs) {
        if (wavs.size() == 1) return wavs.get(0);
        byte[] fmt = chunk(wavs.get(0), "fmt ");
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (byte[] w : wavs) data.writeBytes(chunk(w, "data"));
        byte[] pcm = data.toByteArray();

        ByteBuffer out = ByteBuffer.allocate(12 + 8 + fmt.length + 8 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        out.put("RIFF".getBytes()).putInt(4 + 8 + fmt.length + 8 + pcm.length).put("WAVE".getBytes());
        out.put("fmt ".getBytes()).putInt(fmt.length).put(fmt);
        out.put("data".getBytes()).putInt(pcm.length).put(pcm);
        return out.array();
    }

    /** Body of the named chunk. A streaming-style data size (0 or 0xFFFFFFFF) is clamped to the bytes present. */
    static byte[] chunk(byte[] wav, String id) {
        ByteBuffer b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        int pos = 12;
        while (pos + 8 <= wav.length) {
            String name = new String(wav, pos, 4);
            long size = Integer.toUnsignedLong(b.getInt(pos + 4));
            int start = pos + 8;
            int end = (int) Math.min(wav.length, start + size);
            if (name.equals(id)) {
                if (id.equals("data") && size == 0) end = wav.length;
                return Arrays.copyOfRange(wav, start, end);
            }
            pos = end + (int) (size & 1); // chunks are word-aligned
        }
        throw new IllegalArgumentException("WAV chunk not found: " + id);
    }
}
