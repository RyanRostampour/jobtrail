package dev.jobtrail.ratelimit;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Counts requests per key in fixed time windows, in memory. Good enough for a single instance; with several
 * instances each one limits on its own, so the effective limit is per instance.
 */
public final class FixedWindowRateLimiter {

    private static final int SWEEP_THRESHOLD = 10_000;

    private record Window(long endsAtMillis, int count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public FixedWindowRateLimiter() {
        this(System::currentTimeMillis);
    }

    /** The clock is injectable so tests can move time without sleeping. */
    public FixedWindowRateLimiter(LongSupplier clockMillis) {
        this.clock = clockMillis;
    }

    /**
     * Records one request for {@code key}.
     *
     * @return 0 if the request is allowed, otherwise the whole seconds (at least 1) until the window resets
     */
    public long tryAcquire(String key, int limit, long windowMillis) {
        long now = clock.getAsLong();
        if (windows.size() > SWEEP_THRESHOLD) {
            windows.values().removeIf(w -> w.endsAtMillis() <= now);
        }
        boolean[] blocked = {false};
        Window updated = windows.compute(key, (k, current) -> {
            if (current == null || current.endsAtMillis() <= now) {
                return new Window(now + windowMillis, 1);
            }
            if (current.count() >= limit) {
                blocked[0] = true;
                return current;
            }
            return new Window(current.endsAtMillis(), current.count() + 1);
        });
        if (!blocked[0]) {
            return 0;
        }
        return Math.max(1, (updated.endsAtMillis() - now + 999) / 1000);
    }

    int trackedKeys() {
        return windows.size();
    }
}
