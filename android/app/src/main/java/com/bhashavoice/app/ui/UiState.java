package com.bhashavoice.app.ui;

import java.io.File;

/** Immutable snapshot of the main screen's result area. */
public final class UiState {
    public final boolean loading;
    public final String loadingText;
    public final String translatedText;
    public final String resultLanguage;   // display name
    public final String resultLanguageCode;
    public final File audioFile;          // null when translate-only
    public final String error;

    private UiState(boolean loading, String loadingText, String translatedText, String resultLanguage,
                    String resultLanguageCode, File audioFile, String error) {
        this.loading = loading;
        this.loadingText = loadingText;
        this.translatedText = translatedText;
        this.resultLanguage = resultLanguage;
        this.resultLanguageCode = resultLanguageCode;
        this.audioFile = audioFile;
        this.error = error;
    }

    public static UiState empty() {
        return new UiState(false, null, null, null, null, null, null);
    }

    public static UiState loading(String text) {
        return new UiState(true, text, null, null, null, null, null);
    }

    public static UiState result(String translated, String language, String code, File audio) {
        return new UiState(false, null, translated, language, code, audio, null);
    }

    public static UiState error(String message) {
        return new UiState(false, null, null, null, null, null, message);
    }

    public boolean hasResult() {
        return translatedText != null;
    }
}
