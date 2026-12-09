package com.plainledger.accounts.controller;

/** {@code POST /api/auth/register}. {@link #toString()} never shows the password or the email. */
record RegistrationRequest(
        @ValidEmail String email, @ValidPassword String password) {

    @Override
    public String toString() {
        return "RegistrationRequest[redacted]";
    }
}
