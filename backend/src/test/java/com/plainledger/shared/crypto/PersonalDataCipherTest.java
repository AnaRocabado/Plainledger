package com.plainledger.shared.crypto;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainledger.testsupport.Verifies;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Verifies("ACCT-AC-15")
class PersonalDataCipherTest {

    private static final byte[] KEY = filled(32, (byte) 1);
    private static final byte[] OTHER_KEY = filled(32, (byte) 2);
    private static final String ROW = "app_user.email:6f1c2a7e-0000-4000-8000-000000000001";
    private static final String OTHER_ROW = "app_user.email:6f1c2a7e-0000-4000-8000-000000000002";

    private final PersonalDataCipher cipher = new PersonalDataCipher(KEY);

    @ParameterizedTest
    @ValueSource(strings = {"ana@example.com", "ñandú@ejemplo.es", "x"})
    void decryptsWhatItEncrypted(String plaintext) {
        assertThat(cipher.decrypt(cipher.encrypt(plaintext, ROW), ROW)).isEqualTo(plaintext);
    }

    @Test
    void encryptsTheSameTextDifferentlyEveryTime() {
        byte[] first = cipher.encrypt("ana@example.com", ROW);
        byte[] second = cipher.encrypt("ana@example.com", ROW);

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.decrypt(second, ROW)).isEqualTo("ana@example.com");
    }

    @Test
    void storesVersionNonceCiphertextAndTagWithoutThePlaintext() {
        byte[] plaintext = "ana@example.com".getBytes(UTF_8);

        byte[] stored = cipher.encrypt("ana@example.com", ROW);

        assertThat(stored).hasSize(1 + 12 + plaintext.length + 16);
        assertThat(stored[0]).isEqualTo((byte) 1);
        assertThat(containsSequence(stored, "ana".getBytes(UTF_8))).isFalse();
    }

    @ParameterizedTest(name = "a change at byte {0} is detected")
    @ValueSource(ints = {0, 1, 12, 13, 20, -1})
    void rejectsATamperedValue(int position) {
        byte[] stored = cipher.encrypt("ana@example.com", ROW);
        int index = position >= 0 ? position : stored.length + position;
        stored[index] ^= 0x01;

        assertThatThrownBy(() -> cipher.decrypt(stored, ROW))
                .isInstanceOf(PersonalDataCipher.DecryptionException.class);
    }

    @Test
    void rejectsAValueCopiedFromAnotherRow() {
        byte[] stored = cipher.encrypt("ana@example.com", ROW);

        assertThatThrownBy(() -> cipher.decrypt(stored, OTHER_ROW))
                .isInstanceOf(PersonalDataCipher.DecryptionException.class);
    }

    @Test
    void rejectsAWrongKey() {
        byte[] stored = cipher.encrypt("ana@example.com", ROW);

        assertThatThrownBy(() -> new PersonalDataCipher(OTHER_KEY).decrypt(stored, ROW))
                .isInstanceOf(PersonalDataCipher.DecryptionException.class);
    }

    @Test
    void rejectsTruncatedValues() {
        byte[] stored = cipher.encrypt("ana@example.com", ROW);

        for (int length : new int[] {0, 1, 13, 28}) {
            assertThatThrownBy(() -> cipher.decrypt(Arrays.copyOf(stored, length), ROW))
                    .isInstanceOf(PersonalDataCipher.DecryptionException.class);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 16, 31, 33})
    void requiresA256BitKey(int length) {
        assertThatThrownBy(() -> new PersonalDataCipher(new byte[length])).isInstanceOf(IllegalArgumentException.class);
    }

    private static byte[] filled(int length, byte value) {
        byte[] bytes = new byte[length];
        Arrays.fill(bytes, value);
        return bytes;
    }

    private static boolean containsSequence(byte[] haystack, byte[] needle) {
        for (int i = 0; i + needle.length <= haystack.length; i++) {
            if (Arrays.equals(haystack, i, i + needle.length, needle, 0, needle.length)) {
                return true;
            }
        }
        return false;
    }
}
