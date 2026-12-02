package com.bhashavoice.service;

import com.bhashavoice.config.UsageProperties;
import com.bhashavoice.dto.UsageResponse;
import com.bhashavoice.exception.ApiException;
import com.bhashavoice.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Hard spending limiter for paid Sarvam calls.
 *
 * Every paid call must first {@link #reserve} its estimated characters. A reservation counts as spent
 * immediately and is persisted to disk, so a crash mid-request can never "forget" spending, and restarting
 * the server never resets the budget. After the call, {@link #resize} adjusts to the real size and
 * {@link #release} refunds a call that Sarvam definitely rejected.
 */
@Service
public class UsageTracker {

    public static final String LIMIT_REACHED_MESSAGE = "Demo usage limit reached. No further API requests will be made.";

    public enum Kind { TRANSLATION, TTS }

    public record Reservation(Kind kind, long chars, BigDecimal cost) { }

    /** Persisted totals. */
    record State(long translationChars, long ttsChars, long apiRequests,
                 BigDecimal translationCostInr, BigDecimal ttsCostInr) {
        static State empty() {
            return new State(0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        BigDecimal total() { return translationCostInr.add(ttsCostInr); }
    }

    private final UsageProperties limits;
    private final ObjectMapper mapper;
    private final Path storeFile;
    private State state;

    public UsageTracker(UsageProperties limits, ObjectMapper mapper) {
        this.limits = limits;
        this.mapper = mapper;
        this.storeFile = Path.of(limits.storeFile());
        this.state = load();
    }

    public synchronized Reservation reserve(Kind kind, long chars) {
        Reservation r = new Reservation(kind, chars, cost(kind, chars));
        State next = apply(state, r, 1, 1);
        check(next);
        commit(next);
        return r;
    }

    /** Re-price a reservation to its actual size. Throws (leaving the reservation untouched) if that no longer fits. */
    public synchronized Reservation resize(Reservation r, long actualChars) {
        Reservation actual = new Reservation(r.kind(), actualChars, cost(r.kind(), actualChars));
        State next = apply(apply(state, r, -1, 0), actual, 1, 0);
        check(next);
        commit(next);
        return actual;
    }

    /** Refund a reservation whose request Sarvam rejected (so it was not billed). */
    public synchronized void release(Reservation r) {
        commit(apply(state, r, -1, -1));
    }

    /** Fails fast if nothing more can be spent. */
    public synchronized void ensureNotExhausted() {
        if (limitReached()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.USAGE_LIMIT_REACHED, LIMIT_REACHED_MESSAGE);
        }
    }

    public synchronized boolean limitReached() {
        return state.total().compareTo(limits.budgetInr()) >= 0
                || state.translationChars() >= limits.maxTranslationChars()
                || state.ttsChars() >= limits.maxTtsChars();
    }

    public synchronized UsageResponse snapshot() {
        BigDecimal remaining = limits.budgetInr().subtract(state.total()).max(BigDecimal.ZERO);
        return new UsageResponse(state.translationChars(), state.ttsChars(), state.apiRequests(),
                state.translationCostInr(), state.ttsCostInr(), state.total(),
                limits.budgetInr(), remaining, limits.maxTranslationChars(), limits.maxTtsChars(),
                limits.maxInputChars(), limitReached());
    }

    BigDecimal cost(Kind kind, long chars) {
        BigDecimal per1000 = kind == Kind.TRANSLATION ? limits.translatePricePer1000() : limits.ttsPricePer1000();
        return per1000.multiply(BigDecimal.valueOf(chars)).divide(BigDecimal.valueOf(1000), 4, RoundingMode.UP);
    }

    private static State apply(State s, Reservation r, int sign, int requests) {
        long c = sign * r.chars();
        BigDecimal cost = sign > 0 ? r.cost() : r.cost().negate();
        return r.kind() == Kind.TRANSLATION
                ? new State(s.translationChars() + c, s.ttsChars(), s.apiRequests() + requests,
                        s.translationCostInr().add(cost), s.ttsCostInr())
                : new State(s.translationChars(), s.ttsChars() + c, s.apiRequests() + requests,
                        s.translationCostInr(), s.ttsCostInr().add(cost));
    }

    private void check(State next) {
        if (next.total().compareTo(limits.budgetInr()) > 0
                || next.translationChars() > limits.maxTranslationChars()
                || next.ttsChars() > limits.maxTtsChars()) {
            if (limitReached()) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.USAGE_LIMIT_REACHED, LIMIT_REACHED_MESSAGE);
            }
            BigDecimal left = limits.budgetInr().subtract(state.total()).max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.DOWN);
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.USAGE_LIMIT_REACHED,
                    "This request would exceed the remaining demo allowance (₹" + left + " left). Try shorter text.");
        }
    }

    private void commit(State next) {
        try {
            Path parent = storeFile.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            Path tmp = Files.createTempFile(parent, "usage", ".tmp");
            mapper.writeValue(tmp.toFile(), next);
            Files.move(tmp, storeFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // If we cannot record spending, we must not spend.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.INTERNAL_ERROR,
                    "Usage tracking is unavailable, so no API request was made.");
        }
        state = next;
    }

    private State load() {
        if (!Files.exists(storeFile)) return State.empty();
        try {
            return mapper.readValue(storeFile.toFile(), State.class);
        } catch (IOException e) {
            // Refuse to start rather than silently reset the budget to zero.
            throw new UncheckedIOException("Usage file " + storeFile.toAbsolutePath()
                    + " is unreadable. Fix or delete it deliberately before starting.", e);
        }
    }
}
