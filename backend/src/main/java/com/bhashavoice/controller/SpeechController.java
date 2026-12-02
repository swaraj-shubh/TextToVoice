package com.bhashavoice.controller;

import com.bhashavoice.dto.SpeechRequest;
import com.bhashavoice.dto.SpeechResponse;
import com.bhashavoice.dto.TranslateRequest;
import com.bhashavoice.dto.TranslateResponse;
import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import com.bhashavoice.service.AudioStore;
import com.bhashavoice.service.SpeechService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SpeechController {
    private final SpeechService speech;
    private final AudioStore audioStore;

    public SpeechController(SpeechService speech, AudioStore audioStore) {
        this.speech = speech;
        this.audioStore = audioStore;
    }

    @PostMapping("/translate")
    public TranslateResponse translate(@Valid @RequestBody TranslateRequest request) {
        return speech.translate(request);
    }

    @PostMapping("/speech/generate")
    public SpeechResponse generate(@Valid @RequestBody SpeechRequest request) {
        return speech.generate(request);
    }

    @GetMapping("/speech/audio/{id:[0-9a-f-]{36}}")
    public ResponseEntity<byte[]> audio(@PathVariable String id) {
        byte[] wav = audioStore.get(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                ErrorCode.AUDIO_NOT_FOUND, "This audio has expired. Please generate it again."));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(SpeechService.AUDIO_CONTENT_TYPE))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("bhashavoice-" + id.substring(0, 8) + ".wav").build().toString())
                .body(wav);
    }
}
