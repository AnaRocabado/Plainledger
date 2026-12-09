package com.plainledger.shared.crypto;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.GeneralSecurityException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Keyed hash (HMAC-SHA256) used to find encrypted personal data without decrypting it, often called
 * a blind index (ADR-0012). Equal inputs give equal hashes, so the database can enforce uniqueness
 * and look values up by index. Without the key, nobody can compute the hash of a known value.
 *
 * <p>Use one instance, with its own key, per purpose; never the key of a {@link PersonalDataCipher}.
 * Hash normalized values only. Thread-safe.
 */
public final class LookupHasher {

    static final int KEY_BYTES = 32;

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    public LookupHasher(byte[] key) {
        if (key == null || key.length != KEY_BYTES) {
            throw new IllegalArgumentException("The lookup key must have " + KEY_BYTES + " bytes");
        }
        this.key = new SecretKeySpec(key, ALGORITHM);
    }

    public byte[] hash(String value) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(value.getBytes(UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
