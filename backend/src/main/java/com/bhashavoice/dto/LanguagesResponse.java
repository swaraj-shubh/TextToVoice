package com.bhashavoice.dto;

import java.util.List;

public record LanguagesResponse(List<LanguageDto> sourceLanguages, List<LanguageDto> targetLanguages) {
}
