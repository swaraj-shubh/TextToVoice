package com.bhashavoice.controller;

import com.bhashavoice.config.Language;
import com.bhashavoice.dto.HealthResponse;
import com.bhashavoice.dto.LanguageDto;
import com.bhashavoice.dto.LanguagesResponse;
import com.bhashavoice.dto.UsageResponse;
import com.bhashavoice.service.SarvamClient;
import com.bhashavoice.service.UsageTracker;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api")
public class MetaController {
    private final SarvamClient sarvam;
    private final UsageTracker usage;

    public MetaController(SarvamClient sarvam, UsageTracker usage) {
        this.sarvam = sarvam;
        this.usage = usage;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", sarvam.isConfigured(), usage.limitReached());
    }

    /** Every language here works for both translation and speech, so both lists are the same. */
    @GetMapping("/languages")
    public LanguagesResponse languages() {
        List<LanguageDto> all = Arrays.stream(Language.values())
                .map(l -> new LanguageDto(l.code(), l.displayName(), l.nativeName(), l.voices(), l.defaultVoice()))
                .toList();
        return new LanguagesResponse(all, all);
    }

    @GetMapping("/usage")
    public UsageResponse usage() {
        return usage.snapshot();
    }
}
