package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.preppilot.shared.error.RateLimitedException;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RateLimiterTest {
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final RateLimiter limiter = new RateLimiter(new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    });

    @Test
    void blocksAfterTheLastAttemptUntilTheWindowEnds() {
        use(5);
        now = now.plus(Duration.ofMinutes(20));
        RateLimitedException blocked = catchThrowableOfType(RateLimitedException.class, () -> use(1));
        assertThat(blocked.retryAfter()).isEqualTo(Duration.ofMinutes(40));
        assertThat(blocked).hasMessageContaining("40 minutes");

        now = now.plus(Duration.ofMinutes(40));
        assertThatCode(() -> use(5)).doesNotThrowAnyException();
    }

    @Test
    void countsEachCallerAndLimitSeparately() {
        use(5);
        assertThatCode(() -> limiter.check(Limit.RESET_BY_EMAIL, "b")).doesNotThrowAnyException();
        assertThatCode(() -> limiter.check(Limit.RESET_BY_ADDRESS, "a")).doesNotThrowAnyException();
    }

    private void use(int times) {
        for (int i = 0; i < times; i++) {
            limiter.check(Limit.RESET_BY_EMAIL, "a");
        }
    }
}
