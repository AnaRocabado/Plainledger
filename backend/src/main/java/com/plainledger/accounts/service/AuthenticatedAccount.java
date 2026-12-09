package com.plainledger.accounts.service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The logged-in principal. Spring Session stores it in the database, so it holds only the account
 * identifier: never the email (ADR-0012). The password hash is present only while the login is
 * checked; Spring Security erases it right after.
 *
 * <p>Other features read the identifier with {@code @AuthenticationPrincipal} to scope every query
 * to the logged-in user (RULE-14).
 */
public final class AuthenticatedAccount implements UserDetails, CredentialsContainer {

    private static final long serialVersionUID = 1L;

    private final UUID id;
    private String passwordHash;

    public AuthenticatedAccount(UUID id) {
        this(id, null);
    }

    AuthenticatedAccount(UUID id, String passwordHash) {
        this.id = Objects.requireNonNull(id, "id");
        this.passwordHash = passwordHash;
    }

    public UUID id() {
        return id;
    }

    @Override
    public String getUsername() {
        return id.toString();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AuthenticatedAccount account && account.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "AuthenticatedAccount[id=" + id + "]";
    }
}
