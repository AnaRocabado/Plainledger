package com.plainledger.shared.crypto;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts personal data at rest with AES-256-GCM (ADR-0012).
 *
 * <ul>
 *   <li>Every value gets a random 96-bit nonce, so the same text encrypts differently every time.
 *   <li>The associated data binds a value to where it is stored (for example {@code
 *       app_user.email:<id>}): a value copied to another row does not decrypt.
 *   <li>GCM authenticates the value: any change, or a wrong key, is detected on decryption.
 * </ul>
 *
 * <p>Stored format: one version byte, the 12-byte nonce, then the ciphertext with its 16-byte tag.
 * The version byte leaves room for key rotation. Thread-safe.
 */
public final class PersonalDataCipher {

    static final byte FORMAT_VERSION = 1;
    static final int KEY_BYTES = 32;
    static final int NONCE_BYTES = 12;
    static final int TAG_BYTES = 16;

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public PersonalDataCipher(byte[] key) {
        if (key == null || key.length != KEY_BYTES) {
            throw new IllegalArgumentException("The encryption key must have " + KEY_BYTES + " bytes");
        }
        this.key = new SecretKeySpec(key, "AES");
    }

    public byte[] encrypt(String plaintext, String associatedData) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BYTES * 8, nonce));
            cipher.updateAAD(associatedData.getBytes(UTF_8));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(UTF_8));
            return ByteBuffer.allocate(1 + NONCE_BYTES + ciphertext.length)
                    .put(FORMAT_VERSION)
                    .put(nonce)
                    .put(ciphertext)
                    .array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is not available", e);
        }
    }

    /**
     * Decrypts a value produced by {@link #encrypt} with the same key and associated data.
     *
     * @throws DecryptionException if the value was changed, is truncated, has an unknown version, or
     *     does not match the key and the associated data
     */
    public String decrypt(byte[] stored, String associatedData) {
        if (stored == null || stored.length < 1 + NONCE_BYTES + TAG_BYTES || stored[0] != FORMAT_VERSION) {
            throw new DecryptionException("The encrypted value is truncated or has an unknown format", null);
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BYTES * 8, stored, 1, NONCE_BYTES));
            cipher.updateAAD(associatedData.getBytes(UTF_8));
            byte[] plaintext = cipher.doFinal(stored, 1 + NONCE_BYTES, stored.length - 1 - NONCE_BYTES);
            return new String(plaintext, UTF_8);
        } catch (AEADBadTagException e) {
            throw new DecryptionException("The encrypted value does not match its key and associated data", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is not available", e);
        }
    }

    /** A stored value that cannot be trusted: never return it, never retry with it. */
    public static final class DecryptionException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        DecryptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
