package com.plainledger.accounts.domain;

import java.util.Objects;
import java.util.UUID;

/** An account as the rest of the application sees it: never the password or its hash. */
public record Account(UUID id, EmailAddress email) {

    public Account {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(email, "email");
    }
}
