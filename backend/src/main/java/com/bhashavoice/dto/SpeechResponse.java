package com.bhashavoice.dto;

/** audioUrl is a short-lived reference: GET it to receive the WAV bytes. */
public record SpeechResponse(
        String translatedText,
        String sourceLanguage,
        String targetLanguage,
        String voice,
        String audioId,
        String audioUrl,
        String contentType,
        int sizeBytes) {
}
