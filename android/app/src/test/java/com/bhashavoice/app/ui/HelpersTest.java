package com.bhashavoice.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.bhashavoice.app.data.AudioSaver;
import com.bhashavoice.app.data.Prefs;

import org.junit.Test;

import java.util.Date;

public class HelpersTest {
    @Test
    public void normalizesBackendUrls() {
        assertEquals("http://192.168.1.20:8080/", Prefs.normalizeUrl(" 192.168.1.20:8080 "));
        assertEquals("https://api.example.com/", Prefs.normalizeUrl("https://api.example.com"));
        assertNull(Prefs.normalizeUrl(""));
        assertNull(Prefs.normalizeUrl("http://"));
    }

    @Test
    public void formatsVoiceNamesAndTimes() {
        assertEquals("Shubh · Customer", MainActivity.prettyVoice("shubh_hi_customer"));
        assertEquals("Shubh", MainActivity.prettyVoice("shubh"));
        assertEquals("1:06", AudioPlayerController.format(65_400));
        assertEquals("0:01", AudioPlayerController.format(600));
        assertEquals("0:00", AudioPlayerController.format(-1));
    }

    @Test
    public void audioFileNameIsDescriptive() {
        String name = AudioSaver.fileName("hi-IN", new Date(0));
        assertEquals(true, name.startsWith("BhashaVoice_hi-IN_") && name.endsWith(".wav"));
    }
}
