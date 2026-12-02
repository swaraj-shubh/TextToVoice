package com.bhashavoice;

import com.bhashavoice.config.Language;
import com.bhashavoice.exception.ErrorCode;
import com.bhashavoice.service.SarvamClient;
import com.bhashavoice.service.SarvamException;
import com.bhashavoice.service.UsageTracker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Full HTTP stack with SarvamClient mocked: no network, no credits. */
@SpringBootTest(properties = {
        "usage.store-file=target/test-usage/usage.json",
        "usage.budget-inr=1",          // ₹1 → tiny so exhaustion is easy to test
        "usage.requests-per-minute=1000"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class ApiEndpointsTest {
    @Autowired MockMvc mvc;
    @MockitoBean SarvamClient sarvam;

    private static final Path USAGE_FILE = Path.of("target/test-usage/usage.json");

    // The Spring context (and so the UsageTracker) is created before @BeforeEach, so clean up around it.
    @BeforeAll
    static void deleteStaleUsageFile() throws Exception {
        Files.deleteIfExists(USAGE_FILE);
    }

    @AfterEach
    void deleteUsageFile() throws Exception {
        Files.deleteIfExists(USAGE_FILE);
    }

    @BeforeEach
    void setUp() {
        when(sarvam.isConfigured()).thenReturn(true);
    }

    private static String speech(String text, String src, String tgt) {
        return "{\"text\":\"" + text + "\",\"sourceLanguage\":\"" + src + "\",\"targetLanguage\":\"" + tgt + "\"}";
    }

    @Test
    void healthAndLanguages() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.apiKeyConfigured").value(true));
        mvc.perform(get("/api/languages")).andExpect(status().isOk())
                .andExpect(jsonPath("$.targetLanguages", hasSize(Language.values().length)))
                .andExpect(jsonPath("$.targetLanguages[1].code").value("hi-IN"))
                .andExpect(jsonPath("$.targetLanguages[1].defaultVoice").value("ritu_hi_conversation"));
    }

    @Test
    void generateTranslatesSpeaksAndServesAudio() throws Exception {
        byte[] wav = TestWav.of((byte) 1, (byte) 2);
        when(sarvam.translate("Hello", Language.ENGLISH, Language.HINDI)).thenReturn("नमस्ते");
        when(sarvam.textToSpeech("नमस्ते", Language.HINDI, "ritu_hi_conversation", 1.0)).thenReturn(wav);

        MvcResult r = mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("Hello", "en-IN", "hi-IN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translatedText").value("नमस्ते"))
                .andExpect(jsonPath("$.contentType").value("audio/wav"))
                .andReturn();
        String url = com.jayway.jsonpath.JsonPath.read(r.getResponse().getContentAsString(), "$.audioUrl");

        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().contentType("audio/wav"))
                .andExpect(content().bytes(wav));

        mvc.perform(get("/api/usage")).andExpect(jsonPath("$.translationChars").value(5))
                .andExpect(jsonPath("$.ttsChars").value(6))
                .andExpect(jsonPath("$.apiRequests").value(2));
    }

    @Test
    void sameLanguageSkipsTranslation() throws Exception {
        when(sarvam.textToSpeech(any(), eq(Language.HINDI), any(), anyDouble())).thenReturn(TestWav.of((byte) 0));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                .content(speech("नमस्ते", "hi-IN", "hi-IN"))).andExpect(status().isOk());
        verify(sarvam, never()).translate(any(), any(), any());
    }

    @Test
    void validationErrors() throws Exception {
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("", "en-IN", "hi-IN")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("Hi", "en-IN", "fr-FR")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNSUPPORTED_LANGUAGE"));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("a".repeat(2001), "en-IN", "hi-IN")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TEXT_TOO_LONG"));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hi\",\"sourceLanguage\":\"en-IN\",\"targetLanguage\":\"hi-IN\",\"voice\":\"nobody\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_VOICE"));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hi\",\"sourceLanguage\":\"en-IN\",\"targetLanguage\":\"hi-IN\",\"speed\":5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/translate").contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/translate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("Hi", "en-IN", "en-IN")))
                .andExpect(status().isBadRequest());
        verifyNoPaidCalls();
    }

    @Test
    void budgetExhaustionBlocksFurtherPaidCalls() throws Exception {
        // ₹1 budget = 500 chars total across both services.
        when(sarvam.translate(any(), any(), any())).thenAnswer(i -> i.getArgument(0));
        when(sarvam.textToSpeech(any(), any(), any(), anyDouble())).thenReturn(TestWav.of((byte) 0));
        String text = "a".repeat(250);
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                .content(speech(text, "en-IN", "hi-IN"))).andExpect(status().isOk());

        clearInvocations(sarvam);
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("more", "en-IN", "hi-IN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USAGE_LIMIT_REACHED"))
                .andExpect(jsonPath("$.message").value(UsageTracker.LIMIT_REACHED_MESSAGE));
        verifyNoPaidCalls();
        mvc.perform(get("/api/health")).andExpect(jsonPath("$.usageLimitReached").value(true));
    }

    @Test
    void requestThatWouldOverspendIsRejectedBeforeAnyCall() throws Exception {
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("a".repeat(300), "en-IN", "hi-IN"))) // 600 chars > ₹1
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USAGE_LIMIT_REACHED"));
        verifyNoPaidCalls();
        mvc.perform(get("/api/usage")).andExpect(jsonPath("$.apiRequests").value(0));
    }

    @Test
    void upstreamRejectionIsRefundedAndReportedSafely() throws Exception {
        when(sarvam.translate(any(), any(), any())).thenThrow(new SarvamException(HttpStatus.PAYMENT_REQUIRED,
                ErrorCode.INSUFFICIENT_CREDITS, "The Sarvam account has no credits left.", true));
        mvc.perform(post("/api/speech/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("Hello", "en-IN", "hi-IN")))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_CREDITS"));
        mvc.perform(get("/api/usage")).andExpect(jsonPath("$.translationChars").value(0))
                .andExpect(jsonPath("$.ttsChars").value(0));
    }

    @Test
    void missingApiKeyIsReportedWithoutCalling() throws Exception {
        when(sarvam.isConfigured()).thenReturn(false);
        mvc.perform(post("/api/translate").contentType(MediaType.APPLICATION_JSON)
                        .content(speech("Hello", "en-IN", "hi-IN")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("API_KEY_MISSING"));
        verifyNoPaidCalls();
    }

    @Test
    void unknownAudioIs404() throws Exception {
        mvc.perform(get("/api/speech/audio/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AUDIO_NOT_FOUND"));
    }

    private void verifyNoPaidCalls() {
        verify(sarvam, never()).translate(any(), any(), any());
        verify(sarvam, never()).textToSpeech(any(), any(), any(), anyDouble());
    }
}
