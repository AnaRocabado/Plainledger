package com.plainledger.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Checks an email and a password against the stored Argon2id hash. Depends only on Spring Security
 * interfaces; the {@code accounts} feature provides the {@link UserDetailsService}.
 *
 * <p>For an email with no account, {@link DaoAuthenticationProvider} still hashes a dummy password,
 * so the response time does not reveal which emails are registered.
 */
@Configuration(proxyBeanMethods = false)
public class AuthenticationManagerConfiguration {

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService accounts, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(accounts);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
