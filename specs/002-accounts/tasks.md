# 002 — Tasks

Plan: [plan.md](plan.md)

Each task is one commit that leaves the build green, created only after the owner confirms it. Tick a task only when its checks are green. The first implementation task (T2) sets the spec to `in-progress`.

- [x] **T1** — Write ADR-0010 (Argon2id for passwords), ADR-0011 (React Router and TanStack Query) and ADR-0012 (encryption of personal data at rest), and add them to the ADR index
  - Covers: plan decisions (no AC)
  - Done when: the three ADRs record context, decision, consequences and alternatives, as approved in the plan

- [x] **T2** — Add the email rule and the personal data primitives, without Spring wiring: `EmailAddress` (`accounts.domain`), `PersonalDataCipher` (AES-256-GCM) and `LookupHasher` (HMAC-SHA256) (`shared.crypto`)
  - Covers: ACCT-AC-02 (normalization), ACCT-AC-15 (encryption properties)
  - Done when, in unit tests:
    - normalization is idempotent and ignores letter case;
    - invalid shapes and lengths are rejected;
    - the same email encrypts differently every time, and round-trips;
    - tampering, a different row identifier or a wrong key are rejected;
    - the lookup hash is deterministic and depends on the key.

- [ ] **T3** — Store accounts. Without turning on web security yet, add:
  - `spring-security-crypto` and BouncyCastle, and the Argon2id password encoder;
  - key properties that fail at startup if invalid, with fixed test keys for integration tests;
  - the Flyway migration for `app_user`, `AppUserRow`, `AppUserRepository`;
  - `AccountService.register`, with `EmailAlreadyRegisteredException` and the unique constraint for races;
  - `make up` generating `.env` keys on its first run, Compose passing them to the backend, and a README note.
  - Covers: ACCT-AC-02 (duplicate at service level), ACCT-AC-04 (stored hash)
  - Done when:
    - integration tests show the stored row has no plain-text email or password, and two equal passwords give different hashes;
    - a duplicate email is rejected, also under a race;
    - `make up` works from a fresh clone, and `.env` is ignored by git.

- [ ] **T4** — Turn on Spring Security with registration, login and the current account:
  - `SecurityConfiguration` (public list, `csrf.spa()`, Problem Details for `401`/`403`, `ERROR` dispatch);
  - the Spring Session tables migration and session properties;
  - `AuthenticatedAccount` (identifier only) and `AccountUserDetailsService`;
  - `AuthenticationController` (`csrf`, `register`, `login`) and `AccountController` (`/api/me`);
  - in `ApiExceptionHandler`, field errors without rejected values, and security exceptions rethrown;
  - `ApiTestClient`.

  In the same commit, so that spec 001 stays enforced:
  - amend FOUND-AC-05 for authenticated clients (Q7);
  - update `ProblemDetailsTest`, `DecimalJsonWebTest`, `UnexpectedErrorIT` and the smoke tests to use a session and a CSRF token.
  - Covers: ACCT-AC-01, ACCT-AC-02, ACCT-AC-03, ACCT-AC-05, ACCT-AC-06, ACCT-AC-07, FOUND-AC-05
  - Done when: `make verify` and `make smoke` pass; the traceability gate keeps spec 001 at 10/10

- [ ] **T5** — Add logout, and prove CSRF and secure-by-default behavior: logout (`204`, session deleted), `CsrfIT`, and `SecureByDefaultIT`, which enumerates every mapped endpoint and checks unknown paths (`401` anonymous, `404` authenticated)
  - Covers: ACCT-AC-08, ACCT-AC-09, ACCT-AC-10
  - Done when: the three integration tests pass. `SecureByDefaultIT` fails if an endpoint is added without protection (checked once with a temporary unprotected endpoint).

- [ ] **T6** — Prove personal data at rest and SQL injection protection:
  - `PersonalDataAtRestIT`: every column of every table, sessions included, read as text and as bytes; no password or email; nothing in responses or logs;
  - `SqlInjectionIT`: payloads in registration and login;
  - the ArchUnit rule that JDBC is only used in `repository` packages, with a fixture;
  - the SQL rule in `CLAUDE.md`.
  - Covers: ACCT-AC-04, ACCT-AC-15, ACCT-AC-16
  - Done when: the tests pass, and the new rule fails on its fixture (mutation check)

- [ ] **T7** — Prove sessions over time: `SessionExpiryIT` with a 2-second timeout, and `tools/smoke/persistence.test.mjs` with `make smoke-persistence` (`make down`/`make up` keep the session and the email; `make reset` removes the account), run in the CI stack job
  - Covers: ACCT-AC-11, ACCT-AC-12
  - Done when: both pass locally and in CI

- [ ] **T8** — Frontend base: React Router 8 (its API confirmed first) and TanStack Query; the API client with CSRF and Problem Details; `useCurrentAccount()`; routes `/login`, `/register` and a guarded `/` with the shell (email and "Log out")
  - Covers: ACCT-AC-14, ACCT-AC-13 (shell)
  - Done when: `npm run check` passes; the guard and logout tests pass

- [ ] **T9** — Frontend forms: login and register pages, which show the API's `detail` and field errors and go to the shell on success
  - Covers: ACCT-AC-13
  - Done when: `npm run check` passes, and the stack works in a browser: register, log out, log in

- [ ] **T10** — Verify the feature (`/verify`):
  - `make verify`, `make smoke`, `make smoke-persistence` and `make traceability`;
  - the independent review by `spec-verifier`;
  - `verification.md`, with brute force listed as a known risk (Q5);
  - `docs/architecture.md` updated (`APP_USER` columns, sessions and keys);
  - the spec set to `done`.
  - Done when: all 16 ACCT ACs and all 10 FOUND ACs show passing tests in CI
