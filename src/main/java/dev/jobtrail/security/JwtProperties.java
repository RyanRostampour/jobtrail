package dev.jobtrail.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "jobtrail.security")
public record JwtProperties(String jwtSecret, Duration tokenTtl) {
}
