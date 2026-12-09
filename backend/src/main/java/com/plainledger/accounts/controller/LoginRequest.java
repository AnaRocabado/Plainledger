package com.plainledger.accounts.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /api/auth/login}. Only presence and an upper bound are checked here: a value that is
 * not a valid email has no account and fails like a wrong password, with the same {@code 401}.
 * {@link #toString()} never shows the password or the email.
 */
record LoginRequest(
        @NotBlank @Size(max = 1024) String email,
        @NotBlank @Size(max = 1024) String password) {

    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
