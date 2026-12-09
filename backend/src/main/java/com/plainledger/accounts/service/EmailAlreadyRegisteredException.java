package com.plainledger.accounts.service;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * An account already uses this email: {@code 409} Problem Details. Registration reveals that the
 * email is registered; the owner accepted that trade-off (spec 002, Q1). Login never reveals it.
 */
public class EmailAlreadyRegisteredException extends ErrorResponseException {

    private static final long serialVersionUID = 1L;

    public EmailAlreadyRegisteredException() {
        super(
                HttpStatus.CONFLICT,
                ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "An account with this email already exists."),
                null);
    }
}
