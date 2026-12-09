package com.plainledger.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import tools.jackson.databind.json.JsonMapper;

/** {@code 403} as Problem Details, including a missing or invalid CSRF token (FR-6, FR-8). */
final class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    static final String INVALID_CSRF_TOKEN = "Missing or invalid CSRF token.";
    static final String ACCESS_DENIED = "Access denied.";

    private final JsonMapper json;

    ProblemDetailsAccessDeniedHandler(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied)
            throws IOException {
        String detail = denied instanceof CsrfException ? INVALID_CSRF_TOKEN : ACCESS_DENIED;
        ProblemResponses.write(request, response, json, HttpStatus.FORBIDDEN, detail);
    }
}
