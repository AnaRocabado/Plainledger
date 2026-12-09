package com.plainledger.shared.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Every error raised while Spring MVC handles a request becomes RFC 9457 Problem Details (FR-3).
 *
 * <ul>
 *   <li>Framework exceptions (unknown path, unreadable body, validation, ...) are handled by {@link
 *       ResponseEntityExceptionHandler}, as Spring Boot's own Problem Details support would.
 *       Validation errors list each invalid field, never its rejected value, so a password is never
 *       echoed (spec 002).
 *   <li>Domain errors should extend {@code ErrorResponseException}, which the same base class renders
 *       with the status they declare. Do not use {@code @ResponseStatus} exceptions: the catch-all
 *       below would turn them into a 500.
 *   <li>Security exceptions go back to Spring Security, which answers {@code 401} or {@code 403}.
 *   <li>Anything else is unexpected: the client gets a generic 500, the details go to the log.
 * </ul>
 *
 * <p>Errors outside Spring MVC (servlet filters, the container) are rendered by {@link
 * ProblemDetailsErrorController}.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    static final String UNEXPECTED_ERROR_DETAIL = "An unexpected error occurred.";

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) throws Exception {
        if (exception instanceof AuthenticationException || exception instanceof AccessDeniedException) {
            // Spring Security's filters render these as 401/403 Problem Details (spec 002).
            throw exception;
        }
        log.error("Unexpected error handling {} {}", request.getMethod(), request.getRequestURI(), exception);
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_DETAIL);
        // Set explicitly instead of relying on the framework: with Spring Boot 4.2 it is no longer
        // filled in for handler methods (caught by UnexpectedErrorIT on Dependabot PR #15).
        problem.setInstance(pathAsUri(request.getRequestURI()));
        return problem;
    }

    /** Names each invalid field with its message, sorted by field; never the rejected value. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = exception.getBody();
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(error -> {
                    Map<String, String> entry = new LinkedHashMap<>();
                    entry.put("field", error.getField());
                    entry.put("message", Objects.requireNonNullElse(error.getDefaultMessage(), "is invalid"));
                    return entry;
                })
                .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(exception, problem, headers, status, request);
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
