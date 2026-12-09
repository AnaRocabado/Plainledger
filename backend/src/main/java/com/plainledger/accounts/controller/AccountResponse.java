package com.plainledger.accounts.controller;

import com.plainledger.accounts.domain.Account;
import java.util.UUID;

/** An account as the API returns it: identifier and email, never anything about the password. */
record AccountResponse(UUID id, String email) {

    static AccountResponse of(Account account) {
        return new AccountResponse(account.id(), account.email().value());
    }
}
