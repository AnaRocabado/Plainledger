# 002 — Technical plan

Spec: [spec.md](spec.md) · Approved by the owner on 2026-12-08

> **Amended during task T4 (2026-12-09):** `GET /api/auth/csrf` answers `204` and only sets the cookie, instead of returning the token in the body. With `csrf().spa()`, the value exposed to handlers is masked (protection against BREACH), and the server checks the header against the raw cookie value, so a token taken from the body would be rejected. The web app reads the cookie, as planned.

## Approach

Add Spring Security and Spring Session JDBC to the backend, a new `accounts` feature, protection of personal data at rest, and the first real screens to the frontend.

- **`accounts` feature** (`controller`, `service`, `repository`, `domain`): registration, login, logout, the current account, and the email rule.
- **`shared.security`**: the cross-cutting security configuration (ADR-0003). It holds the filter chain with the explicit public list, CSRF, session fixation, Problem Details for `401`/`403`, and the password encoder. It depends only on Spring Security interfaces, never on `accounts` classes.
- **`shared.crypto`**: encryption of personal data (the email), and the keyed hash used to find an account by email without storing it in plain text.
- **SQL**: SQL lives only in `repository` packages and always uses bind parameters, enforced by an architecture rule.
- **Database**: two Flyway migrations, the `app_user` table and the Spring Session tables (ADR-0008: schema changes only through Flyway).
- **Frontend**: an API client that handles CSRF and Problem Details, server state with TanStack Query, routing with React Router, and the login, register and shell pages.
- **Spec 001**: FOUND-AC-05 is amended (Q7), and the foundation tests that call the API now do so with a session and a CSRF token.

Versions checked on 2026-12-07 for Spring Boot 4.1.2: Spring Security 7.1.2, Spring Session 4.1.1, BouncyCastle 1.87, React Router 8.5, TanStack Query 5.108.

## Design

### API

All paths are under `/api`. Bodies are JSON and errors are Problem Details.

