package com.plainledger.accounts.repository;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A row of {@code app_user}: the email only encrypted, next to its lookup hash, and the password
 * only as a hash (ADR-0010, ADR-0012). {@link #toString()} shows the identifier only.
 */
@Table("app_user")
@SuppressWarnings("ArrayRecordComponent") // a persistence row: never compared or used as a key
public record AppUserRow(
        @Id UUID id, byte[] emailCiphertext, byte[] emailLookup, String passwordHash, Instant createdAt) {

    @Override
    public String toString() {
        return "AppUserRow[id=" + id + "]";
    }
}
