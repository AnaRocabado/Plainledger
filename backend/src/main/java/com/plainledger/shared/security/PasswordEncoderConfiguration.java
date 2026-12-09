package com.plainledger.shared.security;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Passwords are hashed with Argon2id, never encrypted (ADR-0010).
 *
 * <p>Parameters are the OWASP minimum for Argon2id: 19 MiB of memory, 2 iterations, parallelism 1,
 * with a 16-byte random salt and a 32-byte hash. The delegating encoder stores hashes as {@code
 * {argon2}...}, so the algorithm or its parameters can change later without breaking existing
 * accounts.
 */
@Configuration(proxyBeanMethods = false)
public class PasswordEncoderConfiguration {

    static final String ARGON2 = "argon2";

    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int PARALLELISM = 1;
    private static final int MEMORY_KIB = 19 * 1024;
    private static final int ITERATIONS = 2;

    @Bean
    PasswordEncoder passwordEncoder() {
        Argon2PasswordEncoder argon2 =
                new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS);
        return new DelegatingPasswordEncoder(ARGON2, Map.of(ARGON2, argon2));
    }
}
