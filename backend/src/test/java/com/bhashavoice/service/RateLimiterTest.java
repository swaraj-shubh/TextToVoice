package com.bhashavoice.service;

import com.bhashavoice.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterTest {
    @Test
    void allowsNPerMinuteThenBlocksUntilWindowSlides() {
        AtomicLong now = new AtomicLong();
        RateLimiter limiter = new RateLimiter(2, now::get);
        limiter.acquire();
        limiter.acquire();
        assertThatThrownBy(limiter::acquire).isInstanceOf(ApiException.class);
        now.addAndGet(60_000_000_000L);
        limiter.acquire();
    }
}
