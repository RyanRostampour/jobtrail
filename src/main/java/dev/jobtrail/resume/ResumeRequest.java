package dev.jobtrail.resume;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResumeRequest(@NotBlank @Size(max = 20000) String content) {
}
