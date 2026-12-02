package com.bhashavoice.dto;

import java.util.List;

public record LanguageDto(String code, String name, String nativeName, List<String> voices, String defaultVoice) {
}
