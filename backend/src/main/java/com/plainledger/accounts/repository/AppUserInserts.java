package com.plainledger.accounts.repository;

/**
 * Explicit insert for {@link AppUserRow}. The identifier is chosen before saving, because the
 * encrypted email is bound to it; Spring Data's {@code save} would treat a row with an identifier as
 * an update.
 */
public interface AppUserInserts {

    AppUserRow insert(AppUserRow row);
}
