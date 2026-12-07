package com.plainledger.shared.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Every error raised while Spring MVC handles a request becomes RFC 9457 Problem Details (FR-3).
 *
 * <ul>
 *   <li>Framework exceptions (unknown path, unreadable body, validation, ...) are handled by {@link
 *       ResponseEntityExceptionHandler}, as Spring Boot's own Problem Details support would.
 *   <li>Domain errors should extend {@code ErrorResponseException}, which the same base class renders
 *       with the status they declare. Do not use {@code @ResponseStatus} exceptions: the catch-all
 *       below would turn them into a 500.
 *   <li>Anything else is unexpected: the client gets a generic 500, the details go to the log.
 * </ul>
 *
 * <p>Errors outside Spring MVC (servlet filters, the container) are rendered by {@link
 * ProblemDetailsErrorController}.
 *
 * <p><b>Spec 002 (Spring Security):</b> {@code AccessDeniedException} and {@code
 * AuthenticationException} thrown by method security must reach Spring Security's handlers. Rethrow
 * them from the catch-all, or they become 500s and the 404 for other users' data (RULE-14) is lost.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    static final String UNEXPECTED_ERROR_DETAIL = "An unexpected error occurred.";

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unexpected error handling {} {}", request.getMethod(), request.getRequestURI(), exception);
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_DETAIL);
        // Set explicitly instead of relying on the framework: with Spring Boot 4.2 it is no longer
        // filled in for handler methods (caught by UnexpectedErrorIT on Dependabot PR #15).
        problem.setInstance(pathAsUri(request.getRequestURI()));
        return problem;
    }

    /** The requested path as a Problem Details {@code instance}, or null if it is not a valid URI. */
    static URI pathAsUri(Object path) {
        try {
            return path instanceof String value ? URI.create(value) : null;
        } catch (IllegalArgumentException notAUri) {
            return null;
        }
    }
}
