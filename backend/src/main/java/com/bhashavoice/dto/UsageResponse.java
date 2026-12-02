package com.bhashavoice.dto;

import java.math.BigDecimal;

public record UsageResponse(
        long translationChars,
        long ttsChars,
        long apiRequests,
        BigDecimal translationCostInr,
        BigDecimal ttsCostInr,
        BigDecimal totalCostInr,
        BigDecimal budgetInr,
        BigDecimal remainingInr,
        long maxTranslationChars,
        long maxTtsChars,
        int maxInputChars,
        boolean limitReached) {
}
