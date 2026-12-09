package com.plainledger.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainledger.testsupport.Verifies;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

    @ParameterizedTest(name = "\"{0}\" is normalized to \"{1}\"")
    @CsvSource({
        "' Ana@Example.COM ', ana@example.com",
        "'ANA@EXAMPLE.COM', ana@example.com",
        "'ana@example.com', ana@example.com",
        "'\tana@example.com\n', ana@example.com"
    })
    @Verifies({"ACCT-AC-01", "ACCT-AC-02"})
    void removesSurroundingSpacesAndLowerCases(String raw, String normalized) {
        assertThat(EmailAddress.parse(raw).value()).isEqualTo(normalized);
    }

    @Test
    @Verifies("ACCT-AC-02")
    void letterCaseDoesNotMatter() {
        assertThat(EmailAddress.parse("ANA@example.com")).isEqualTo(EmailAddress.parse("ana@Example.COM"));
    }

    @ParameterizedTest
    @ValueSource(strings = {" Ana@Example.COM ", "ÑANDÚ@EJEMPLO.ES", "a@b"})
    @Verifies("ACCT-AC-02")
    void normalizingTwiceChangesNothing(String raw) {
        EmailAddress once = EmailAddress.parse(raw);

        assertThat(EmailAddress.parse(once.value())).isEqualTo(once);
    }

    /** In Turkish, "I".toLowerCase() is a dotless "ı": the rule must not depend on the server's locale. */
    @Test
    @Verifies("ACCT-AC-02")
    void normalizationDoesNotDependOnTheDefaultLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            assertThat(EmailAddress.parse("TITLE@EXAMPLE.COM").value()).isEqualTo("title@example.com");
        } finally {
            Locale.setDefault(original);
        }
    }

    @ParameterizedTest(name = "\"{0}\" is rejected")
    @NullAndEmptySource
    @ValueSource(
            strings = {
                " ",
                "ana",
                "ana@",
                "@example.com",
                "ana@@example.com",
                "ana@exa@mple.com",
                "an a@example.com",
                "ana@exam ple.com"
            })
    @Verifies("ACCT-AC-03")
    void rejectsAnythingThatIsNotLocalAtDomain(String raw) {
        assertThat(EmailAddress.isValid(raw)).isFalse();
        assertThatThrownBy(() -> EmailAddress.parse(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Verifies("ACCT-AC-03")
    void acceptsAtMost254Characters() {
        String domain = "@" + "d".repeat(189) + ".com"; // 194 characters
        String longest = "l".repeat(60) + domain; // 254
        String tooLong = "l".repeat(61) + domain; // 255

        assertThat(EmailAddress.isValid(longest)).isTrue();
        assertThat(EmailAddress.isValid(tooLong)).isFalse();
    }

    @Test
    void errorMessagesDoNotRepeatTheInput() {
        assertThatThrownBy(() -> EmailAddress.parse("secret-person")).hasMessageNotContaining("secret-person");
    }

    @Test
    void anInstanceIsAlwaysNormalized() {
        assertThatThrownBy(() -> new EmailAddress("Ana@example.com")).isInstanceOf(IllegalArgumentException.class);
    }

    /** Personal data must not leak through logs that print objects. */
    @Test
    void toStringDoesNotRevealTheAddress() {
        assertThat(EmailAddress.parse("ana@example.com").toString()).doesNotContain("ana", "example");
    }
}
