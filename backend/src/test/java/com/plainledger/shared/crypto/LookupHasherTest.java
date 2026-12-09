package com.plainledger.shared.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainledger.testsupport.Verifies;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Verifies("ACCT-AC-15")
class LookupHasherTest {

    private static final byte[] KEY = filled(32, (byte) 3);
    private static final byte[] OTHER_KEY = filled(32, (byte) 4);

    private final LookupHasher hasher = new LookupHasher(KEY);

    @Test
    void theSameValueAlwaysGivesTheSameHash() {
        assertThat(hasher.hash("ana@example.com")).isEqualTo(new LookupHasher(KEY).hash("ana@example.com"));
    }

    @Test
    void theHashHas32Bytes() {
        assertThat(hasher.hash("ana@example.com")).hasSize(32);
    }

    @Test
    void differentValuesGiveDifferentHashes() {
        assertThat(hasher.hash("ana@example.com")).isNotEqualTo(hasher.hash("ana@example.org"));
    }

    /** Without the key, nobody can compute the hash of a known email and look for it in a copied database. */
    @Test
    void theHashDependsOnTheKey() {
        assertThat(hasher.hash("ana@example.com")).isNotEqualTo(new LookupHasher(OTHER_KEY).hash("ana@example.com"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 16, 31, 33})
    void requiresA256BitKey(int length) {
        assertThatThrownBy(() -> new LookupHasher(new byte[length])).isInstanceOf(IllegalArgumentException.class);
    }

    private static byte[] filled(int length, byte value) {
        byte[] bytes = new byte[length];
        Arrays.fill(bytes, value);
        return bytes;
    }
}
