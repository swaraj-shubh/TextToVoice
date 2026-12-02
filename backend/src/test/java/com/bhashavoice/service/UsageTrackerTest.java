package com.bhashavoice.service;

import com.bhashavoice.config.UsageProperties;
import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsageTrackerTest {
    @TempDir Path dir;

    private UsageTracker tracker(String budget, long maxTranslate, long maxTts) {
        UsageProperties p = new UsageProperties(new BigDecimal(budget), 2000, 2500, maxTranslate, maxTts, 10,
                new BigDecimal("2.0"), new BigDecimal("2.0"), dir.resolve("usage.json").toString());
        return new UsageTracker(p, new ObjectMapper());
    }

    @Test
    void costIsTwoRupeesPerThousandChars() {
        UsageTracker t = tracker("80", 20000, 20000);
        assertThat(t.cost(UsageTracker.Kind.TTS, 1000)).isEqualByComparingTo("2.00");
        assertThat(t.cost(UsageTracker.Kind.TRANSLATION, 1)).isEqualByComparingTo("0.002");
    }

    @Test
    void reservationsAccumulateAndReportRemainingBudget() {
        UsageTracker t = tracker("80", 20000, 20000);
        t.reserve(UsageTracker.Kind.TRANSLATION, 1000);
        t.reserve(UsageTracker.Kind.TTS, 500);
        var s = t.snapshot();
        assertThat(s.translationChars()).isEqualTo(1000);
        assertThat(s.ttsChars()).isEqualTo(500);
        assertThat(s.apiRequests()).isEqualTo(2);
        assertThat(s.totalCostInr()).isEqualByComparingTo("3.00");
        assertThat(s.remainingInr()).isEqualByComparingTo("77.00");
        assertThat(s.limitReached()).isFalse();
    }

    @Test
    void rejectsRequestThatWouldExceedBudgetWithoutRecordingIt() {
        UsageTracker t = tracker("1", 20000, 20000); // ₹1 = 500 chars
        t.reserve(UsageTracker.Kind.TTS, 400);
        assertThatThrownBy(() -> t.reserve(UsageTracker.Kind.TTS, 200))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).code()).isEqualTo(ErrorCode.USAGE_LIMIT_REACHED))
                .hasMessageContaining("would exceed");
        assertThat(t.snapshot().ttsChars()).isEqualTo(400);
    }

    @Test
    void exhaustedBudgetBlocksEverythingWithDemoLimitMessage() {
        UsageTracker t = tracker("1", 20000, 20000);
        t.reserve(UsageTracker.Kind.TTS, 500);
        assertThat(t.limitReached()).isTrue();
        assertThatThrownBy(t::ensureNotExhausted).hasMessage(UsageTracker.LIMIT_REACHED_MESSAGE);
        assertThatThrownBy(() -> t.reserve(UsageTracker.Kind.TRANSLATION, 1))
                .hasMessage(UsageTracker.LIMIT_REACHED_MESSAGE);
    }

    @Test
    void characterCapsAreEnforcedPerService() {
        UsageTracker t = tracker("80", 100, 50);
        t.reserve(UsageTracker.Kind.TRANSLATION, 100);
        assertThatThrownBy(() -> t.reserve(UsageTracker.Kind.TRANSLATION, 1)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> t.reserve(UsageTracker.Kind.TTS, 51)).isInstanceOf(ApiException.class);
        t.reserve(UsageTracker.Kind.TTS, 50);
        assertThat(t.limitReached()).isTrue();
    }

    @Test
    void resizeReconcilesToActualAndRechecksLimits() {
        UsageTracker t = tracker("1", 20000, 20000);
        var r = t.reserve(UsageTracker.Kind.TTS, 100);
        r = t.resize(r, 300);
        assertThat(t.snapshot().ttsChars()).isEqualTo(300);
        assertThat(t.snapshot().apiRequests()).isEqualTo(1);
        var finalR = r;
        assertThatThrownBy(() -> t.resize(finalR, 600)).isInstanceOf(ApiException.class);
        assertThat(t.snapshot().ttsChars()).isEqualTo(300);
    }

    @Test
    void releaseRefundsRejectedCalls() {
        UsageTracker t = tracker("80", 20000, 20000);
        var r = t.reserve(UsageTracker.Kind.TRANSLATION, 700);
        t.release(r);
        var s = t.snapshot();
        assertThat(s.translationChars()).isZero();
        assertThat(s.apiRequests()).isZero();
        assertThat(s.totalCostInr()).isEqualByComparingTo("0");
    }

    @Test
    void usageSurvivesRestart() {
        tracker("80", 20000, 20000).reserve(UsageTracker.Kind.TTS, 1234);
        assertThat(tracker("80", 20000, 20000).snapshot().ttsChars()).isEqualTo(1234);
    }

    @Test
    void corruptUsageFileRefusesToStartInsteadOfResettingBudget() throws Exception {
        Files.writeString(dir.resolve("usage.json"), "{not json");
        assertThatThrownBy(() -> tracker("80", 20000, 20000)).hasMessageContaining("unreadable");
    }
}
