package dev.jobtrail.ratelimit;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class FixedWindowRateLimiterTest {
    private final AtomicLong clock = new AtomicLong(1234);
    private final FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(clock::get);

    @Test
    void allowsTheLimitThenCountsDownUntilTheExactReset() {
        assertThat(limiter.tryAcquire("a", 2, 5000)).isZero();
        assertThat(limiter.tryAcquire("a", 2, 5000)).isZero();
        assertThat(limiter.tryAcquire("a", 2, 5000)).isEqualTo(5);
        clock.addAndGet(2100);
        assertThat(limiter.tryAcquire("a", 2, 5000)).isEqualTo(3);
        clock.addAndGet(2899);
        assertThat(limiter.tryAcquire("a", 2, 5000)).isOne();
        clock.incrementAndGet();
        assertThat(limiter.tryAcquire("a", 2, 5000)).isZero();
        assertThat(limiter.tryAcquire("a", 2, 5000)).isZero();
        assertThat(limiter.tryAcquire("a", 2, 5000)).isEqualTo(5);
    }

    @Test
    void keysHaveIndependentCountsAndResetTimes() {
        assertThat(limiter.tryAcquire("a", 1, 5000)).isZero();
        clock.addAndGet(2000);
        assertThat(limiter.tryAcquire("a", 1, 5000)).isEqualTo(3);
        assertThat(limiter.tryAcquire("b", 1, 5000)).isZero();
        clock.addAndGet(3000);
        assertThat(limiter.tryAcquire("a", 1, 5000)).isZero();
        assertThat(limiter.tryAcquire("b", 1, 5000)).isEqualTo(2);
    }
}
