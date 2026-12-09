[English](#english) | [한국어](#korean)

<a id="english"></a>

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

_Diagram: TODO_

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

---

<a id="korean"></a>

# Oneday-server

Oneday의 백엔드 REST API 서버입니다. 프로젝트 소개는 [Oneday-client](https://github.com/yechan0616/Oneday-client)에 있습니다.

## 기술 스택

| 분류 | 스택 |
| --- | --- |
| 언어 | Kotlin 2.3, Java 25 |
| 프레임워크 | Spring Boot 4.1, Spring Security, Spring Data JPA, springdoc-openapi |
| 데이터베이스 | PostgreSQL 18, Flyway, JdbcTemplate(집계 쿼리) |
| 인프라·배포 | Docker Compose(로컬 PostgreSQL), GitHub Actions(`./gradlew check`). 운영 배포는 하지 않음 |
| 기타 | Sign in with Apple(`spring-security-oauth2-jose`), JUnit 5, Testcontainers, ArchUnit, ktlint(Spotless) |

## 아키텍처

_다이어그램: TODO_

iOS 앱이 Apple로 로그인해 받은 identity token을 서버에 보내면, 서버가 Apple 공개키로 검증하고 불투명 세션 토큰을 발급합니다. 이후 요청은 이 토큰을 Bearer로 보내고, 도메인별 패키지에서 `controller → service → repository / entity` 순서로 처리됩니다. 도메인 사이에는 service·DTO로만 접근하며, 이 의존 규칙은 ArchUnit 테스트로 지킵니다.

## 기술적 특징

- **Apple identity token 검증** — 서명(JWKS, 모르는 `kid`면 다시 받음), `iss`, `aud`, 만료, `nonce`를 확인합니다. Apple 호출은 DB 트랜잭션 밖에서 하고, 테스트는 로컬 RSA 키와 가짜 JWKS로 돌립니다.
- **해시로 저장하는 세션** — 토큰은 SHA-256 해시로만 저장하고, 30일 미사용 또는 180일 경과 시 만료됩니다.
- **인덱스를 타는 기간 조회** — "오늘", "이번 달"을 Asia/Seoul 기준 범위로 만들어 `Instant`로 바꿔 넣기 때문에 `(user_id, occurred_at)` 인덱스를 씁니다. 날짜·월 경계는 `Clock`을 움직여 테스트합니다.
- **멱등한 쓰기** — `Idempotency-Key`를 요청 해시와 함께 저장해, 같은 내용이면 처음 결과(200)를, 다른 내용이면 422를 줍니다. 구독 결제는 `insert ... on conflict do nothing`이라 보충 작업을 몇 번 돌려도 결과가 같습니다.
- **Problem Details 오류 응답** — 모든 오류는 RFC 9457 Problem Details와 고정된 `code`로 응답하고, 다른 사용자의 데이터는 404로 처리합니다.

## API 개요

모든 엔드포인트는 `/api/v1` 아래에 있으며, 로그인을 빼면 세션 토큰이 필요합니다.

| 메서드 | 엔드포인트 | 설명 |
| --- | --- | --- |
| POST | `/auth/apple` | Apple 로그인, 세션 토큰 발급 |
| GET | `/home` | 오늘 지출, 이번 달 합계와 예산 |
| GET · POST | `/transactions` | 거래 목록(필터, 페이지) / 거래 추가 |
| GET · POST | `/categories` | 카테고리 목록 / 추가 |
| GET · POST | `/subscriptions` | 구독 목록 / 추가 |
| POST · DELETE | `/subscription-payments/{id}/pay` | 결제 완료 / 취소 |
| GET · PUT | `/budgets/{month}` | 월 예산 조회 / 설정 |
| GET | `/stats/months/{month}`, `/stats/years/{year}` | 월·연 통계 |

전체 명세는 서버 실행 중 `/swagger-ui/index.html`에서 볼 수 있습니다.

## 프로젝트 구조

```
src/main/kotlin/app/yechan/oneday
├── domain/
│   ├── auth          Apple 로그인, 세션
│   ├── user          내 정보, 탈퇴
│   ├── category
│   ├── transaction   거래, 멱등 키
│   ├── subscription  구독, 결제 일정·보충
│   ├── budget        월 예산, 추천
│   ├── stats
│   └── home
└── global/           보안, 예외 처리, 시간, 공통 엔티티
src/main/resources/db/migration   Flyway 마이그레이션
deploy/                           로컬 Docker Compose
```
