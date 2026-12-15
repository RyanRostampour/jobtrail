package dev.jobtrail.user;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class AuthExceptionHandler {

    @ExceptionHandler(AuthException.class)
    ProblemDetail handle(AuthException e) {
        return ProblemDetail.forStatusAndDetail(e.status(), e.getMessage());
    }
}
