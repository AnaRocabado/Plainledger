# 001 — Tasks

Plan: [plan.md](plan.md)

Each task is one commit. Tick a task only when its checks are green.

- [x] **T1** — Scaffold the backend: Spring Boot app, static analysis, test infrastructure (`@Verifies`, traceability listener), architecture rules with fixtures
  - Covers: FOUND-AC-03, FOUND-AC-04
  - Done when: `./mvnw verify` passes; ArchitectureTest proves each rule catches its fixture violation
- [x] **T2** — Add the API conventions: Problem Details and the decimal JSON module
  - Covers: FOUND-AC-05, FOUND-AC-06, FOUND-AC-07
  - Done when: web-layer and unit tests pass
- [x] **T3** — Add the health integration test (Testcontainers) and Actuator configuration
  - Covers: FOUND-AC-02
  - Done when: `HealthIT` passes where Docker is available (CI)
- [x] **T4** — Scaffold the frontend: Vite React TS, Vitest, oxlint, Prettier, app shell
  - Covers: FOUND-AC-08
  - Done when: `npm run check` passes
- [x] **T5** — Add the traceability check with self-tests
  - Covers: FOUND-AC-09
  - Done when: `node --test tools/traceability` passes; `make traceability` prints the matrix
- [x] **T6** — Add the container setup: Dockerfiles, Nginx, Compose, Makefile, smoke tests
  - Covers: FOUND-AC-01, FOUND-AC-02
  - Done when: `make up` then `make smoke` pass (CI stack job until Docker is installed locally)
- [x] **T7** — Add the CI workflows: build/test jobs, stack smoke, traceability gate, image builds, CodeQL, Dependabot
  - Covers: FR-8, FR-9 (no AC)
  - Done when: workflows pass on GitHub
- [ ] **T8** — Verify the feature against its ACs and write `verification.md`
  - Done when: all FOUND ACs show passing tests in the CI traceability report

Added after the independent review (2026-12-07):

- [x] **T9** — Return Problem Details for unexpected errors
  - Covers: FOUND-AC-10
  - Done when: an integration test through a real HTTP port fails before the fix and passes after
- [x] **T10** — Close the architecture rule gaps: feature membership by base package, controller/repository placement, method references, floating point in type arguments and calls, one fixture per rule, fixtures outside the component-scan root
  - Covers: FOUND-AC-03, FOUND-AC-04
  - Done when: every rule (and every banned type) has a fixture that fails without it
- [x] **T11** — Harden the decimal JSON contract and its tests: 100-character limit before parsing, exact AC tags, stronger 400 assertions
  - Covers: FOUND-AC-05, FOUND-AC-06, FOUND-AC-07
  - Done when: unit and web tests pass; a 1,000,000-digit string is rejected in milliseconds
- [x] **T12** — Close the traceability gaps: class-level failures as evidence, malformed AC definitions, one evidence file per Surefire fork
  - Covers: FOUND-AC-09
  - Done when: tool and listener tests cover each new failure condition
- [x] **T13** — Strengthen the stack checks: built bundle and identical deep links, nested deep link, hidden actuator endpoints, non-root `db` container
  - Covers: FOUND-AC-01, FOUND-AC-08; NFR-1
  - Done when: `make up` + `make smoke` pass, and every service runs with a non-zero UID

Added after the second independent review (2026-12-07):

- [x] **T14** — Architecture rules: only services and repositories use repositories; shared code is checked like a feature; no placement exception for shared (error handling moves to `shared.controller`); a fixture for every rule part; method references and `java.*` double types in the domain
  - Covers: FOUND-AC-03, FOUND-AC-04
  - Done when: every rule part and bypass has a fixture, proven by mutation
- [x] **T15** — Error page keeps the original status and path; regression tests that 405 and 415 are not swallowed by the catch-all
  - Covers: FOUND-AC-05, FOUND-AC-10
  - Done when: web and integration tests pass
- [x] **T16** — Traceability: failed parameterized tests and test sources, failed tests without an AC, sub-sections and heading variants, `done` specs without ACs, single-digit IDs, no false errors for continuation lines
  - Covers: FOUND-AC-09
  - Done when: each case has a test in the listener or tool suite
- [x] **T17** — Run the real frontend entry point in a test; relative redirects and no version in Nginx responses
  - Covers: FOUND-AC-08, FOUND-AC-01
  - Done when: `npm run check`, `make up` and `make smoke` pass
