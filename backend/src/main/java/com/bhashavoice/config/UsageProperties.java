package com.bhashavoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** Demo budget and limits. All overridable via environment variables (see application.yml). */
@ConfigurationProperties(prefix = "usage")
public record UsageProperties(
        BigDecimal budgetInr,
        int maxInputChars,
        int maxTtsCharsPerRequest,
        long maxTranslationChars,
        long maxTtsChars,
        int requestsPerMinute,
        BigDecimal translatePricePer1000,
        BigDecimal ttsPricePer1000,
        String storeFile) {
}
