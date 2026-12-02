package com.bhashavoice;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Builds a tiny valid 16-bit mono PCM WAV for tests. */
public final class TestWav {
    private TestWav() { }

    public static byte[] of(byte... pcm) {
        ByteBuffer b = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(22050).putInt(44100).putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(pcm.length).put(pcm);
        return b.array();
    }
}
