---
id: "002"
title: Accounts
prefix: ACCT
status: in-progress
---

# 002 — Accounts

## Context

Plainledger is multi-user, and every ledger is private. Before anyone can record a transaction (spec 003), they need an account, a way to prove who they are, and the guarantee that the API only ever answers with their own data (RULE-14).

This spec builds the security base that every later feature relies on: registration, login, logout, the current account, and an API that is secure by default. It follows ADR-0007: server-side sessions stored in PostgreSQL, an `HttpOnly` cookie, CSRF protection, and one origin for the app and the API.

Personal data is protected at rest: the password is stored only as a one-way hash, the email only encrypted, and no input ever becomes part of a SQL statement.

It also closes two follow-ups from the verification of spec 001:
- Spring Security errors must remain Problem Details instead of becoming 500s.
- Data must survive `make down` / `make up` and disappear with `make reset`.

Builds on: RULE-14, NFR-06, ADR-0007, ADR-0008, and the error format of spec 001 (FOUND-AC-05, FOUND-AC-10).

## Scope

**In scope**
- Register with an email and a password; log in; log out; read the current account.
- Sessions: the cookie, idle expiry, survival across restarts, CSRF protection.
- An API that is secure by default: every endpoint requires a session unless it is explicitly public.
- Web app: register and login pages, a logged-in shell with the user's email and a log-out action, and the login page for anonymous visitors.

**Out of scope**
- Email verification, password reset, changing the email or the password, deleting the account.
- Social login, multi-factor authentication, "remember me", roles and administration.
- Throttling or locking repeated failed logins: a known risk, to be addressed before any public deployment (Q5).
- A demo account with sample data (Phase 3).

## Requirements

- **FR-1** — A visitor can register with an email address and a password. The email is normalized (surrounding spaces removed, lower case) and identifies exactly one account. Passwords have 12 to 128 characters, with no composition rules.
- **FR-2** — A registered user can log in with their email and password. A failed login does not reveal whether the email is registered.
- **FR-3** — A logged-in user can log out. The session ends on the server, not only in the browser.
- **FR-4** — A logged-in user can read their own account: identifier and email. The password, or anything derived from it, is never returned.
- **FR-5** — The session lives in a cookie that is `HttpOnly` and `SameSite=Lax`, and also `Secure` when the app is served over HTTPS. The session:
  - gets a new identifier at login,
  - expires after 1 hour without requests,
  - survives restarts of the backend and of the whole stack.
- **FR-6** — Every state-changing request (`POST`, `PUT`, `PATCH`, `DELETE`) requires a valid CSRF token, registration and login included.
- **FR-7** — Every API endpoint requires a session, except an explicit public list: registration, login, obtaining a CSRF token, and the health check.
- **FR-8** — Authentication and authorization errors are Problem Details: `401` without a valid session, `403` for a missing or invalid CSRF token.
- **FR-9** — The web app has register and login pages. When logged in, it shows the user's email and a log-out action. Anonymous visitors of any other page get the login page.
- **NFR-1** — Passwords are stored only as a salted, slow adaptive hash (NFR-06), never encrypted. They never appear in the database, logs, responses or error messages.
- **NFR-2** — The email is stored encrypted. It never appears in plain text in the database, sessions included, yet accounts are still found by email and each email still identifies one account. The encryption keys are never stored in the repository.
- **NFR-3** — No input becomes part of a SQL statement: every query passes values as bind parameters, so SQL injection is not possible, in login or anywhere else.

## Acceptance criteria

