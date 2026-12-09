package com.plainledger.accounts.service;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainledger.TestcontainersConfiguration;
import com.plainledger.accounts.domain.Account;
import com.plainledger.accounts.domain.EmailAddress;
import com.plainledger.testsupport.Verifies;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/** How accounts are stored, against a real PostgreSQL (spec 002, task T3). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccountStorageIT {

    private static final String PASSWORD = "correct horse battery staple";

    @Autowired
    AccountService accounts;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void startWithoutAccounts() {
        jdbc.sql("delete from app_user").update();
    }

    @Test
    @Verifies("ACCT-AC-04")
    void storesOnlyASaltedArgon2idHashOfThePassword() {
        accounts.register(EmailAddress.parse("ana@example.com"), PASSWORD);
        accounts.register(EmailAddress.parse("bob@example.com"), PASSWORD);

        List<String> hashes = jdbc.sql("select password_hash from app_user")
                .query(String.class)
                .list();

        assertThat(hashes)
                .hasSize(2)
                .allSatisfy(hash -> assertThat(hash)
                        .startsWith("{argon2}$argon2id$v=19$m=19456,t=2,p=1$")
                        .doesNotContain(PASSWORD));
        assertThat(hashes.get(0)).isNotEqualTo(hashes.get(1));
        assertThat(passwordEncoder.matches(PASSWORD, hashes.get(0))).isTrue();
    }

    @Test
    @Verifies("ACCT-AC-15")
    void storesTheEmailOnlyEncryptedAndReadsItBack() {
        Account account = accounts.register(EmailAddress.parse(" Ana@Example.COM "), PASSWORD);

        Map<String, Object> row = jdbc.sql("select * from app_user").query().singleRow();

        for (Object value : row.values()) {
            if (value instanceof byte[] bytes) {
                assertThat(containsSequence(bytes, "ana@example.com".getBytes(UTF_8)))
                        .isFalse();
            } else {
                assertThat(String.valueOf(value)).doesNotContainIgnoringCase("ana@example.com");
            }
        }
        assertThat((byte[]) row.get("email_lookup")).hasSize(32);
        assertThat(account.email().value()).isEqualTo("ana@example.com");
        assertThat(accounts.findById(account.id())).contains(account);
    }

    @Test
    @Verifies("ACCT-AC-02")
    void rejectsAnEmailThatIsAlreadyRegisteredWhateverItsLetterCase() {
        accounts.register(EmailAddress.parse("ana@example.com"), PASSWORD);

        assertThatThrownBy(() -> accounts.register(EmailAddress.parse(" ANA@Example.com "), PASSWORD))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        assertThat(accountCount()).isEqualTo(1);
    }

    /** The duplicate check and the insert are two steps: the unique constraint has the last word. */
    @Test
    @Verifies("ACCT-AC-02")
    void concurrentRegistrationsOfTheSameEmailCreateExactlyOneAccount() throws Exception {
        int attempts = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(attempts)) {
            List<Future<String>> outcomes = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                outcomes.add(pool.submit(() -> {
                    start.await();
                    try {
                        accounts.register(EmailAddress.parse("race@example.com"), PASSWORD);
                        return "created";
                    } catch (EmailAlreadyRegisteredException duplicate) {
                        return "conflict";
                    }
                }));
            }
            start.countDown();
            for (Future<String> outcome : outcomes) {
                results.add(outcome.get()); // any other exception fails the test here
            }
        }

        assertThat(results).filteredOn("created"::equals).hasSize(1);
        assertThat(results).filteredOn("conflict"::equals).hasSize(attempts - 1);
        assertThat(accountCount()).isEqualTo(1);
    }

    private long accountCount() {
        return jdbc.sql("select count(*) from app_user").query(Long.class).single();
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
