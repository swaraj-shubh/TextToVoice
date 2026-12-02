package com.bhashavoice.service;

import com.bhashavoice.TestWav;
import com.bhashavoice.config.Language;
import com.bhashavoice.config.SarvamProperties;
import com.bhashavoice.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** All Sarvam responses here are mocked. No network, no credits. */
class SarvamClientTest {
    private static final String BASE = "https://api.sarvam.test";

    private MockRestServiceServer server;

    private SarvamClient client(String key) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        var props = new SarvamProperties(key, BASE, "sarvam-translate:v1", "bulbul:v4-flash",
                Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new SarvamClient(builder.build(), props, new ObjectMapper());
    }

    @Test
    void translateSendsDocumentedRequestAndParsesResponse() {
        SarvamClient c = client("dummy-key-for-mock");
        server.expect(requestTo(BASE + "/translate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-subscription-key", "dummy-key-for-mock"))
                .andExpect(jsonPath("$.input").value("Hello"))
                .andExpect(jsonPath("$.source_language_code").value("en-IN"))
                .andExpect(jsonPath("$.target_language_code").value("hi-IN"))
                .andExpect(jsonPath("$.model").value("sarvam-translate:v1"))
                .andRespond(withSuccess("{\"request_id\":\"r1\",\"translated_text\":\"नमस्ते\",\"source_language_code\":\"en-IN\"}",
                        MediaType.APPLICATION_JSON));
        assertThat(c.translate("Hello", Language.ENGLISH, Language.HINDI)).isEqualTo("नमस्ते");
        server.verify();
    }

    @Test
    void ttsDecodesBase64Wav() {
        SarvamClient c = client("k");
        byte[] wav = TestWav.of((byte) 9, (byte) 9);
        server.expect(requestTo(BASE + "/text-to-speech"))
                .andExpect(jsonPath("$.model").value("bulbul:v4-flash"))
                .andExpect(jsonPath("$.speaker").value("ritu_hi_conversation"))
                .andExpect(jsonPath("$.language_code").value("hi-IN"))
                .andExpect(jsonPath("$.output_audio_codec").value("wav"))
                .andExpect(jsonPath("$.pace").value(1.25))
                .andRespond(withSuccess("{\"request_id\":\"r\",\"audios\":[\"" + Base64.getEncoder().encodeToString(wav) + "\"]}",
                        MediaType.APPLICATION_JSON));
        assertThat(c.textToSpeech("नमस्ते", Language.HINDI, "ritu_hi_conversation", 1.25)).isEqualTo(wav);
    }

    @Test
    void missingKeyMakesNoRequest() {
        SarvamClient c = client("");
        assertThatThrownBy(() -> c.translate("x", Language.ENGLISH, Language.HINDI))
                .isInstanceOfSatisfying(SarvamException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.API_KEY_MISSING);
                    assertThat(e.notBilled()).isTrue();
                });
        server.verify(); // no expectations => any request would have failed
    }

    @Test
    void insufficientCreditsMapsTo402() {
        SarvamClient c = client("k");
        server.expect(requestTo(BASE + "/translate")).andRespond(withStatus(HttpStatus.PAYMENT_REQUIRED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"No credits available.\",\"code\":\"insufficient_quota_error\"}}"));
        assertThatThrownBy(() -> c.translate("x", Language.ENGLISH, Language.HINDI))
                .isInstanceOfSatisfying(SarvamException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.INSUFFICIENT_CREDITS);
                    assertThat(e.status()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
                });
    }

    @Test
    void invalidKeyRateLimitAndServerErrorsAreMapped() {
        SarvamClient c1 = client("k");
        server.expect(requestTo(BASE + "/translate")).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> c1.translate("x", Language.ENGLISH, Language.HINDI))
                .isInstanceOfSatisfying(SarvamException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.INVALID_API_KEY));

        SarvamClient c2 = client("k");
        server.expect(requestTo(BASE + "/translate")).andRespond(withTooManyRequests());
        assertThatThrownBy(() -> c2.translate("x", Language.ENGLISH, Language.HINDI))
                .isInstanceOfSatisfying(SarvamException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.UPSTREAM_RATE_LIMITED));

        SarvamClient c3 = client("k");
        server.expect(requestTo(BASE + "/text-to-speech")).andRespond(withServerError());
        assertThatThrownBy(() -> c3.textToSpeech("x", Language.HINDI, "ritu_hi_conversation", 1))
                .isInstanceOfSatisfying(SarvamException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.UPSTREAM_UNAVAILABLE);
                    assertThat(e.notBilled()).isFalse(); // conservative: keep the charge
                });
    }

    @Test
    void malformedResponsesAreRejected() {
        SarvamClient c = client("k");
        server.expect(requestTo(BASE + "/translate"))
                .andRespond(withSuccess("{\"unexpected\":true}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> c.translate("x", Language.ENGLISH, Language.HINDI))
                .isInstanceOfSatisfying(SarvamException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.MALFORMED_RESPONSE));

        SarvamClient c2 = client("k");
        server.expect(requestTo(BASE + "/text-to-speech"))
                .andRespond(withSuccess("{\"audios\":[\"" + Base64.getEncoder().encodeToString("not audio".getBytes()) + "\"]}",
                        MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> c2.textToSpeech("x", Language.HINDI, "ritu_hi_conversation", 1))
                .isInstanceOfSatisfying(SarvamException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.MALFORMED_RESPONSE));
    }
}
