package dev.jobtrail.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ApplicationRequest(
        @NotBlank @Size(max = 255) String company,
        @NotBlank @Size(max = 255) String title,
        @Size(max = 255) String location,
        @Size(max = 1000) String url,
        @Size(max = 4000) String notes,
        Status status,
        LocalDate appliedOn) {
}
