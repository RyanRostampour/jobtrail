package dev.jobtrail.resume;

import org.springframework.http.HttpStatus;

/** A resume upload that can't be turned into text; the message is safe to show to the user. */
public class ResumeUploadException extends RuntimeException {
    private final HttpStatus status;

    public ResumeUploadException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }
}
