package com.plainledger.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code 401} as Problem Details. A failed login says only that the email or the password is
 * incorrect, never which one, so it does not reveal whether an email is registered (ACCT-AC-06).
 */
final class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String WRONG_CREDENTIALS = "Email or password is incorrect.";
    static final String AUTHENTICATION_REQUIRED = "Authentication required.";

    private final JsonMapper json;

    ProblemDetailsAuthenticationEntryPoint(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException failure)
            throws IOException {
        String detail = failure instanceof BadCredentialsException ? WRONG_CREDENTIALS : AUTHENTICATION_REQUIRED;
        ProblemResponses.write(request, response, json, HttpStatus.UNAUTHORIZED, detail);
    }
}
