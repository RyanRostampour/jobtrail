package dev.jobtrail.application;

import java.time.Instant;
import java.time.LocalDate;

public record ApplicationResponse(
        Long id, String company, String title, String location, String url, String notes,
        Status status, LocalDate appliedOn, Integer matchScore, boolean hasPosting, String postingText,
        Instant createdAt, Instant updatedAt) {

    /** Summary form used in lists: says whether a posting is stored but does not carry its (large) text. */
    static ApplicationResponse from(JobApplication a) {
        return build(a, null);
    }

    /** Single-application form: includes the stored posting text. */
    static ApplicationResponse detail(JobApplication a) {
        return build(a, a.getPostingText());
    }

    private static ApplicationResponse build(JobApplication a, String postingText) {
        return new ApplicationResponse(a.getId(), a.getCompany(), a.getTitle(), a.getLocation(), a.getUrl(),
                a.getNotes(), a.getStatus(), a.getAppliedOn(), a.getMatchScore(), a.getPostingText() != null,
                postingText, a.getCreatedAt(), a.getUpdatedAt());
    }
}
