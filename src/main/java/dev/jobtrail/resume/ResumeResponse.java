package dev.jobtrail.resume;

import java.time.Instant;

public record ResumeResponse(String content, Instant updatedAt) {
    static ResumeResponse from(Resume r) {
        return new ResumeResponse(r.getContent(), r.getUpdatedAt());
    }
}