| Method | Path | Session | CSRF token | Success | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/auth/csrf` | public | — | `204`; sets the `XSRF-TOKEN` cookie | — |
| `POST` | `/api/auth/register` | public | required | `201` `{id, email}`, `Location: /api/me`, new `SESSION` cookie | `400`, `403`, `409` |
| `POST` | `/api/auth/login` | public | required | `200` `{id, email}`, new `SESSION` cookie | `400`, `401`, `403` |
| `POST` | `/api/auth/logout` | required | required | `204`; session deleted, cookie cleared | `401`, `403` |
| `GET` | `/api/me` | required | — | `200` `{id, email}` | `401` |

Problem Details bodies:

| Case | `status` | `detail` |
|---|---|---|
| Validation | 400 | `Invalid request content.` plus `errors: [{field, message}]`. Never the rejected value, so a password is never echoed. |
| Wrong email or password | 401 | `Email or password is incorrect.`: identical for both causes (ACCT-AC-06) |
| No valid session | 401 | `Authentication required.` |
| Missing or invalid CSRF token | 403 | `Missing or invalid CSRF token.` |
| Email already registered | 409 | `An account with this email already exists.` (Q1) |

### Security configuration (`shared.security`)

**Filter chain**
- Public (`permitAll`): `GET /api/auth/csrf`, `POST /api/auth/register`, `POST /api/auth/login`, `GET /actuator/health`, and `ERROR` dispatches, so the error page from spec 001 still renders. Everything else needs a session, which gives `401` for unknown paths too (Q7).
- `csrf(csrf -> csrf.spa())`: the token goes in a cookie (`XSRF-TOKEN`) and comes back in a header (`X-XSRF-TOKEN`), with Spring's protection against BREACH. It applies to every unsafe method, login and register included (FR-6).
- `exceptionHandling`: an entry point and an access-denied handler write Problem Details (`401`, `403`) with the shared `JsonMapper`, so security errors never reach the catch-all handler.
- `logout`: `POST /api/auth/logout` invalidates the session (Spring Session deletes the row) and answers `204` with `HttpStatusReturningLogoutSuccessHandler`.
- Disabled: form login, HTTP Basic and the request cache. The API never redirects.

**Login.** `AuthenticationController` (`accounts.controller`) calls the `AuthenticationManager` (`DaoAuthenticationProvider` with an `accounts` `UserDetailsService`). After a successful authentication it:
- changes the session identifier (`ChangeSessionIdAuthenticationStrategy`, ACCT-AC-05),
- rotates the CSRF token (`CsrfAuthenticationStrategy`),
- saves the `SecurityContext` in the session (`HttpSessionSecurityContextRepository`).

Registration reuses the same steps after creating the account (Q2). For an unknown email, `DaoAuthenticationProvider` still hashes a dummy password, so response times do not reveal which emails exist.

**Principal.** `AuthenticatedAccount(UUID id)` in `accounts.service` implements `UserDetails`, and holds **only the identifier**. Spring Session stores the principal in its table, so an email in the principal would sit in the database in plain text (NFR-2). `/api/me` reads and decrypts the email from `app_user`. Later features get the identifier with `@AuthenticationPrincipal` to scope every query (RULE-14).

**Sessions** (`application.properties`):
- `spring.session.timeout=${SESSION_TIMEOUT:1h}` (Q4)
- `server.servlet.session.cookie.http-only=true`
- `server.servlet.session.cookie.same-site=lax`
- `server.servlet.session.cookie.secure=${SESSION_COOKIE_SECURE:false}`: `true` behind HTTPS (FR-5)
- `spring.session.jdbc.initialize-schema=never`: the tables come from Flyway

### Personal data at rest (NFR-1, NFR-2)

**Password: one-way hash, never encryption (Q8).** `DelegatingPasswordEncoder` with `argon2` as the default: Argon2id with the OWASP minimum parameters (19 MiB memory, 2 iterations, parallelism 1, 16-byte salt). Hashes are stored with an `{argon2}` prefix, so the algorithm can change later without breaking existing accounts. Needs `org.bouncycastle:bcprov-jdk18on`.

**Email: encrypted, with a keyed hash to find it.**
- `shared.crypto.PersonalDataCipher` uses AES-256-GCM from the JDK (`javax.crypto`), which also authenticates the data.
  - It uses a random 96-bit nonce for every value, so the same email encrypts differently in every row.
  - The associated data is `app_user.email:<account id>`: a ciphertext copied into another row fails to decrypt.
  - The stored value is a version byte, then the nonce, then the ciphertext with its tag. The version byte leaves room for key rotation.
- `shared.crypto.LookupHasher` computes HMAC-SHA256 of the normalized email with **a second key**. The result goes in `email_lookup`, which is unique and indexed.
  - Login and registration look up and compare this value, never the email itself.
  - Without the key, nobody can compute it, which rules out dictionary attacks on a copied database.
- **Keys.** There are two 256-bit keys, one per purpose: `PLAINLEDGER_EMAIL_KEY` and `PLAINLEDGER_LOOKUP_KEY`, base64. The backend refuses to start without valid keys.
  - `make up` creates `.env` on its first run, with fresh random keys (`openssl rand -base64 32`). `.env` is already ignored by git, so the keys never reach the repository (Q9) and `make up` stays a single command (NFR-01).
  - Docker Compose passes the keys to the backend and stops with a clear message if they are missing.
  - Tests use fixed test keys, which are not secrets.

### SQL injection (NFR-3)

- All SQL goes through Spring Data JDBC repositories, with derived queries or `@Query` using named parameters. Both run as `PreparedStatement`s with bind parameters. No SQL text is ever built from input.
- Login never puts the email into SQL. It queries by its keyed hash, a byte array passed as a parameter.
- **New architecture rule:** JDBC and SQL APIs (`java.sql..`, `org.springframework.jdbc..`) may only be used in `repository` packages, proven with a fixture, like the other rules. That keeps the places where SQL can exist small and reviewable.
- CodeQL, already in CI, includes the `java/sql-injection` query for queries built from user input.
- `CLAUDE.md` gets the rule: SQL only in repositories, always with bind parameters, never by concatenating input.

### Data model (Flyway)

- `V1__create_app_user.sql`:
  - columns: `id uuid primary key`, `email_ciphertext bytea not null`, `email_lookup bytea not null unique`, `password_hash varchar(255) not null`, `created_at timestamptz not null default now()`;
  - `check (octet_length(email_lookup) = 32)`.
  - There is no plain-text email column.
  - The table is called `app_user`, as in `docs/architecture.md`: `user` is a reserved word, and "account" could be confused with exchange accounts.
- `V2__create_spring_session_tables.sql`: the official PostgreSQL schema shipped in `spring-session-jdbc` 4.1.1, copied unchanged.

### Domain (`accounts.domain`)

`EmailAddress`: plain Java, with the FR-1 rule in one place.
- It normalizes the email: trim, then lower case (`Locale.ROOT`).
- It accepts only `local@domain` shapes of at most 254 characters, with no spaces.
- Normalization happens before the keyed hash, so `ANA@example.com` and `ana@example.com` find the same account.
- Tested with unit tests: normalization is idempotent, letter case does not matter, invalid shapes are rejected.

### Backend layers

| Package | Classes |
|---|---|
| `accounts.controller` | `AuthenticationController` (`/api/auth/*`), `AccountController` (`/api/me`); request records normalize the email in their constructor and are validated with Bean Validation |
| `accounts.service` | `AccountService` (registration, duplicate check plus the unique constraint for races, encrypting and decrypting the email), `AccountUserDetailsService`, `AuthenticatedAccount`, `EmailAlreadyRegisteredException extends ErrorResponseException` (409) |
| `accounts.repository` | `AppUserRepository` (Spring Data JDBC, find by `email_lookup`), `AppUserRow` |
| `shared.security` | `SecurityConfiguration`, `ProblemDetailsAuthenticationEntryPoint`, `ProblemDetailsAccessDeniedHandler`, password encoder bean |
| `shared.crypto` | `PersonalDataCipher`, `LookupHasher`, key properties that fail at startup if invalid |
| `shared.controller` | `ApiExceptionHandler`: adds field `errors` to validation Problem Details, and rethrows `AccessDeniedException`/`AuthenticationException` to Spring Security (follow-up from spec 001) |

The password length (12 to 128) is counted in Unicode code points, so an emoji counts as one character. It uses a small custom constraint, because `@Size` counts UTF-16 units.

### Frontend

- **API client** (`src/api/`): `fetch` with same-origin credentials. Before a `POST`, `PUT`, `PATCH` or `DELETE`, it reads `XSRF-TOKEN` (fetching `/api/auth/csrf` if it is missing) and sends `X-XSRF-TOKEN`. Problem Details become an `ApiError {status, detail, errors}`. After login, registration and logout it fetches a fresh token, because the server rotates it.
- **State**: TanStack Query. `useCurrentAccount()` reads `/api/me`, and a `401` means anonymous. Login, registration and logout update that query.
- **Routes** (React Router): `/login`, `/register`, and `/` behind a guard that sends anonymous visitors to `/login` (ACCT-AC-14). The shell shows the email and a "Log out" button (ACCT-AC-13).
- **Forms**: controlled inputs that show the API's `detail` and the message for each field.

### Changes to spec 001 (Q7)

1. Amend FOUND-AC-05: "Given an authenticated client, when it requests an unknown path under `/api`, then it receives `404` ...". This is a spec change with a changelog row; the spec stays `done`, so the gate keeps enforcing it.
2. Update the foundation tests that call the API:
   - `ProblemDetailsTest` and `DecimalJsonWebTest` (MockMvc) send an authenticated user and a CSRF token (`spring-security-test`).
   - `UnexpectedErrorIT` logs in through the real API.
   - The FOUND-AC-05 smoke test logs in first; a new smoke test checks the anonymous `401`.

## Decisions

| Decision | Alternatives considered | Why |
|---|---|---|
| Password as a one-way hash (Q8) | Encrypting the password | Whoever has the key can reverse encryption and recover every password. Nobody can reverse a hash, and login only needs to compare. Hashing is the standard (OWASP, NIST). |
| Argon2id, OWASP parameters, behind `DelegatingPasswordEncoder` | BCrypt (Spring's default); PBKDF2; scrypt | BCrypt rejects passwords over 72 bytes in Spring Security 7.1 (checked: `IllegalArgumentException`), which conflicts with Q3's 128 characters. PBKDF2 is the weakest against GPUs. Argon2id is OWASP's first choice; about 20 ms per hash here. |
| Email encrypted in the application with AES-256-GCM (JDK) | `pgcrypto` in SQL; disk or volume encryption only; Google Tink | With `pgcrypto`, the key travels inside SQL statements and can end up in database logs. Disk encryption does not protect a dump or a backup. Tink is a good library, but it adds a dependency and keyset management for a single field; the JDK primitive is enough, and authenticated. |
| Lookup by a keyed hash, HMAC-SHA256 (a "blind index") | Deterministic encryption (AES-SIV, not in the JDK); decrypting every row to find one | Equal emails give equal hashes, so the database can enforce uniqueness and look accounts up by index. Without the key, the hash cannot be computed or reversed by guessing. |
| Two keys, one per purpose | One key for encryption and hashing | Reusing a key across algorithms is a classic mistake; separate keys can also be rotated separately. |
| Keys generated locally by `make up`, outside git | Default keys committed to the repository; manual setup | A key in a public repository protects nothing. Manual setup would break NFR-01 (one command). |
| SQL only in repositories, with bind parameters, enforced by ArchUnit | Rely on code review alone | Bind parameters make injection impossible. The rule keeps SQL in a few reviewable places, and CodeQL checks the rest. |
| Principal holds only the account identifier | Principal with the email | Spring Session stores the principal in the database, and the email would be there in plain text. |
| JSON login endpoint built on `AuthenticationManager` | `formLogin` (form-encoded, redirects); HTTP Basic (credentials on every request) | An SPA posts JSON and expects Problem Details. Session fixation and CSRF rotation are explicit and testable. |
| CSRF with cookie-to-header (`csrf.spa()`) | Token only in the session, read through an endpoint; no CSRF with `SameSite` cookies only | The standard SPA pattern in Spring Security 7. `SameSite=Lax` alone does not protect against same-site attacks, and NFR-06 requires CSRF protection. |
| Spring Session tables created by Flyway | `spring.session.jdbc.initialize-schema=always` | ADR-0008: one migration mechanism. Boot would not create them on PostgreSQL anyway (its default is `embedded`). |
| `401` for unknown paths without a session | `404` for everyone | Q7: the API does not reveal which endpoints exist. |
| React Router + TanStack Query | Hand-written routing and state; Redux | Both are standard, small, and do exactly what is needed: routes with a guard, and server state with invalidation after login and logout. |
| Frontend tests mock the API client module | Mock Service Worker | Enough to verify what the user sees, without another dependency. Real HTTP is covered by backend and smoke tests. |
| Persistence test (ACCT-AC-12) as its own `make` target | Inside `make smoke` | It restarts the stack, which takes about a minute. CI runs it in the stack job; locally it runs on demand. |
| No jqwik in this feature | Property tests for the email rule | Boot 4.1 uses JUnit 6, and jqwik 1.10.2 targets JUnit Platform 1.14: a compatibility risk. Email normalization is fully covered by example tests. Property tests start in spec 004, where they matter. |

New ADRs:
- **ADR-0010** — Password hashing with Argon2id: it outlives this feature, and every stored password depends on it.
- **ADR-0011** — React Router and TanStack Query in the frontend: they shape every future screen.
- **ADR-0012** — Encryption of personal data at rest: AES-GCM, the blind index, and key management. Every future piece of personal data follows it.

## Test strategy

| AC | Level | Test |
|---|---|---|
| ACCT-AC-01 | Integration (real HTTP, PostgreSQL) | `AuthenticationIT#registeringLogsTheVisitorIn` |
| ACCT-AC-02 | Unit + integration | `EmailAddressTest`; `AuthenticationIT#registeringAnExistingEmailIsAConflict` |
| ACCT-AC-03 | Web (MockMvc) | `RegistrationValidationTest`: each invalid email or password; the body names the fields and never echoes the password |
| ACCT-AC-04 | Integration | `PersonalDataAtRestIT#passwordAppearsNowhereAndHashesDiffer`: also checks that the password appears in no response and no log line (output capture) |
| ACCT-AC-05 | Integration | `AuthenticationIT#loginRotatesTheSessionAndSetsSecureCookieFlags` |
| ACCT-AC-06 | Integration | `AuthenticationIT#failedLoginLooksTheSameForAWrongPasswordAndAnUnknownEmail` |
| ACCT-AC-07 | Integration | `AuthenticationIT#currentAccountIsTheLoggedInUserOnly` |
| ACCT-AC-08 | Integration | `AuthenticationIT#logoutEndsTheSessionOnTheServer` (replays the old cookie) |
| ACCT-AC-09 | Integration | `CsrfIT`: register, login, logout and an authenticated `POST` without a token and with a wrong one; nothing changes |
| ACCT-AC-10 | Integration | `SecureByDefaultIT`: enumerates every mapped endpoint from Spring MVC's handler mappings and calls each without a session; plus unknown paths (`401` anonymous, `404` authenticated) |
| ACCT-AC-11 | Integration | `SessionExpiryIT`, with `spring.session.timeout=2s` |
| ACCT-AC-12 | Stack | `tools/smoke/persistence.test.mjs` (`make smoke-persistence`): log in, `make down` and `make up`, the cookie still works and the email still reads; `make reset` and `make up`, the login fails |
| ACCT-AC-13 | Frontend | `LoginPage.test.tsx`, `RegisterPage.test.tsx` |
| ACCT-AC-14 | Frontend | `AppRoutes.test.tsx` |
| ACCT-AC-15 | Integration + unit | `PersonalDataAtRestIT#emailAppearsNowhereInPlainText`: reads every column of every table (`information_schema`), sessions included, as text and as bytes, and searches for the email; login and duplicate registration still work. `PersonalDataCipherTest`: round trip; the same email encrypts differently every time; tampering, a different row identifier or a wrong key are rejected. `LookupHasherTest`: the same input gives the same hash; a different key gives a different one. |
| ACCT-AC-16 | Integration + architecture | `SqlInjectionIT`: injection payloads in email and password for registration and login give `400` or `401`, no session, and identical tables and row counts. `ArchitectureTest`: JDBC outside a repository package is a violation (fixture). |

Shared test support: `ApiTestClient`, a small HTTP client for integration tests with a cookie jar and CSRF handling, also used by `UnexpectedErrorIT`.

## Risks

- **Every existing web test changes** once Spring Security is on the classpath (session and CSRF required). The first implementation task updates them together with the security configuration, so CI stays green and spec 001 stays enforced.
- **Losing the local keys** (deleting `.env`) makes the stored emails unreadable. Locally, `make reset` starts over; this is documented in the README. Key rotation is not implemented; the version byte leaves room for it.
- **Slower integration tests**: each distinct Spring context starts its own PostgreSQL container. Mitigation: one shared context configuration for most tests; only `SessionExpiryIT` needs its own (short timeout).
- **Smoke tests without a cookie jar**: Node's `fetch` keeps no cookies. A small helper handles `Set-Cookie` and the CSRF header.
- **React Router 8 is a new major version.** The first frontend task confirms its API before building the pages.
- **Brute force** stays possible (Q5, out of scope). It is listed in `verification.md` as a known risk.
