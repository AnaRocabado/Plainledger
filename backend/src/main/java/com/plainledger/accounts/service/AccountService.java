package com.plainledger.accounts.service;

import com.plainledger.accounts.domain.Account;
import com.plainledger.accounts.domain.EmailAddress;
import com.plainledger.accounts.repository.AppUserRepository;
import com.plainledger.accounts.repository.AppUserRow;
import com.plainledger.shared.crypto.LookupHasher;
import com.plainledger.shared.crypto.PersonalDataCipher;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and reads accounts. The email is stored only encrypted, next to its keyed hash, and the
 * password only as an Argon2id hash (ADR-0010, ADR-0012).
 */
@Service
public class AccountService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PersonalDataCipher emailCipher;
    private final LookupHasher emailLookup;

    public AccountService(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            PersonalDataCipher emailCipher,
            LookupHasher emailLookup) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.emailCipher = emailCipher;
        this.emailLookup = emailLookup;
    }

    /**
     * Creates an account for an email that has none yet.
     *
     * @throws EmailAlreadyRegisteredException if an account already uses this email, including when
     *     another registration of the same email wins a race
     */
    @Transactional
    public Account register(EmailAddress email, String password) {
        byte[] lookup = emailLookup.hash(email.value());
        if (users.existsByEmailLookup(lookup)) {
            throw new EmailAlreadyRegisteredException();
        }
        UUID id = UUID.randomUUID();
        AppUserRow row = new AppUserRow(
                id,
                emailCipher.encrypt(email.value(), emailAssociatedData(id)),
                lookup,
                passwordEncoder.encode(password),
                Instant.now());
        try {
            users.insert(row);
        } catch (DuplicateKeyException concurrentRegistration) {
            // The check above and the insert are two steps; the unique constraint has the last word.
            throw new EmailAlreadyRegisteredException();
        }
        return new Account(id, email);
    }

    @Transactional(readOnly = true)
    public Optional<Account> findById(UUID id) {
        return users.findById(id).map(this::toAccount);
    }

    /** The principal for a login, with the stored hash that the password is checked against. */
    @Transactional(readOnly = true)
    Optional<AuthenticatedAccount> findForAuthentication(EmailAddress email) {
        return users.findByEmailLookup(emailLookup.hash(email.value()))
                .map(row -> new AuthenticatedAccount(row.id(), row.passwordHash()));
    }

    private Account toAccount(AppUserRow row) {
        String email = emailCipher.decrypt(row.emailCiphertext(), emailAssociatedData(row.id()));
        return new Account(row.id(), new EmailAddress(email));
    }

    /** Binds the encrypted email to its row: a value copied into another row does not decrypt. */
    static String emailAssociatedData(UUID id) {
        return "app_user.email:" + id;
    }
}
