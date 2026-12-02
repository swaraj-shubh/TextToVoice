package com.bhashavoice.service;

import com.bhashavoice.TestWav;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WavUtilTest {
    @Test
    void detectsWav() {
        assertThat(WavUtil.isWav(TestWav.of((byte) 1))).isTrue();
        assertThat(WavUtil.isWav("ID3 not a wav".getBytes())).isFalse();
    }

    @Test
    void singleClipIsReturnedUnchanged() {
        byte[] w = TestWav.of((byte) 1, (byte) 2);
        assertThat(WavUtil.concat(List.of(w))).isSameAs(w);
    }

    @Test
    void concatJoinsPcmAndRewritesSizes() {
        byte[] joined = WavUtil.concat(List.of(TestWav.of((byte) 1, (byte) 2), TestWav.of((byte) 3, (byte) 4)));
        assertThat(WavUtil.isWav(joined)).isTrue();
        assertThat(WavUtil.chunk(joined, "data")).containsExactly(1, 2, 3, 4);
        assertThat(joined).hasSize(44 + 4);
    }
}
