package com.bhashavoice.app.data;

import java.util.List;

/** JSON shapes of the BhashaVoice backend. Plain fields for Gson. */
public final class Models {
    private Models() { }

    public static class Language {
        public String code;
        public String name;
        public String nativeName;
        public List<String> voices;
        public String defaultVoice;
    }

    public static class LanguagesResponse {
        public List<Language> sourceLanguages;
        public List<Language> targetLanguages;
    }

    public static class TranslateRequest {
        public final String text;
        public final String sourceLanguage;
        public final String targetLanguage;

        public TranslateRequest(String text, String sourceLanguage, String targetLanguage) {
            this.text = text;
            this.sourceLanguage = sourceLanguage;
            this.targetLanguage = targetLanguage;
        }
    }

    public static class TranslateResponse {
        public String translatedText;
    }

    public static class SpeechRequest {
        public final String text;
        public final String sourceLanguage;
        public final String targetLanguage;
        public final String voice;
        public final Double speed;

        public SpeechRequest(String text, String sourceLanguage, String targetLanguage, String voice, Double speed) {
            this.text = text;
            this.sourceLanguage = sourceLanguage;
            this.targetLanguage = targetLanguage;
            this.voice = voice;
            this.speed = speed;
        }
    }

    public static class SpeechResponse {
        public String translatedText;
        public String targetLanguage;
        public String voice;
        public String audioUrl;
    }

    public static class Usage {
        public long translationChars;
        public long ttsChars;
        public long apiRequests;
        public double translationCostInr;
        public double ttsCostInr;
        public double totalCostInr;
        public double budgetInr;
        public double remainingInr;
        public long maxTranslationChars;
        public long maxTtsChars;
        public int maxInputChars;
        public boolean limitReached;
    }

    public static class ApiError {
        public String code;
        public String message;
    }
}
