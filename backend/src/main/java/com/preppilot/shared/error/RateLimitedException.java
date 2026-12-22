package com.preppilot.shared.error;

import java.time.Duration;
import org.springframework.http.HttpStatus;

public class RateLimitedException extends ApiException {
    private final Duration retryAfter;

    public RateLimitedException(Duration retryAfter) {
        super(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                "Too many attempts. Try again in " + describe(retryAfter) + ".");
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    private static String describe(Duration wait) {
        long minutes = Math.max(1, Math.ceilDiv(wait.toSeconds(), 60));
        return minutes == 1 ? "a minute" : minutes + " minutes";
    }
}
