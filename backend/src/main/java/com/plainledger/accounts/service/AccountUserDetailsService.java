package com.plainledger.accounts.service;

import com.plainledger.accounts.domain.EmailAddress;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads the account a login refers to. The login form's "username" is the email: it is normalized
 * and looked up by its keyed hash, never compared or stored in plain text (ADR-0012).
 *
 * <p>Anything that is not a valid email simply has no account, so it fails like a wrong password:
 * {@code 401}, with the same message (ACCT-AC-06).
 */
@Service
class AccountUserDetailsService implements UserDetailsService {

    private final AccountService accounts;

    AccountUserDetailsService(AccountService accounts) {
        this.accounts = accounts;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        if (!EmailAddress.isValid(email)) {
            throw new UsernameNotFoundException("No account");
        }
        return accounts.findForAuthentication(EmailAddress.parse(email))
                .orElseThrow(() -> new UsernameNotFoundException("No account"));
    }
}
