package com.bhashavoice.service;

import com.bhashavoice.config.Language;
import com.bhashavoice.config.UsageProperties;
import com.bhashavoice.dto.SpeechRequest;
import com.bhashavoice.dto.SpeechResponse;
import com.bhashavoice.dto.TranslateRequest;
import com.bhashavoice.dto.TranslateResponse;
import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Validates, enforces limits, and orchestrates translate + text-to-speech. Never stores user text. */
@Service
public class SpeechService {
    public static final String AUDIO_CONTENT_TYPE = "audio/wav";

    private final SarvamClient sarvam;
    private final UsageTracker usage;
    private final RateLimiter rateLimiter;
    private final AudioStore audioStore;
    private final UsageProperties limits;

    public SpeechService(SarvamClient sarvam, UsageTracker usage, RateLimiter rateLimiter,
                         AudioStore audioStore, UsageProperties limits) {
        this.sarvam = sarvam;
        this.usage = usage;
        this.rateLimiter = rateLimiter;
        this.audioStore = audioStore;
        this.limits = limits;
    }

    public TranslateResponse translate(TranslateRequest req) {
        Language src = language(req.sourceLanguage());
        Language tgt = language(req.targetLanguage());
        if (src == tgt) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Source and target languages must be different.");
        }
        String text = req.text().strip();
        int chars = checkInput(text);
        guard();
        return new TranslateResponse(translateTracked(text, chars, src, tgt), src.code(), tgt.code());
    }

    public SpeechResponse generate(SpeechRequest req) {
        Language src = language(req.sourceLanguage());
        Language tgt = language(req.targetLanguage());
        String voice = voice(req.voice(), tgt);
        double pace = req.speed() == null ? 1.0 : req.speed();
        String text = req.text().strip();
        int chars = checkInput(text);
        guard();

        boolean needsTranslation = src != tgt;
        // Reserve the estimated cost of BOTH calls before making either, so we never translate and then
        // discover there is no budget left for speech. TTS is estimated at the input length, then resized.
        UsageTracker.Reservation ttsHold = usage.reserve(UsageTracker.Kind.TTS, chars);
        String spoken;
        try {
            spoken = needsTranslation ? translateTracked(text, chars, src, tgt) : text;
        } catch (RuntimeException e) {
            usage.release(ttsHold);
            throw e;
        }

        int spokenChars = count(spoken);
        if (spokenChars > limits.maxTtsCharsPerRequest()) {
            usage.release(ttsHold);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.TEXT_TOO_LONG,
                    "The translation is " + spokenChars + " characters, but speech supports at most "
                            + limits.maxTtsCharsPerRequest() + ". Please use shorter text.");
        }
        UsageTracker.Reservation ttsActual;
        try {
            ttsActual = usage.resize(ttsHold, spokenChars);
        } catch (ApiException e) {
            usage.release(ttsHold);
            throw e;
        }

        byte[] wav;
        try {
            wav = sarvam.textToSpeech(spoken, tgt, voice, pace);
        } catch (SarvamException e) {
            if (e.notBilled()) usage.release(ttsActual);
            throw e;
        }
        String id = audioStore.put(wav);
        return new SpeechResponse(spoken, src.code(), tgt.code(), voice, id,
                "/api/speech/audio/" + id, AUDIO_CONTENT_TYPE, wav.length);
    }

    private String translateTracked(String text, int chars, Language src, Language tgt) {
        UsageTracker.Reservation r = usage.reserve(UsageTracker.Kind.TRANSLATION, chars);
        try {
            return sarvam.translate(text, src, tgt);
        } catch (SarvamException e) {
            if (e.notBilled()) usage.release(r);
            throw e;
        }
    }

    /** Cheap checks that make no paid call: key present, budget left, rate limit. */
    private void guard() {
        if (!sarvam.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.API_KEY_MISSING,
                    "The server has no Sarvam API key configured.");
        }
        usage.ensureNotExhausted();
        rateLimiter.acquire();
    }

    private int checkInput(String text) {
        int chars = count(text);
        if (chars == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Text is required.");
        }
        if (chars > limits.maxInputChars()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.TEXT_TOO_LONG,
                    "Text is too long. Maximum is " + limits.maxInputChars() + " characters.");
        }
        return chars;
    }

    private static Language language(String code) {
        return Language.fromCode(code).orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                ErrorCode.UNSUPPORTED_LANGUAGE, "Unsupported language: " + sanitize(code)));
    }

    private static String voice(String requested, Language tgt) {
        if (requested == null || requested.isBlank()) return tgt.defaultVoice();
        if (!tgt.voices().contains(requested)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_VOICE,
                    "That voice is not available for " + tgt.displayName() + ".");
        }
        return requested;
    }

    static int count(String s) {
        return s.codePointCount(0, s.length());
    }

    private static String sanitize(String s) {
        String clean = s.replaceAll("[^A-Za-z-]", "");
        return clean.substring(0, Math.min(10, clean.length()));
    }
}
