package dev.jobtrail.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * @param enabled       turn the limiter off entirely (the tests do)
 * @param window        length of one counting window
 * @param authRequests  login and register attempts allowed per client address per window
 * @param heavyRequests parse, match and PDF-upload requests allowed per signed-in user per window
 */
@ConfigurationProperties(prefix = "jobtrail.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("1m") Duration window,
        @DefaultValue("10") int authRequests,
        @DefaultValue("20") int heavyRequests) {
}
