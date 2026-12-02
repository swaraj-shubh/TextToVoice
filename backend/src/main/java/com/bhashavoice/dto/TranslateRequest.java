package com.bhashavoice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Hard size cap here; the configurable per-request limit is enforced in the service. */
public record TranslateRequest(
        @NotBlank(message = "Text is required.") @Size(max = 5000, message = "Text is too long.") String text,
        @NotBlank(message = "Source language is required.") String sourceLanguage,
        @NotBlank(message = "Target language is required.") String targetLanguage) {
}
