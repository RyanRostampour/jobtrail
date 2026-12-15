package dev.jobtrail.application;

import java.time.Instant;
import java.time.LocalDate;

public record ApplicationResponse(
        Long id, String company, String title, String location, String url, String notes,
        Status status, LocalDate appliedOn, Instant createdAt, Instant updatedAt) {

    static ApplicationResponse from(JobApplication a) {
        return new ApplicationResponse(a.getId(), a.getCompany(), a.getTitle(), a.getLocation(), a.getUrl(),
                a.getNotes(), a.getStatus(), a.getAppliedOn(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
