# ADR-0012: Encryption of personal data at rest

- **Status:** Accepted (2026-12-08, with the plan of spec 002)
- **Date:** 2026-12-08

## Context

The owner requires that the email never be stored in plain text (spec 002 NFR-2). The email is personal data. A copied database, backup or Docker volume must not reveal who uses Plainledger.

At the same time:
- login must find the account by email;
- each email must identify exactly one account;
- the app must still be able to show the user their own email.

The keys must never be in the repository (NFR-06), and the system must still start with one command (NFR-01). Every future piece of personal data will face the same requirements.

## Decision

Personal data is **encrypted in the application** before it reaches the database. Where the app must find a record by that data, a **keyed hash** is stored next to the ciphertext. This is often called a blind index.

**Encryption: AES-256-GCM** from the JDK (`javax.crypto`). GCM is authenticated encryption, so any tampering with a stored value is detected.
- Every value gets a random 96-bit nonce, so the same email encrypts differently in every row.
- The associated data binds the value to its column and row (`app_user.email:<account id>`). A ciphertext copied into another row fails to decrypt.
- The stored format is a version byte, then the nonce, then the ciphertext with its tag. The version byte leaves room for key rotation.

**Lookup: HMAC-SHA256** of the normalized email, computed with a second key.
- It is stored in a unique, indexed column (`email_lookup`).
- Equal emails give equal hashes, so the database enforces uniqueness and login finds the account by index.
- Without the key, the hash cannot be computed, which rules out testing a list of known emails against a copied database.

**Keys.** There are two 256-bit keys, one per purpose: `PLAINLEDGER_EMAIL_KEY` and `PLAINLEDGER_LOOKUP_KEY`, in base64.
- The backend refuses to start without valid keys.
- Locally, `make up` generates both in `.env` on its first run. `.env` is ignored by git.
- A real deployment would read them from a secret manager.

**Sessions.** Spring Session stores the logged-in principal in the database, so the principal holds only the account identifier, never the email.

## Consequences

- ✅ A copied database, backup or volume reveals neither the emails nor, without the lookup key, whether a given email is registered.
- ✅ Login and uniqueness still use an index; the cost per request is a few microseconds.
- ✅ Swapping encrypted values between rows is detected.
- ⚠️ Losing the keys makes the stored emails unreadable. Locally, `make reset` starts over; a deployment must back up its keys.
- ⚠️ Key rotation is not implemented yet; the version byte reserves the room for it.
- ⚠️ It does not protect against a compromised running application, which holds the keys to work.
- ⚠️ SQL can no longer search or sort by email (for example, partial matches). Not needed by any feature in scope.

## Alternatives considered

- **`pgcrypto` in SQL** — the key travels inside every SQL statement and can end up in database logs.
- **Disk or volume encryption only** — protects a stolen disk, but not a database dump or a backup.
- **Google Tink** — a well-designed library, but a dependency and keyset management for a single field. The JDK's authenticated AES-GCM is enough.
- **Deterministic encryption (AES-SIV) instead of a separate hash** — not in the JDK, and it reveals equality just as the keyed hash does, with more complexity.
- **Storing only a hash of the email** — the app could no longer show the user their own email.
