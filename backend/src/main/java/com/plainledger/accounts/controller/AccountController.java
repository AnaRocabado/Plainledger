package com.plainledger.accounts.controller;

import com.plainledger.accounts.service.AccountService;
import com.plainledger.accounts.service.AuthenticatedAccount;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's own account, and nobody else's (FR-4, RULE-14). */
@RestController
class AccountController {

    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/api/me")
    AccountResponse currentAccount(@AuthenticationPrincipal AuthenticatedAccount principal) {
        return accounts.findById(principal.id())
                .map(AccountResponse::of)
                .orElseThrow(() -> new ErrorResponseException(HttpStatus.UNAUTHORIZED));
    }
}