- **ACCT-AC-01** — Given no account for `ana@example.com`, when a visitor registers with the email `" Ana@Example.COM "` and a valid password, then the API responds `201` with the new account's identifier and the email `ana@example.com`, the response contains no password or hash, and the visitor is logged in: the returned session cookie authenticates the next request. *(FR-1, FR-4, FR-5)*
- **ACCT-AC-02** — Given an account for `ana@example.com`, when anyone registers with `ANA@example.com`, then the API responds `409` Problem Details and no second account exists. *(FR-1)*
- **ACCT-AC-03** — Given a registration request, when the email is not of the form `local@domain` or is longer than 254 characters, or the password has fewer than 12 or more than 128 characters, then the API responds `400` Problem Details naming each invalid field, and no account is created. *(FR-1)*
- **ACCT-AC-04** — Given two accounts registered with the same password, when the database is read, then the password appears nowhere in it and the two stored hashes differ. *(NFR-1)*
- **ACCT-AC-05** — Given a registered user, when they log in with their email (in any letter case) and the right password, then the API responds `200` with their account and a session cookie that is `HttpOnly` and `SameSite=Lax`, whose identifier differs from the session the client had before logging in. *(FR-2, FR-5)*
- **ACCT-AC-06** — Given a registered user, when someone logs in with a wrong password, or with an email that is not registered, then the API responds `401` with the same Problem Details body in both cases, and no session is authenticated. *(FR-2, FR-8)*
- **ACCT-AC-07** — Given a logged-in user, when they ask for the current account, then they receive `200` with their identifier and email and nothing else. Without a session, the same request gets `401` Problem Details. *(FR-4, FR-8)*
- **ACCT-AC-08** — Given a logged-in user, when they log out, then the API responds `204`, and a request that replays the old session cookie gets `401`. *(FR-3)*
- **ACCT-AC-09** — Given a client with a valid session, when it sends a state-changing request without a CSRF token or with a wrong one, then the API responds `403` Problem Details and nothing changes. Registration and login without a valid token are rejected the same way. *(FR-6, FR-8)*
- **ACCT-AC-10** — Given the running application, when each of its API endpoints is called without a session, then every endpoint outside the public list (registration, login, CSRF token, health) responds `401` Problem Details, including endpoints added after this spec. An unknown path under `/api` also responds `401` to an anonymous client (Q7). *(FR-7, FR-8)*
- **ACCT-AC-11** — Given a logged-in user, when the idle timeout passes without requests (1 hour, configurable), then the session cookie no longer authenticates and the API responds `401`. *(FR-5)*
- **ACCT-AC-12** — Given a logged-in user on the stack started by `make up`, when the stack is stopped and started again (`make down`, `make up`), then the same session cookie still authenticates. After `make reset` and `make up`, the account no longer exists. *(FR-5)*
- **ACCT-AC-13** — Given the web app, when a visitor registers or logs in successfully, then it shows the app shell with their email and a log-out action. When the API rejects the request, the form shows the API's error message. *(FR-9)*
- **ACCT-AC-14** — Given an anonymous visitor, when they open any page other than register or login, then the web app shows the login page. After logging out, the logged-in shell is no longer shown. *(FR-9)*
- **ACCT-AC-15** — Given a registered, logged-in user, when every table of the database is read, sessions included, then their email appears nowhere in plain text. Logging in with that email still works, and registering it again is still a `409`. *(NFR-2)*
- **ACCT-AC-16** — Given a registered user, when someone registers or logs in with SQL injection payloads in the email or the password, such as `' OR '1'='1`, `admin'--` or `'; DROP TABLE app_user; --`, then the API answers as for any other invalid input (`400` or `401`), no session is authenticated, and the database content is unchanged. *(NFR-3)*

## Open questions

Answered by the owner on 2026-12-07; the answers are kept as the record of each decision.

- **Q1** — Registering an email that already has an account answers `409`, which tells the visitor that the email is registered. Login does not reveal it. Without email verification (out of scope), registration cannot hide it without confusing real users. *Resolved: accepted as a documented trade-off.*
- **Q2** — Does registering log the user in, or must they log in afterwards? *Resolved: registering logs the user in (ACCT-AC-01).*
- **Q3** — Password rules: 12 to 128 characters, no composition rules; length protects more than forced character classes. *Resolved: as written.*
- **Q4** — Session expiry without requests, and an absolute limit. *Resolved: 1 hour without requests; no absolute limit.*
- **Q5** — Brute-force protection, such as throttling or a temporary lockout after failed logins. *Resolved: out of scope for the MVP, which runs locally; a known risk that must be addressed before any public deployment.*
- **Q6** — This spec depends on RULE-14 and NFR-06 of the product spec, which is still `draft`. *Resolved: the owner approved RULE-14 and NFR-06 together with this spec.*
- **Q7** — Conflict with spec 001: FOUND-AC-05 says that an unknown path under `/api` returns `404`. With an API that is secure by default (FR-7), an anonymous client gets `401` for every path outside the public list, known or unknown, so it cannot find out which endpoints exist. *Resolved: anonymous clients get `401` for unknown paths, and authenticated clients still get `404` Problem Details. FOUND-AC-05 is amended to "Given an authenticated client, ..." in this feature, together with its tests; the traceability gate keeps enforcing it.*

- **Q8** — The owner asked for the password to be stored encrypted. It is stored as a one-way hash (NFR-1), which is stronger: whoever has the key can reverse encryption and recover every password, but nobody can reverse a hash, and login only needs to compare. *Resolved: keep the one-way hash (Argon2id); the password is never stored encrypted.*
- **Q9** — Email encryption keys, and what encryption at rest protects. The keys come from the environment: `make up` generates local keys on its first run, outside git, and a real deployment would take them from a secret manager. Losing the keys makes the stored emails unreadable; locally, `make reset` starts over. Encryption at rest protects a copied database, backup or volume. It does not protect against a compromised running application, which needs the keys to work. *Resolved: accepted as described.*

## Changelog

| Date | Change |
|---|---|
| 2026-12-07 | Draft |
| 2026-12-07 | Owner answers to Q1–Q6: session expiry 1 hour; RULE-14 and NFR-06 approved. Q7 added: conflict with FOUND-AC-05, found while reviewing the impact on spec 001. |
| 2026-12-07 | Q7 resolved as proposed. Approved by the owner. |
| 2026-12-07 | The owner added two rules: email encrypted at rest (NFR-2, ACCT-AC-15) and protection against SQL injection (NFR-3, ACCT-AC-16). ACCT-AC-04 now covers the whole database. Back to draft for Q8 and Q9. |
| 2026-12-07 | Q8 and Q9 resolved as proposed. Approved by the owner. |
