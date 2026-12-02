package com.bhashavoice.service;

import com.bhashavoice.config.Language;
import com.bhashavoice.config.SarvamProperties;
import com.bhashavoice.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thin REST client for the official Sarvam API (no Java SDK exists).
 * Docs: https://docs.sarvam.ai/api-reference/text/translate-text and /text-to-speech/convert
 */
@Component
public class SarvamClient {
    private static final Logger log = LoggerFactory.getLogger(SarvamClient.class);
    static final String AUTH_HEADER = "api-subscription-key";

    private final RestClient http;
    private final SarvamProperties props;
    private final ObjectMapper mapper;

    public SarvamClient(RestClient sarvamRestClient, SarvamProperties props, ObjectMapper mapper) {
        this.http = sarvamRestClient;
        this.props = props;
        this.mapper = mapper;
    }

    public boolean isConfigured() {
        return props.hasApiKey();
    }

    public String translate(String text, Language source, Language target) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("input", text);
        body.put("source_language_code", source.code());
        body.put("target_language_code", target.code());
        body.put("model", props.translateModel());
        body.put("mode", "formal"); // the only mode sarvam-translate:v1 supports
        JsonNode res = post("/translate", body);
        JsonNode out = res.path("translated_text");
        if (!out.isTextual() || out.asText().isBlank()) throw malformed("translation");
        return out.asText();
    }

    /** Returns WAV bytes (we request output_audio_codec=wav explicitly and verify the RIFF header). */
    public byte[] textToSpeech(String text, Language language, String speaker, double pace) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        body.put("language_code", language.code());
        body.put("model", props.ttsModel());
        body.put("speaker", speaker);
        body.put("pace", pace);
        body.put("output_audio_codec", "wav");
        JsonNode res = post("/text-to-speech", body);
        JsonNode audios = res.path("audios");
        if (!audios.isArray() || audios.isEmpty()) throw malformed("speech");
        List<byte[]> clips = new ArrayList<>();
        for (JsonNode a : audios) {
            if (!a.isTextual()) throw malformed("speech");
            byte[] wav;
            try {
                wav = Base64.getDecoder().decode(a.asText());
            } catch (IllegalArgumentException e) {
                throw malformed("speech");
            }
            if (!WavUtil.isWav(wav)) throw malformed("speech");
            clips.add(wav);
        }
        try {
            return WavUtil.concat(clips);
        } catch (RuntimeException e) {
            throw malformed("speech");
        }
    }

    private JsonNode post(String path, Map<String, Object> body) {
        if (!props.hasApiKey()) {
            throw new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.API_KEY_MISSING,
                    "The server has no Sarvam API key configured.", true);
        }
        String raw;
        try {
            raw = http.post().uri(path)
                    .header(AUTH_HEADER, props.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            throw mapError(path, e);
        } catch (ResourceAccessException e) {
            boolean timeout = hasCause(e, HttpTimeoutException.class);
            log.warn("Sarvam {} unreachable: {}", path, timeout ? "timeout" : e.getClass().getSimpleName());
            // We cannot know whether Sarvam processed (and billed) it, so keep the charge.
            return timeout
                    ? throwEx(HttpStatus.GATEWAY_TIMEOUT, ErrorCode.UPSTREAM_TIMEOUT,
                            "The voice service took too long to respond. Please try again.", false)
                    : throwEx(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.UPSTREAM_UNAVAILABLE,
                            "Could not reach the voice service. Please try again later.", false);
        } catch (RestClientException e) {
            throw malformed(path);
        }
        try {
            return mapper.readTree(raw == null ? "" : raw);
        } catch (Exception e) {
            throw malformed(path);
        }
    }

    private SarvamException mapError(String path, RestClientResponseException e) {
        int status = e.getStatusCode().value();
        String code = errorCode(e.getResponseBodyAsString());
        // Log status + Sarvam's error code only: never the body (may echo input) or headers (contain the key).
        log.warn("Sarvam {} failed: HTTP {} ({})", path, status, code);
        boolean rejected = status >= 400 && status < 500;
        return switch (status) {
            case 402 -> new SarvamException(HttpStatus.PAYMENT_REQUIRED, ErrorCode.INSUFFICIENT_CREDITS,
                    "The Sarvam account has no credits left.", true);
            case 401, 403 -> new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.INVALID_API_KEY,
                    "The server's Sarvam API key is invalid.", true);
            case 429 -> "seat_budget_exhausted_error".equals(code)
                    ? new SarvamException(HttpStatus.PAYMENT_REQUIRED, ErrorCode.INSUFFICIENT_CREDITS,
                            "The Sarvam spending limit has been reached.", true)
                    : new SarvamException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.UPSTREAM_RATE_LIMITED,
                            "The voice service is busy. Please wait a moment and try again.", true);
            default -> rejected
                    ? new SarvamException(HttpStatus.BAD_GATEWAY, ErrorCode.UPSTREAM_REJECTED,
                            "The voice service could not process this text.", true)
                    : new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.UPSTREAM_UNAVAILABLE,
                            "The voice service is temporarily unavailable. Please try again later.", false);
        };
    }

    private String errorCode(String body) {
        try {
            return mapper.readTree(body).path("error").path("code").asText("unknown");
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static SarvamException malformed(String what) {
        return new SarvamException(HttpStatus.BAD_GATEWAY, ErrorCode.MALFORMED_RESPONSE,
                "The voice service returned an unexpected response.", false);
    }

    private static JsonNode throwEx(HttpStatus s, ErrorCode c, String m, boolean notBilled) {
        throw new SarvamException(s, c, m, notBilled);
    }

    private static boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        for (Throwable c = t; c != null; c = c.getCause()) if (type.isInstance(c)) return true;
        return false;
    }
}
