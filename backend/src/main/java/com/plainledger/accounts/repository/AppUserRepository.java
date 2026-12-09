package com.plainledger.accounts.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.Repository;

/**
 * Accounts are found by identifier or by the keyed hash of their email, never by the email itself.
 *
 * <p>Queries on {@code email_lookup} are written out because Spring Data cannot derive a query on a
 * {@code byte[]} property; values are still passed as bind parameters, never concatenated.
 */
public interface AppUserRepository extends Repository<AppUserRow, UUID>, AppUserInserts {

    Optional<AppUserRow> findById(UUID id);

    @Query("select * from app_user where email_lookup = :emailLookup")
    Optional<AppUserRow> findByEmailLookup(byte[] emailLookup);

    @Query("select exists (select 1 from app_user where email_lookup = :emailLookup)")
    boolean existsByEmailLookup(byte[] emailLookup);
}
