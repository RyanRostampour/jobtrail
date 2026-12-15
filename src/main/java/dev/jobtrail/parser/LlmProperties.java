package dev.jobtrail.parser;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jobtrail.llm")
public record LlmProperties(String apiKey, String model, String baseUrl) {
    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
