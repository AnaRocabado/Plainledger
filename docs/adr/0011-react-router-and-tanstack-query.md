# ADR-0011: React Router and TanStack Query in the frontend

- **Status:** Accepted (2026-12-08, with the plan of spec 002)
- **Date:** 2026-12-08

## Context

Spec 002 brings the first real screens: register, login, and a shell that only logged-in users may see. That needs routes with a guard that sends anonymous visitors to the login page. It also needs server state, such as the current account, that is fetched, cached and refreshed after login and logout. Every later feature (ledger, purchases, prices, timeline) adds screens of the same kind: lists and forms over the API.

The frontend has no state that lives only in the browser worth a global store: what matters is server data.

## Decision

- **React Router** (version 8) handles routing: one route per screen, and a guard component for routes that need an account.
- **TanStack Query** (version 5) handles server state: queries such as `useCurrentAccount()`, with caching, loading and error states, and invalidation after mutations (login, logout, recording a transaction).
- No global client-state library. Components keep local UI state with React itself.
- The API client stays a thin wrapper over `fetch`: it adds the CSRF header and turns Problem Details into a typed error. TanStack Query calls it; components never call `fetch` directly.

## Consequences

- ✅ Standard, widely known libraries: no hand-written caching or routing to maintain or explain.
- ✅ Server state and UI state stay separate; after a mutation, invalidating a query refreshes every screen that uses it.
- ✅ Components are easy to test: the API client module is mocked, and the libraries run for real.
- ⚠️ Two more dependencies to keep up to date (Dependabot groups their minor updates).
- ⚠️ React Router 8 is a new major version. Its API is confirmed in the first frontend task before the pages are built.

## Alternatives considered

- **Hand-written routing and `useEffect` data fetching** — fewer dependencies, but it means reimplementing caching, deduplication, loading and error states, and invalidation, which is where bugs hide.
- **Redux Toolkit with RTK Query** — capable, but more setup and concepts than an app whose state is almost entirely server data.
- **TanStack Router** — type-safe routes, but less familiar to most reviewers, and React Router covers what the app needs.
- **React context alone** — fine for a value or two, but it has no caching or invalidation.
