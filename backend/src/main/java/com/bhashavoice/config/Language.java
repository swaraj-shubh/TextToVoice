package com.bhashavoice.config;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Single source of truth for languages. Only languages supported by BOTH
 * sarvam-translate:v1 and bulbul:v4-flash are listed.
 *
 * Voices: female voices only (product choice: a sweet, young female voice). Sarvam's docs give no
 * gender, so each ID was verified by generating a sample and measuring its pitch: all are
 * 187-302 Hz (female range); a known male voice measured 112 Hz. The first voice is the default
 * (highest-pitched warm/conversational one). Punjabi and Tamil have no female v4 Flash persona,
 * and Malayalam/Odia have none at all, so they use female personas from other languages; Sarvam
 * accepts them, and language_code selects the spoken language.
 */
public enum Language {
    ENGLISH("en-IN", "English", "English", "sanchita_en_companion", "neha_en_customer", "shalini_en_companion", "simran_en_customer", "aparna_en_companion"),
    HINDI("hi-IN", "Hindi", "हिन्दी", "ritu_hi_conversation", "kavya_hi_conversational", "simran_hi_conversation", "shreya_hi_conversational"),
    BENGALI("bn-IN", "Bengali", "বাংলা", "roopa_bn_conversational"),
    GUJARATI("gu-IN", "Gujarati", "ગુજરાતી", "pooja_gu_customer", "pooja_gu_conversational"),
    KANNADA("kn-IN", "Kannada", "ಕನ್ನಡ", "suchitra_kn_narration", "chaitra_kn_narration", "chaitra_kn_conversation"),
    MALAYALAM("ml-IN", "Malayalam", "മലയാളം", "shalini_enhi_companion", "simran_enhi_companion", "ishita_enhi_companion"),
    MARATHI("mr-IN", "Marathi", "मराठी", "neha_mr_narration", "rupali_mr_stories", "ishita_mr_conversational"),
    ODIA("od-IN", "Odia", "ଓଡ଼ିଆ", "shalini_enhi_companion", "ishita_enhi_companion", "simran_enhi_companion"),
    PUNJABI("pa-IN", "Punjabi", "ਪੰਜਾਬੀ", "shalini_enhi_companion", "ishita_enhi_companion", "simran_enhi_companion"),
    TAMIL("ta-IN", "Tamil", "தமிழ்", "pooja_te_conversation", "kavitha_te_narration", "shalini_enhi_companion"),
    TELUGU("te-IN", "Telugu", "తెలుగు", "pooja_te_conversation", "kavitha_te_conversation", "kavitha_te_narration");

    private final String code;
    private final String displayName;
    private final String nativeName;
    private final List<String> voices;

    Language(String code, String displayName, String nativeName, String... voices) {
        this.code = code;
        this.displayName = displayName;
        this.nativeName = nativeName;
        this.voices = List.of(voices);
    }

    public String code() { return code; }
    public String displayName() { return displayName; }
    public String nativeName() { return nativeName; }
    public List<String> voices() { return voices; }
    public String defaultVoice() { return voices.get(0); }

    public static Optional<Language> fromCode(String code) {
        return Arrays.stream(values()).filter(l -> l.code.equals(code)).findFirst();
    }
}
