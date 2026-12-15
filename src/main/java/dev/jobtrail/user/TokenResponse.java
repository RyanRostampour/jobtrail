package dev.jobtrail.user;

public record TokenResponse(String token, String tokenType) {
    static TokenResponse bearer(String token) {
        return new TokenResponse(token, "Bearer");
    }
}
