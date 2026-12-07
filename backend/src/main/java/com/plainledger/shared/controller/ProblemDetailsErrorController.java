package com.plainledger.shared.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Renders the servlet container's error page as Problem Details, replacing Spring Boot's default
 * {@code {timestamp, status, error, path}} JSON (FR-3).
 *
 * <p>This is where errors end up that happen outside Spring MVC, for example in a servlet filter.
 * The container has already logged the exception; the client only learns the status and the path
 * it requested (not {@code /error}).
 */
@RestController
public class ProblemDetailsErrorController implements ErrorController {

    @RequestMapping("${server.error.path:${error.path:/error}}")
    ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        HttpStatusCode status = statusOf(request);
        ProblemDetail problem = ProblemDetail.forStatus(status);
        if (status.is5xxServerError()) {
            problem.setDetail(ApiExceptionHandler.UNEXPECTED_ERROR_DETAIL);
        }
        problem.setInstance(originalUri(request));
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /** Keeps any valid status, including ones {@code HttpStatus} has no constant for. */
    private static HttpStatusCode statusOf(HttpServletRequest request) {
        Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (code instanceof Integer value && value >= 100 && value <= 999) {
            return HttpStatusCode.valueOf(value);
        }
        return HttpStatusCode.valueOf(500);
    }

    private static URI originalUri(HttpServletRequest request) {
        Object uri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        try {
            return uri instanceof String path ? URI.create(path) : null;
        } catch (IllegalArgumentException notAUri) {
            return null;
        }
    }
}
