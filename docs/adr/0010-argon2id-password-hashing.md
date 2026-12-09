# ADR-0010: Password hashing with Argon2id

- **Status:** Accepted (2026-12-08, with the plan of spec 002)
- **Date:** 2026-12-08

## Context

Accounts (spec 002) store a password for every user. A leaked database, a backup or a copied volume must not reveal those passwords (NFR-06, spec 002 NFR-1). The owner set the password length to 12–128 characters (spec 002 Q3), and decided that passwords are hashed, never encrypted (Q8): whoever has an encryption key can recover every password, while a hash cannot be reversed and login only needs to compare.

The hash must be slow and salted, so that an attacker with a copy of the database cannot test billions of guesses per second.

## Decision

Passwords are hashed with **Argon2id**, through Spring Security's `Argon2PasswordEncoder`, with the OWASP minimum parameters:

| Parameter | Value |
|---|---|
| Memory | 19 MiB |
| Iterations | 2 |
| Parallelism | 1 |
| Salt | 16 random bytes per password |
| Hash | 32 bytes |

The encoder sits behind a `DelegatingPasswordEncoder` whose default is `argon2`. Stored values look like `{argon2}$argon2id$v=19$m=19456,t=2,p=1$<salt>$<hash>`: the prefix names the algorithm and the parameters travel with every hash. The Argon2 implementation comes from BouncyCastle (`bcprov-jdk18on`).

## Consequences

- ✅ Memory-hard: every guess costs 19 MiB of memory, which makes GPU and ASIC attacks much more expensive than with BCrypt or PBKDF2.
- ✅ Passwords up to 128 characters (and more) work as they are; there is no 72-byte limit.
- ✅ The prefix allows a future change of algorithm or parameters: old hashes keep working and can be upgraded at the next login.
- ⚠️ Each hash costs about 20–25 ms and 19 MiB on the server. Fine for logins and registrations at this scale; it bounds how many can run at the same time.
- ⚠️ One more dependency (BouncyCastle), kept up to date by Dependabot.
- ⚠️ A slow hash protects against offline attacks on a copied database, not against online guessing. Throttling failed logins is out of scope for the MVP (spec 002 Q5).

## Alternatives considered

- **BCrypt** (Spring Security's default) — not memory-hard, and Spring Security 7.1 rejects passwords longer than 72 bytes with an `IllegalArgumentException` (checked), which conflicts with the 128-character rule.
- **PBKDF2** — standard and FIPS-friendly, but the weakest of the options against GPUs.
- **scrypt** — memory-hard too, but Argon2id is OWASP's first recommendation and the more studied design.
- **Encrypting the password** — reversible by whoever has the key; rejected by the owner (Q8).
