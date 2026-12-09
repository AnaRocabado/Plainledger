package com.plainledger.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainledger.testsupport.Verifies;
import org.junit.jupiter.api.Test;

@Verifies("ACCT-AC-03")
class PasswordPolicyTest {

    @Test
    void acceptsFrom12To128Characters() {
        assertThat(PasswordPolicy.isValid("a".repeat(11))).isFalse();
        assertThat(PasswordPolicy.isValid("a".repeat(12))).isTrue();
        assertThat(PasswordPolicy.isValid("a".repeat(128))).isTrue();
        assertThat(PasswordPolicy.isValid("a".repeat(129))).isFalse();
        assertThat(PasswordPolicy.isValid(null)).isFalse();
    }

    /** An emoji is one character for the user, but two UTF-16 units for String.length(). */
    @Test
    void countsCharactersAsTheUserSeesThem() {
        String emoji = "😀";

        assertThat(PasswordPolicy.isValid(emoji.repeat(12))).isTrue();
        assertThat(PasswordPolicy.isValid(emoji.repeat(11))).isFalse();
        assertThat(PasswordPolicy.isValid(emoji.repeat(100))).isTrue(); // 200 UTF-16 units
    }

    @Test
    void hasNoCompositionRules() {
        assertThat(PasswordPolicy.isValid("all lower case words")).isTrue();
    }
}
