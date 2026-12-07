# 001 — Verification

Spec: [spec.md](spec.md) · Verified on: 2026-12-07 · Merged to `main` in PR #14 (`727bd36`), follow-up fix in PR #20 (`ef90fa8`)

**Result: all 10 ACs verified, locally (from a clean build and a fresh database volume) and in CI (traceability gate 10 / 10).** The owner accepted the spec, which was amended twice after independent review. Status: `done`. From now on, CI fails if any FOUND AC loses its passing test.

Environment: macOS on Apple Silicon (arm64), Docker Desktop 29.9.2 (Compose v5.6.1), Java 21.0.9, Node 24.15.

## Automated checks (from zero: `make clean`, `make verify`, `make reset`, `make up`, `make smoke`)

| Check | Result |
|---|---|
| Backend `./mvnw verify`: Spotless, Error Prone, unit + architecture + web tests | ✅ 77 tests |
| Backend integration tests (Testcontainers, PostgreSQL 18) | ✅ 3 tests: `HealthIT`, `UnexpectedErrorIT` ×2 |
| Frontend `npm run check`: oxlint, `tsc -b`, Prettier, Vitest | ✅ 2 tests |
| Traceability tool self-tests | ✅ 21 tests |
| `make up` on a fresh volume | ✅ db, backend and web healthy; every service runs as a non-root user (uids 70, 100, 101) |
| `make smoke` through `http://localhost:3000` | ✅ 8 tests |
| `make traceability` | ✅ **10 / 10** ACs covered by passing tests, no errors |
| CI on GitHub (PR #14 and the merge to `main`) | ✅ All jobs green; traceability gate **10 / 10** from 20 result files ([run 47940761081](https://github.com/AnaRocabado/Plainledger/actions/runs/47940761081)); backend and web images published to GHCR |

## Acceptance criteria

| AC | Evidence (tests) | Verdict |
|---|---|---|
| FOUND-AC-01 | smoke: built app at `/` (hashed bundle, no `/src/main.tsx`); `/portfolio` and `/portfolio/BTC` byte-identical to `/` | ✅ Fails against a Vite dev server, which passed the first version of the test |
| FOUND-AC-02 | `HealthIT` (real PostgreSQL); smoke: health through Nginx, `db` `UP` | ✅ |
| FOUND-AC-03 | `ArchitectureTest`: LayerDirection ×5, FeatureIsolation ×5, Placement ×3, compliant fixture | ✅ One fixture per rule part and per known bypass, each proven by mutation |
| FOUND-AC-04 | `ArchitectureTest`: DomainPurity ×5, FloatingPointInTheDomain ×9, BigDecimalFromDouble ×3 | ✅ Same, within the limits listed below |
| FOUND-AC-05 | `ProblemDetailsTest` (MockMvc); smoke through Nginx | ✅ |
| FOUND-AC-06 | `DecimalJsonModuleTest` (7 values, the 4 from the AC included); `DecimalJsonWebTest` | ✅ |
| FOUND-AC-07 | `DecimalJsonModuleTest` (accepted, rejected, 100/101-character boundary, 1,000,000 digits within 2 s); `DecimalJsonWebTest` ×4 | ✅ |
| FOUND-AC-08 | `App.test.tsx`; `main.test.tsx` runs the real entry point; smoke checks the served bundle | ✅ Fails if `main.tsx` mounts anything other than the app |
| FOUND-AC-09 | `check.test.mjs` ×21; `TraceabilityListenerTest` ×7 | ✅ Every failure condition in the AC has its own test |
| FOUND-AC-10 | `UnexpectedErrorIT`: controller and filter exceptions through a real HTTP port | ✅ Both returned `application/json` before the fix |

## Independent review

The read-only `spec-verifier` agent reviewed the spec twice. The first review found 4 of 9 ACs weakly tested and a defect against FR-3. The second review checked the fixes and found further bypasses. Each finding was handled in one of three ways:

- fixed, with a test that failed first,
- fixed by narrowing a claim in the spec, explicitly and with a changelog entry,
- or deferred to the spec where it belongs.

| Finding | Resolution |
|---|---|
| An unexpected error returned Boot's default JSON, not Problem Details (FR-3) | Fixed: `ApiExceptionHandler` and `ProblemDetailsErrorController`; new AC-10 (`2d56621`). Error page keeps the original status and path (`d7e21ac`). |
| A 1,000,000-digit decimal string took 17 s of CPU to parse | Fixed: 100-character limit, checked before parsing (`175a062`) |
| Architecture rules bypassable: classes outside layer packages, misplaced controllers, a helper class between controller and repository, shared code, method references, `List<Double>`, JDK double types, calls taking a double | Fixed: features are found by package, only services and repositories use repositories, shared code is checked, placement rules apply everywhere (`399bcbd`, `b266dc5`) |
| Rule parts without fixtures; `archunit.properties` promised to catch typos but could not | Fixed: one fixture per rule part, properties file removed |
| Fixtures were loaded as Spring beans in every `@SpringBootTest` | Fixed: fixtures moved out of `com.plainledger` |
| Gate blind spots: class-level failures, parameterized tests that never ran, malformed AC definitions, sub-headings, single-digit IDs, `done` specs without ACs, failed tests without an AC | Fixed (`2e064e0`, `dde08d3`) |
| Smoke tests did not prove the built app, identical deep links, or the bundle; the entry point never ran under test | Fixed (`a999583`, `653a9e2`) |
| `db` container started as root (NFR-1) | Fixed: `user: postgres`, verified on a fresh volume |
| Other Actuator paths served the SPA; redirects pointed to the container's internal port; Nginx revealed its version | Fixed (`a999583`, `653a9e2`) |
| FR-8 said "every push", the workflows run on pull requests and pushes to `main` | Spec corrected to describe the real, intended triggers |
| Small issues: wrong AC tag, a test of Jackson's own null handling, 400 responses without body checks | Fixed (`175a062`) |

## Guardrails proven to fail

A guardrail that never fails proves nothing. Each one below was broken on purpose and the expected test failed:

| Guardrail | How it was broken | Result |
|---|---|---|
| Error Prone `BigDecimalEquals`, `BigDecimalLiteralDouble` | Temporary class with `a.equals(b)` and `new BigDecimal(0.1)` | Build failed with both errors |
| ArchUnit rules | 14 mutations, one per rule part or bypass. Examples: a package-pattern typo, ignoring method references, ignoring type arguments, exempting shared code, reverting to "controllers do not use repositories" | Each killed by its specific test |
| Decimal JSON module | Module unregistered | All 4 web tests failed |
| Decimal length limit | Tests written before the limit | 101 characters returned 200; 1,000,000 digits timed out |
| Unexpected errors | Tests written before the fix; later the original-path line removed | `application/json` instead of Problem Details; `instance` was `"/error"` |
| Traceability listener | Tests written before each change | Class-level failures, failed parameterized tests and failures without an AC were not recorded |
| Traceability gate | Ran on results from a deliberately broken build | Exit 1, naming the failed test |
| AC-01/AC-08 smoke tests | Ran against a Vite dev server | All 3 failed |
| Entry point test | `main.tsx` mounting `<div />` instead of the app | Failed |
| Non-root, Actuator, redirect smoke tests | Ran against the stack before the fixes | Failed until the images were rebuilt with the fixes |
| TypeScript strict mode | `const x: number = "a"` | `tsc -b` failed |

## Known limitations and follow-ups

| Limitation | Where it goes |
|---|---|
| Errors that Nginx or Tomcat produce before a request reaches the application (malformed URL, oversized headers or body, backend down) are not Problem Details | Out of scope for this spec (see Scope). Follow-up after the MVP features. |
| The catch-all error handler would turn Spring Security's `AccessDeniedException`/`AuthenticationException` into 500s | Spec 002, which adds Spring Security. Documented in `ApiExceptionHandler`. |
| Decimals in query, path or form parameters bypass the JSON rules (Spring's conversion accepts `1e-8`) | Spec 003, when the first endpoint with decimal parameters exists |
| `make down` keeps data / `make reset` deletes it: untested, there is no data yet | Spec 002, which creates the first table with data |
| No secret scanning in CI (NFR-2) | Owner: enable GitHub secret scanning and push protection (free for public repositories) |
| The rules read bytecode, not data flow. Arithmetic on local `double` variables that never touches a signature or a call is invisible, and `new BigDecimal(Double.toString(d))` is only prevented inside the domain | Accepted; documented in `ArchitectureRules`. Property tests on the calculations (spec 004) are the second line of defense. |
| `BigDecimal.equals` is enforced only by Error Prone; records and `Objects.equals` call it without Error Prone noticing | Accepted; `CLAUDE.md` tells agents not to rely on record equality for values holding `BigDecimal` |
| `make traceability` reads whatever result files exist locally, so old files can report stale results | Accepted: `make clean` resets them; CI always starts clean and is authoritative |
| CI publishes amd64 images only | arm64 verified by this run (Apple Silicon). Multi-arch publishing when someone needs the images. |
| "A machine with only Docker" (NFR-01) cannot be proven by a test; the CI runner has more tools | Accepted |

## After the merge

Dependabot PR #15 (Spring Boot 4.2, Error Prone 2.53, Spotless 3.12, Maven 3.10.2) failed `UnexpectedErrorIT`. With Spring Boot 4.2, the framework no longer fills in `instance` for a `ProblemDetail` returned by an `@ExceptionHandler`. The response was still a generic 500 in Problem Details format, but without the requested path.

PR #20 sets `instance` explicitly instead of relying on the framework's default. It was verified with Spring Boot 4.1.2 and 4.2 (77 unit and 3 integration tests on each), and CI on `main` is green.

## Closing

- CI on GitHub: traceability gate 10 / 10 on PR #14 and on `main` (task T8).
- The owner accepted the spec after its two amendment rounds, and ADR-0006, ADR-0008 and ADR-0009.
- Status set to `done`: the traceability gate now enforces every FOUND AC.
