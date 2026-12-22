package com.preppilot.shared.security;

import com.preppilot.shared.error.RateLimitedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Counts attempts in fixed windows, in memory. Enough for one running copy of the app; see decision 10. */
@Component
public class RateLimiter {
    private static final int SWEEP_SIZE = 10_000;

    private record Key(Limit limit, String caller) {}

    private record Window(Instant endsAt, int used) {}

    private final ConcurrentHashMap<Key, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Records one attempt, or throws if the caller has none left. */
    public void check(Limit limit, String caller) {
        Instant now = clock.instant();
        if (windows.size() > SWEEP_SIZE) {
            windows.values().removeIf(window -> !now.isBefore(window.endsAt()));
        }
        Window window = windows.compute(new Key(limit, caller), (key, current) ->
                current == null || !now.isBefore(current.endsAt())
                        ? new Window(now.plus(limit.window), 1)
                        : new Window(current.endsAt(), Math.min(current.used(), limit.attempts) + 1));
        if (window.used() > limit.attempts) {
            throw new RateLimitedException(Duration.between(now, window.endsAt()));
        }
    }
}
