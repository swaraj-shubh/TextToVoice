package com.bhashavoice.dto;

public record HealthResponse(String status, boolean apiKeyConfigured, boolean usageLimitReached) {
}
