# Oneday-server

Backend REST API server for Oneday. For the project overview, see [Oneday-client](https://github.com/yechan0616/Oneday-client).

## Tech Stack

| Category | Stack |
| --- | --- |
| Language | Kotlin 2.3, Java 25 |
| Framework | Spring Boot 4.1, Spring Security, Spring Data JPA, springdoc-openapi |
| Database | PostgreSQL 18, Flyway, JdbcTemplate (aggregation queries) |
| Infra & Deployment | Docker Compose (local PostgreSQL), GitHub Actions (`./gradlew check`). No production deployment |
| Etc. | Sign in with Apple (`spring-security-oauth2-jose`), JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless) |

## Architecture

The iOS app signs in with Apple and sends the identity token to the server, which verifies it against Apple's public keys and issues an opaque session token. Every other request uses that token as a Bearer token and is handled in a layered domain package: `controller → service → repository / entity`. Domains talk to each other only through services and DTOs, and ArchUnit tests enforce these dependency rules.

## Technical Highlights

- **Apple identity token verification** — Checks signature (JWKS, refetched on unknown `kid`), `iss`, `aud`, expiry, and `nonce`. Apple is called outside DB transactions; tests use a local RSA key and a fake JWKS.
- **Hashed opaque sessions** — Tokens are stored only as SHA-256 hashes, with idle (30 days) and absolute (180 days) expiry.
- **Index-friendly time ranges** — "Today" and "this month" are Asia/Seoul ranges converted to `Instant`, so queries hit the `(user_id, occurred_at)` index. Tests move a `Clock` across day and month boundaries.
- **Idempotent writes** — `Idempotency-Key` is stored with a request hash: same content returns the original (200), different content returns 422. Subscription payments use `insert ... on conflict do nothing`, so backfill can run any number of times.
- **Problem Details errors** — Every error is RFC 9457 Problem Details with a fixed `code`, and access to another user's data returns 404.

## API Overview

All endpoints are under `/api/v1` and require a session token except sign-in.

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | `/auth/apple` | Sign in with Apple, issue a session token |
| GET | `/home` | Today's spending, this month's totals and budget |
| GET · POST | `/transactions` | List (filters, paging) / create a transaction |
| GET · POST | `/categories` | List / create categories |
| GET · POST | `/subscriptions` | List / create subscriptions |
| POST · DELETE | `/subscription-payments/{id}/pay` | Mark a payment paid / undo |
| GET · PUT | `/budgets/{month}` | Get / set a monthly budget |
| GET | `/stats/months/{month}`, `/stats/years/{year}` | Monthly / yearly stats |

The full spec is at `/swagger-ui/index.html` while the server is running.

## Project Structure

```
src/main/kotlin/app/yechan/oneday
├── domain/
│   ├── auth          Apple sign-in, sessions
│   ├── user          Profile, account deletion
│   ├── category
│   ├── transaction   Transactions, idempotency keys
│   ├── subscription  Subscriptions, payment schedule and backfill
│   ├── budget        Monthly budgets, suggestions
│   ├── stats
│   └── home
└── global/           Security, error handling, time, shared entities
src/main/resources/db/migration   Flyway migrations
deploy/                           Local Docker Compose
```

## License

[MIT](LICENSE)
