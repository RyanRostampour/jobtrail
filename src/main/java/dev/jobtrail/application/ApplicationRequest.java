package dev.jobtrail.application;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
        LocalDate appliedOn,
        /** The posting the application came from. Optional; omitted (null) leaves a stored posting unchanged. */
        @Size(max = 20000) String postingText,
        /** Match score (0-100) at the time of saving. Optional; omitted (null) leaves the stored score unchanged. */
        @Min(0) @Max(100) Integer matchScore) {
}
