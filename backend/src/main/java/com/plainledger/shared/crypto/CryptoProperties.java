package com.plainledger.shared.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Base64-encoded 256-bit keys for personal data (ADR-0012): one to encrypt the email, another for
 * its lookup hash. They come from the environment and are never stored in the repository.
 */
@ConfigurationProperties("plainledger.crypto")
public record CryptoProperties(String emailKey, String lookupKey) {

    @Override
    public String toString() {
        return "CryptoProperties[keys redacted]";
    }
}
