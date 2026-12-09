---
id: "001"
title: Foundations
prefix: FOUND
status: done
---

# 001 — Foundations

## Context

Before any feature, the project needs a working base: one command to run the whole system, guardrails that keep AI-generated code within the architecture and the decimal policy, a consistent API error and number format, and a CI pipeline that proves every acceptance criterion with a passing test.

Builds on: NFR-01 (one command), NFR-03 (hermetic tests), NFR-04 (traceable quality), RULE-13 (decimal policy), ADR-0003, ADR-0006, ADR-0009.

## Scope

**In scope**
- Backend and frontend skeletons with no business features.
- Docker Compose environment started by `make up`.
- API conventions shared by all features: Problem Details errors, decimals as JSON strings.
- Architecture and arithmetic guardrails as tests.
- The traceability check and the CI pipeline.

**Out of scope**
- Authentication (spec 002); any database table other than Flyway's own.
- Image publishing to any registry other than GitHub Container Registry; deployment to a cloud.
- Problem Details for errors that Nginx or Tomcat produce before a request reaches the application (malformed URLs, oversized headers or bodies, backend unavailable). Follow-up after the MVP features.

## Requirements

- **FR-1** — `make up` builds and starts the database, backend and web app; `make down` stops them; `make reset` also deletes the data.
- **FR-2** — The system exposes a health endpoint, reachable through the web app's origin, that includes the database's status.
- **FR-3** — API errors produced by the application (Spring MVC, servlet filters, the container's error page) use RFC 9457 Problem Details (`application/problem+json`) and never include stack traces or internal details.
- **FR-4** — The package rules of ADR-0003 and the arithmetic rules of ADR-0006 are automated tests that fail the build on violation.
- **FR-5** — Decimal values cross the API as JSON strings in plain notation, in both directions (ADR-0006).
- **FR-6** — The web app shows an application shell with the product name and its guiding principle.
- **FR-7** — A traceability check maps every AC to the tests that verify it, from test results, and fails as described in ADR-0009.
- **FR-8** — CI runs on every pull request and on every push to `main`: backend build and tests, frontend checks and tests, tool tests, a smoke test of the composed system, the traceability gate, and CodeQL. Images are pushed to GHCR from `main` only.
- **FR-9** — Static analysis fails the build: Spotless and Error Prone (backend); oxlint, Prettier and the TypeScript compiler (frontend).
- **NFR-1** — Containers run as non-root users. Base images exist for `amd64` and `arm64`.
- **NFR-2** — No secrets in the repository. Local default credentials are documented as local-only and overridable by environment variables.

FR-8 and FR-9 are verified by the CI pipeline itself (a red pipeline is the evidence), not by an AC.

## Acceptance criteria

- **FOUND-AC-01** — Given a machine with Docker, when `make up` completes, then `http://localhost:3000/` returns `200` with the web app's HTML, and a deep link such as `/portfolio` returns the same app (client-side routing). *(FR-1, FR-6)*
- **FOUND-AC-02** — Given the system is up, when a client requests `/actuator/health` on the web app's origin, then it receives `200` with `"status": "UP"` and a `db` component that is `UP`. *(FR-2)*
- **FOUND-AC-03** — Given the architecture test suite, when it inspects code where a repository is used by a class outside a service or repository package, a service uses a controller, a repository uses a service or controller, any class (shared code included) uses another feature's repository or controller, or a Spring MVC controller or Spring Data repository lives outside a controller or repository package, then it reports a violation; code that follows the rules passes. *(FR-4)*
- **FOUND-AC-04** — Given the architecture test suite, when it inspects a `domain` class that depends on Spring, Jakarta or another layer; a `domain` class that uses `double`, `float` or a `java.*` type built on them (`Double`, `Float`, `OptionalDouble`, `DoubleStream`, …) in a field, parameter or return type (also as a type argument such as `List<Double>`), or calls or references a method that takes or returns one; or any production or test code that calls or references `BigDecimal`'s `double` constructors or `valueOf(double)`, then it reports a violation. *(FR-4)*
- **FOUND-AC-05** — Given the API, when an authenticated client requests an unknown path under `/api`, then it receives `404` with content type `application/problem+json`, a `status` of `404`, and no stack trace. *(FR-3)*
- **FOUND-AC-06** — Given an API response containing decimals, when it is serialized, then each decimal is a JSON string in plain notation without trailing zeros: `1E-8` → `"0.00000001"`, `40000.000` → `"40000"`, `0` → `"0"`, `-12.50` → `"-12.5"`. *(FR-5)*
- **FOUND-AC-07** — Given an API request with a decimal field, when the field is a JSON string in plain notation (`"0.1"`), then it is accepted exactly; when it is a JSON number (`0.1`), uses exponent notation (`"1e-8"`), or is longer than 100 characters, then the request is rejected with `400` Problem Details, before the value is parsed. *(FR-5, FR-3)*
- **FOUND-AC-08** — Given the web app, when it loads, then it shows the product name "Plainledger" and the guiding principle "Show the real numbers, not the flattering ones." *(FR-6)*
- **FOUND-AC-09** — Given specs and test results, when the traceability check runs, then it fails if an AC of a `done` spec has no passing test, if a `done` spec has no ACs, if a test references an unknown AC, if an AC ID is duplicated or does not match its spec's prefix, if a list item or table row in a spec's "Acceptance criteria" section (sub-sections included) mentions an AC ID without being an AC definition, or if any test in the results failed (including a test class or a parameterized test that fails before its tests run). It succeeds and prints the AC → tests matrix otherwise, and reports ACs of specs that are not `done` without failing. *(FR-7)*
- **FOUND-AC-10** — Given the API, when handling a request fails with an unexpected error, then the client receives `500` with content type `application/problem+json`, a `status` of `500`, and a generic detail that reveals neither the exception's message nor a stack trace. *(FR-3)*

## Open questions

None.

## Changelog

| Date | Change |
|---|---|
| 2026-11-04 | Draft |
| 2026-11-04 | In progress: implemented under the owner's Phase 1 go-ahead; owner review of the spec pending |
| 2026-11-04 | FR-9: oxlint instead of ESLint, following the current official Vite template |
| 2026-12-07 | After the independent review (`spec-verifier`): FR-8 states the real triggers (pull requests and pushes to `main`); AC-03 and AC-04 close the bypasses the review found; AC-07 adds a 100-character limit (parsing a 1,000,000-digit decimal takes 17 s of CPU); AC-09 adds malformed AC definitions and class-level test failures; new AC-10 covers unexpected errors, which FR-3 required but no AC tested. Pending owner review. |
| 2026-12-07 | After the second independent review: AC-03 states the repository rule that closes the helper-class and shared-code bypasses; AC-04 covers method references and `java.*` double types; AC-09 covers sub-sections, `done` specs without ACs and any failed test; FR-3 is limited to errors the application produces, and errors produced by Nginx or Tomcat before the application are listed as out of scope. Pending owner review. |
| 2026-12-07 | Done: traceability gate 10 / 10 in CI on PR #14 and on `main`. Spec and its amendments accepted by the owner. |
| 2026-12-09 | FOUND-AC-05 now applies to authenticated clients: with the secure-by-default API of spec 002, anonymous clients get `401` for any path outside the public list, so the API does not reveal which paths exist (spec 002, Q7). Its test uses an authenticated client. |
