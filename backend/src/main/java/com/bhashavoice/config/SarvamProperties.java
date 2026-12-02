package com.bhashavoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Sarvam API settings. The key comes only from the SARVAM_API_KEY environment variable / .env. */
@ConfigurationProperties(prefix = "sarvam")
public record SarvamProperties(
        String apiKey,
        String baseUrl,
        String translateModel,
        String ttsModel,
        Duration connectTimeout,
        Duration readTimeout) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Never print the key, even by accident via toString(). */
    @Override
    public String toString() {
        return "SarvamProperties[baseUrl=" + baseUrl + ", apiKey=" + (hasApiKey() ? "***" : "<missing>") + "]";
    }
}
