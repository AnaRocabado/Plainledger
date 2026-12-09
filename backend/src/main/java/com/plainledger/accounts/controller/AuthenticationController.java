package com.plainledger.accounts.controller;

import com.plainledger.accounts.domain.Account;
import com.plainledger.accounts.domain.EmailAddress;
import com.plainledger.accounts.service.AccountService;
import com.plainledger.accounts.service.AuthenticatedAccount;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public authentication endpoints (spec 002): CSRF token, registration and login. */
@RestController
@RequestMapping("/api/auth")
class AuthenticationController {

    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final SessionLogin sessionLogin = new SessionLogin();

    AuthenticationController(AccountService accounts, AuthenticationManager authenticationManager) {
        this.accounts = accounts;
        this.authenticationManager = authenticationManager;
    }

    /**
     * Sets the {@code XSRF-TOKEN} cookie. The web app sends the cookie's value back in the {@code
     * X-XSRF-TOKEN} header; the token is not in the body, because the value exposed to handlers is
     * masked (protection against BREACH) and would not match the header check.
     */
    @GetMapping("/csrf")
    ResponseEntity<Void> csrfToken(CsrfToken token) {
        token.getToken(); // loads the deferred token, which writes the cookie
        return ResponseEntity.noContent().build();
    }

    /** Creates the account and logs the visitor in (Q2). */
    @PostMapping("/register")
    ResponseEntity<AccountResponse> register(
            @Valid @RequestBody RegistrationRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        Account account = accounts.register(EmailAddress.parse(request.email()), request.password());
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedAccount(account.id()), null, List.of());
        sessionLogin.start(authentication, httpRequest, httpResponse);
        return ResponseEntity.created(URI.create("/api/me")).body(AccountResponse.of(account));
    }

    /**
     * A wrong email or password makes the authentication manager throw; Spring Security then answers
     * {@code 401} with the same Problem Details in both cases (ACCT-AC-06).
     */
    @PostMapping("/login")
    AccountResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        sessionLogin.start(authentication, httpRequest, httpResponse);
        AuthenticatedAccount principal = (AuthenticatedAccount) authentication.getPrincipal();
        return accounts.findById(principal.id())
                .map(AccountResponse::of)
                .orElseThrow(() -> new IllegalStateException("An authenticated account must exist"));
    }
}
