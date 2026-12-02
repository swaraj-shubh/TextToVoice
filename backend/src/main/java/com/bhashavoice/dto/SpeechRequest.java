package com.bhashavoice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpeechRequest(
        @NotBlank(message = "Text is required.") @Size(max = 5000, message = "Text is too long.") String text,
        @NotBlank(message = "Source language is required.") String sourceLanguage,
        @NotBlank(message = "Target language is required.") String targetLanguage,
        /** Optional bulbul:v4-flash voice ID; must be one listed by GET /api/languages for the target language. */
        @Size(max = 64) String voice,
        /** Optional speech pace, 0.5 to 2.0 (Sarvam's documented range). */
        @DecimalMin(value = "0.5", message = "Speed must be at least 0.5.")
        @DecimalMax(value = "2.0", message = "Speed must be at most 2.0.") Double speed) {
}
