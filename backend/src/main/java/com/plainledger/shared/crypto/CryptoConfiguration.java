package com.plainledger.shared.crypto;

import java.util.Arrays;
import java.util.Base64;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Creates the email cipher and the email lookup hasher from the configured keys (ADR-0012).
 *
 * <p>The application refuses to start without two valid, different keys: running without them
 * would either store emails that can never be read again or fail on the first registration. Error
 * messages name the property, never its value.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CryptoProperties.class)
public class CryptoConfiguration {

    static final String EMAIL_KEY = "plainledger.crypto.email-key";
    static final String LOOKUP_KEY = "plainledger.crypto.lookup-key";

    @Bean
    PersonalDataCipher emailCipher(CryptoProperties properties) {
        return new PersonalDataCipher(decode(EMAIL_KEY, properties.emailKey()));
    }

    @Bean
    LookupHasher emailLookupHasher(CryptoProperties properties) {
        byte[] lookupKey = decode(LOOKUP_KEY, properties.lookupKey());
        if (Arrays.equals(lookupKey, decode(EMAIL_KEY, properties.emailKey()))) {
            throw new IllegalStateException(EMAIL_KEY + " and " + LOOKUP_KEY + " must be different keys");
        }
        return new LookupHasher(lookupKey);
    }

    private static byte[] decode(String property, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    property + " is not set. Locally, run `make up`: it generates the keys in .env (ignored by git).");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(value.strip());
        } catch (IllegalArgumentException notBase64) {
            throw new IllegalStateException(property + " is not valid base64"); // the cause would echo the value
        }
        if (key.length != 32) {
            throw new IllegalStateException(property + " must decode to 32 bytes (256 bits), not " + key.length);
        }
        return key;
    }
}
