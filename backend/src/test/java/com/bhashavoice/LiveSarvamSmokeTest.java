package com.bhashavoice;

import com.bhashavoice.dto.SpeechRequest;
import com.bhashavoice.dto.SpeechResponse;
import com.bhashavoice.service.AudioStore;
import com.bhashavoice.service.SpeechService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * REAL Sarvam calls (costs ~₹0.08): one translation + one TTS, audio saved to target/smoke-test.wav.
 * Excluded from normal builds. Run only on purpose:
 *   mvn test -Dgroups=live -DexcludedGroups=none
 * It goes through the real usage limiter, so the spend is recorded in data/usage.json.
 */
@Tag("live")
@SpringBootTest
class LiveSarvamSmokeTest {
    @Autowired SpeechService speech;
    @Autowired AudioStore audio;

    @Test
    void translateAndSpeakHello() throws Exception {
        SpeechResponse r = speech.generate(new SpeechRequest("Hello, how are you?", "en-IN", "hi-IN", null, null));
        System.out.println("Translated: " + r.translatedText());
        byte[] wav = audio.get(r.audioId()).orElseThrow();
        Path out = Path.of("target/smoke-test.wav");
        Files.write(out, wav);
        System.out.println("Saved " + wav.length + " bytes to " + out.toAbsolutePath());
        assertThat(r.translatedText()).isNotBlank();
        assertThat(wav.length).isGreaterThan(44);
    }
}
