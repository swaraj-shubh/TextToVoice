package com.bhashavoice.service;

import com.bhashavoice.config.UsageProperties;
import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.function.LongSupplier;

/** Global sliding-window limit on paid endpoint calls. ponytail: one global window, fine for a single-user demo. */
@Component
public class RateLimiter {
    private static final long WINDOW_NANOS = 60_000_000_000L;

    private final int perMinute;
    private final LongSupplier clock;
    private final ArrayDeque<Long> hits = new ArrayDeque<>();

    @Autowired
    public RateLimiter(UsageProperties props) {
        this(props.requestsPerMinute(), System::nanoTime);
    }

    RateLimiter(int perMinute, LongSupplier clock) {
        this.perMinute = perMinute;
        this.clock = clock;
    }

    public synchronized void acquire() {
        long now = clock.getAsLong();
        while (!hits.isEmpty() && now - hits.peekFirst() >= WINDOW_NANOS) hits.pollFirst();
        if (hits.size() >= perMinute) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMITED,
                    "Too many requests. Please wait a minute and try again.");
        }
        hits.addLast(now);
    }
}
