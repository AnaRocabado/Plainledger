package com.plainledger.shared.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The backend refuses to start without two valid, different keys, and never prints them. */
class CryptoConfigurationTest {

    private static final String EMAIL_KEY = base64(32, (byte) 7);
    private static final String LOOKUP_KEY = base64(32, (byte) 8);

    private final ApplicationContextRunner context =
            new ApplicationContextRunner().withUserConfiguration(CryptoConfiguration.class);

    @Test
    void createsTheEmailCipherAndLookupHasherFromBase64Keys() {
        context.withPropertyValues(
                        "plainledger.crypto.email-key=" + EMAIL_KEY, "plainledger.crypto.lookup-key=" + LOOKUP_KEY)
                .run(started -> assertThat(started)
                        .hasSingleBean(PersonalDataCipher.class)
                        .hasSingleBean(LookupHasher.class));
    }

    @Test
    void refusesToStartWithoutKeysAndSaysHowToGetThem() {
        context.run(started -> assertThat(started)
                .getFailure()
                .rootCause()
                .hasMessageContaining("plainledger.crypto.email-key")
                .hasMessageContaining("make up"));
    }

    @Test
    void refusesKeysThatAreNot256Bits() {
        String shortKey = base64(16, (byte) 7);

        context.withPropertyValues(
                        "plainledger.crypto.email-key=" + shortKey, "plainledger.crypto.lookup-key=" + LOOKUP_KEY)
                .run(started -> assertThat(started)
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("32 bytes")
                        .hasMessageNotContaining(shortKey));
    }

    @Test
    void refusesKeysThatAreNotBase64WithoutPrintingThem() {
        context.withPropertyValues(
                        "plainledger.crypto.email-key=not-base64-secret!",
                        "plainledger.crypto.lookup-key=" + LOOKUP_KEY)
                .run(started -> assertThat(started)
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("base64")
                        .hasMessageNotContaining("not-base64-secret"));
    }

    /** ADR-0012: one key per purpose. */
    @Test
    void refusesTheSameKeyForEncryptionAndLookup() {
        context.withPropertyValues(
                        "plainledger.crypto.email-key=" + EMAIL_KEY, "plainledger.crypto.lookup-key=" + EMAIL_KEY)
                .run(started -> assertThat(started).getFailure().rootCause().hasMessageContaining("must be different"));
    }

    private static String base64(int length, byte value) {
        byte[] key = new byte[length];
        Arrays.fill(key, value);
        return Base64.getEncoder().encodeToString(key);
    }
}
