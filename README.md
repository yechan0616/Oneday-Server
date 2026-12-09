[English](#english) | [한국어](#korean)

<a id="english"></a>

# Oneday-server

The API server for Oneday, a personal budgeting app for iOS.

## About

Oneday shows what you spent today, records transactions, manages recurring subscriptions and monthly budgets, and shows monthly and yearly stats. This server handles sign-in, data, and every calculation the app displays. It is a redesigned rebuild of the server from an earlier team project, which had no app. The client (Expo app) is [Oneday-client](https://github.com/yechan0616/Oneday-client).

## Tech Stack

| | |
| --- | --- |
| Language · Framework | Kotlin 2.3, Spring Boot 4.1, Java 25 |
| Data | PostgreSQL 18, Spring Data JPA, JdbcTemplate (aggregation), Flyway |
| Sign in | Sign in with Apple (identity token verified with Apple's public keys), server session tokens |
| Security | Spring Security (Bearer tokens), `spring-security-oauth2-jose` |
| Docs | springdoc-openapi |
| Quality | JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), MockRestServiceServer |

## Structure

```
app.yechan.oneday
├── domain/
│   ├── auth          Sign in with Apple, dev sign-in (local), sessions, sign-out
│   ├── user          Profile, name, account deletion
│   ├── category      Categories, default categories on first sign-in
│   ├── transaction   Transactions, idempotency keys, period aggregation
│   ├── subscription  Subscriptions, payment dates, payment backfill, mark paid / undo
│   ├── budget        Monthly budgets, budget suggestions
│   ├── stats         Monthly and yearly stats
│   └── home          Today screen
└── global/           Security, error handling (Problem Details), time (Asia/Seoul), shared entities and page responses
```

Each domain depends in one direction only: `controller → service → repository / entity`. ArchUnit tests enforce these rules: `global` doesn't know about `domain`, controllers don't touch repositories or entities directly, other domains are accessed only through services and DTOs, and there are no cycles between domains.
Checks that would create a cycle, such as "is this category used by a transaction or subscription?" when deleting a category, are left to foreign keys (`on delete restrict`) instead of code.

All APIs live under `/api/v1` and require a session token except sign-in (`POST /auth/apple`). All budgeting data is personal, so there are no public APIs.

| API | Purpose |
| --- | --- |
| `/auth/apple`, `/auth/sign-out`, `/me` | Sign in, sign out, profile, name, account deletion |
| `/home` | Today's spending and transactions, this month's totals, budget, suggestion |
| `/categories` | Categories |
| `/transactions` | Transactions (filter by period, category, type; paging; `Idempotency-Key`) |
| `/subscriptions`, `/subscription-payments` | Subscriptions, that month's payments with mark paid / undo, summary |
| `/budgets/{month}` | Monthly budget and progress, budget suggestion / accept / dismiss |
| `/stats/months/{month}`, `/stats/years/{year}` | Monthly and yearly stats |

## Changes from the Original

| Original | Rebuild |
| --- | --- |
| Email/password + JWT (access, refresh), with a default `JWT_SECRET` in the config file | Sign in with Apple only, server session tokens (only hashes in the DB), no default secrets |
| Amounts as `decimal(19,2)` (`12000.00`) | Integer won as `bigint` |
| Stores a time zone per user but queries are fixed to Seoul; `to_char(occurred_at ...) = :yearMonth` can't use an index | One time zone (Asia/Seoul); periods queried as `[start, end)` ranges |
| Soft delete on every table | Real deletes; account deletion cascades to everything |
| `GET /categories` creates default categories; `GET /home` and suggestion reads save state | Reads only read; default categories are created once on first sign-in |
| Subscription payments ignore the start date, and payments for a day the server was down at 03:00 are never created | Calculated from the start date; missing payments are filled on startup, daily, and when a subscription is edited |
| Deleting a transaction created by a payment leaves the payment "paid" | Paid = has a linked transaction (`on delete set null`) |
| Reusing an idempotency key with different content returns the old transaction | A content hash is stored; different content returns 422 |
| A category with transactions can switch between expense and income | The type can't change; a transaction's type comes from its category |
| Home's "last 7 days" is the last 7 days of the month | A screen based on today |
| `{ success, data, error }` wrapper | DTOs returned as-is; failures use status codes + Problem Details |

## Implementation Notes

- **Sign in with Apple** — Checks the identity token's signature (Apple JWKS, refetched for an unknown `kid`), `iss`, `aud` (configured bundle IDs only), expiry, and `nonce` (SHA-256 of the raw value sent by the app). Apple is called outside the DB transaction, and the server returns 503 if it can't fetch the public keys. Tests verify the validator without the real Apple server, using tokens signed with a locally generated RSA key and a fake JWKS. If the same account signs in for the first time concurrently, the side that hits the unique constraint retries once.
- **Sessions** — Issues opaque tokens (`od_` prefix) and stores only their SHA-256 in the DB. They expire after 30 days unused or 180 days total, and the last-used time is updated at most once every 5 minutes.
- **Time** — Every "today" and "this month" is computed with `Clock` + Asia/Seoul. Conditions use the Seoul range converted to `Instant`, and conversion to a Seoul date happens only in select and group by, so the `(user_id, occurred_at)` index is used. Tests move the clock to check the 23:59/00:00 KST boundary, month boundaries, and session expiry.
- **Idempotency keys** — `Idempotency-Key` is stored per user along with the SHA-256 of the normalized request. The same key with the same content returns the original transaction with 200; different content returns 422. If the same key arrives concurrently, the side that hits the unique constraint looks it up again in a new transaction.
- **Subscription payment dates** — Monthly plans bill on the payment day each month (the last day if the month is shorter); yearly plans bill only in the start month; nothing before the start date counts. Payment rows use `insert ... on conflict do nothing`, so repeated runs give the same result, and each subscription gets its own transaction so one failure doesn't stop the rest. After a long downtime, at most the latest 24 payments per subscription are filled.
- **Payments and transactions** — Marking a payment paid creates and links a transaction; undoing deletes it. The payment row is locked, so a double tap still makes only one transaction. Deleting that transaction from the transaction screen unlinks it through the foreign key and the payment goes back to unpaid.
- **Budget suggestions** — If at least 2 of the last 3 months have spending, their average is rounded to the nearest ₩10,000 (same calculation as the original). Rounding to the won first would turn ₩14,999.5 into ₩20,000, so rounding happens only once. Suggestions are computed on read; only dismissals are saved.
- **Ownership** — Every read, update, and delete includes the signed-in user as a condition. Another user's transactions, categories, subscriptions, and payments are treated as nonexistent (404), and each domain tests this.
- **Error responses** — All errors are returned as RFC 9457 Problem Details with a fixed `code`, so the client picks its message by code.

## Getting Started

Requires Docker and JDK 25. There are no secrets (Apple verification uses public keys; the DB uses a local-only account).

```bash
./gradlew bootRun   # starts PostgreSQL from deploy/compose.local.yaml too (local profile)
./gradlew check     # formatting, compiler warnings, tests, architecture rules
```

- The local profile loads sample data: a dev sign-in user (`POST /api/v1/auth/dev {"key":"demo"}`), default categories, 3 months of transactions, and 3 subscriptions (Netflix, YouTube Premium, iCloud+ with automatic payment). Payments are filled when the server starts.
- Dev sign-in (`/auth/dev`) exists only in the local profile. Use it to check the app on a simulator without an Apple account.
- Sign in with Apple is configured to accept the Expo Go bundle ID (`host.exp.Exponent`). If you build with a different bundle ID, add it to `app.auth.apple.audiences`.
- After starting, the API spec is at http://localhost:8080/swagger-ui/index.html.

---

<a id="korean"></a>

# Oneday-server

iOS 개인 가계부 앱 Oneday(하루)의 API 서버입니다.

## 소개

Oneday는 오늘 쓴 돈을 보여 주고, 거래를 기록하고, 정기 구독과 월 예산을 관리하고, 월·연 통계를 보여 주는 앱입니다. 이 서버는 로그인과 데이터, 그리고 앱에 보이는 모든 계산을 맡습니다. 앱 없이 서버만 있던 이전 팀 프로젝트의 서버를 다시 설계해 만들었습니다. 클라이언트(Expo 앱)는 [Oneday-client](https://github.com/yechan0616/Oneday-client)에 있습니다.

## 기술 스택

| | |
| --- | --- |
| 언어·프레임워크 | Kotlin 2.3, Spring Boot 4.1, Java 25 |
| 데이터 | PostgreSQL 18, Spring Data JPA, JdbcTemplate(집계), Flyway |
| 로그인 | Sign in with Apple (identity token을 Apple 공개키로 검증), 서버 세션 토큰 |
| 보안 | Spring Security (Bearer 토큰), `spring-security-oauth2-jose` |
| 문서 | springdoc-openapi |
| 품질 | JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), MockRestServiceServer |

## 구조

```
app.yechan.oneday
├── domain/
│   ├── auth          Apple 로그인, 개발 로그인(local), 세션, 로그아웃
│   ├── user          내 정보, 이름, 탈퇴
│   ├── category      카테고리, 첫 로그인 때 기본 카테고리
│   ├── transaction   거래 내역, 멱등 키, 기간 집계
│   ├── subscription  정기 구독, 결제일 계산, 결제 보충, 결제 완료·취소
│   ├── budget        월 예산, 예산 추천
│   ├── stats         월·연 통계
│   └── home          오늘 화면
└── global/           보안, 예외 처리(Problem Details), 시간(Asia/Seoul), 공통 엔티티·페이지 응답
```

도메인마다 `controller → service → repository / entity` 한 방향으로만 의존합니다. `global`은 `domain`을 모르고, controller는 repository·엔티티를 직접 다루지 않으며, 다른 도메인에는 service·dto로만 접근하고, 도메인 사이에 순환이 없다는 규칙을 ArchUnit 테스트로 지킵니다.
카테고리를 지울 때 "거래·구독이 쓰는 중인가"처럼 순환이 생길 판단은 코드 대신 외래 키(`on delete restrict`)에 맡깁니다.

모든 API는 `/api/v1` 아래이고 로그인(`POST /auth/apple`) 말고는 세션 토큰이 필요합니다. 가계부는 전부 개인 데이터라 공개 API가 없습니다.

| API | 용도 |
| --- | --- |
| `/auth/apple`, `/auth/sign-out`, `/me` | 로그인, 로그아웃, 내 정보·이름·탈퇴 |
| `/home` | 오늘 지출·거래, 이번 달 합계, 예산, 추천 |
| `/categories` | 카테고리 |
| `/transactions` | 거래 내역 (기간·카테고리·종류 필터, 페이지, `Idempotency-Key`) |
| `/subscriptions`, `/subscription-payments` | 정기 구독, 그 달 결제와 완료·취소, 요약 |
| `/budgets/{month}` | 월 예산과 진행률, 예산 추천·수락·숨기기 |
| `/stats/months/{month}`, `/stats/years/{year}` | 월·연 통계 |

## 원본에서 바꾼 것

| 원본 | 다시 만들 때 |
| --- | --- |
| 이메일·비밀번호 + JWT(access·refresh), `JWT_SECRET` 기본값이 설정 파일에 있음 | Apple 로그인만, 서버 세션 토큰(DB에는 해시만), 비밀값 기본값 없음 |
| 금액 `decimal(19,2)` (`12000.00`) | 원 단위 정수 `bigint` |
| 사용자별 시간대를 저장하지만 쿼리는 서울 고정, `to_char(occurred_at ...) = :yearMonth` 조건이 인덱스를 못 탐 | 시간대는 Asia/Seoul 하나, 기간은 `[시작, 끝)` 범위로 조회 |
| 모든 테이블 soft delete | 실제 삭제, 탈퇴는 cascade로 전부 삭제 |
| `GET /categories`가 기본 카테고리를 만들고, `GET /home`·추천 조회가 상태를 저장 | 조회는 읽기만, 기본 카테고리는 첫 로그인 때 한 번 |
| 구독 결제 생성이 시작일을 보지 않고, 03:00에 서버가 꺼져 있던 날의 결제는 영영 안 생김 | 시작일부터 계산, 기동 시·매일·구독을 고칠 때 빠진 결제를 채움 |
| 결제로 만든 거래를 지워도 결제는 "완료" | 완료 여부 = 연결된 거래가 있는지 (`on delete set null`) |
| 같은 멱등 키에 다른 내용을 보내도 예전 거래를 돌려줌 | 내용 해시를 저장해 다르면 422 |
| 거래가 있는 카테고리도 지출 ↔ 수입을 바꿀 수 있음 | 종류는 바꿀 수 없음, 거래 종류는 카테고리가 정함 |
| 홈의 "최근 7일"이 그 달의 마지막 7일 | 오늘 기준 화면 |
| `{ success, data, error }` 래퍼 | DTO 그대로 응답, 실패는 상태 코드 + Problem Details |

## 구현하면서 신경 쓴 것

- **Apple 로그인** — identity token의 서명(Apple JWKS, 모르는 `kid`면 다시 받음), `iss`, `aud`(설정한 번들 ID만), 만료, `nonce`(앱이 보낸 원문의 SHA-256)를 모두 확인합니다. Apple 호출은 DB 트랜잭션 밖에서 하고, 공개키를 받지 못하면 503을 줍니다. 테스트는 직접 만든 RSA 키로 서명한 토큰과 가짜 JWKS로 실제 Apple 서버 없이 검증기를 확인합니다. 같은 계정으로 동시에 첫 로그인하면 unique 제약에 걸린 쪽이 한 번 다시 시도합니다.
- **세션** — 불투명 토큰(`od_` 접두사)을 발급하고 DB에는 SHA-256만 저장합니다. 30일 쓰지 않거나 180일이 지나면 만료되고, 마지막 사용 시각은 5분에 한 번만 갱신합니다.
- **시간** — 모든 "오늘", "이번 달"은 `Clock` + Asia/Seoul로 계산합니다. 조건에는 서울 기준 범위를 `Instant`로 바꿔 넣고, 서울 날짜로 묶는 변환은 select·group by에서만 해서 `(user_id, occurred_at)` 인덱스를 씁니다. 테스트는 시계를 움직여 23:59/00:00 KST 경계, 월 경계, 세션 만료를 확인합니다.
- **멱등 키** — `Idempotency-Key`를 사용자별로 저장하고, 정리한 요청 내용의 SHA-256을 같이 둡니다. 같은 키·같은 내용이면 처음 거래를 200으로, 다른 내용이면 422로 응답합니다. 동시에 같은 키로 오면 unique 제약에 걸린 쪽이 새 트랜잭션에서 다시 찾습니다.
- **구독 결제일** — 월간은 매달 결제일(그 날이 없는 달은 마지막 날), 연간은 시작 달에만, 시작일 이전은 결제일이 아닙니다. 결제 행은 `insert ... on conflict do nothing`이라 몇 번 돌아도 같고, 구독마다 트랜잭션을 나눠 하나가 실패해도 나머지는 진행합니다. 오래 꺼져 있었으면 구독당 최근 24건까지만 채웁니다.
- **결제와 거래** — 결제 완료는 거래를 만들어 연결하고, 취소는 그 거래를 지웁니다. 결제 행을 잠가 두 번 눌러도 거래는 하나입니다. 거래 화면에서 그 거래를 지우면 외래 키가 연결을 끊어 미완료로 돌아갑니다.
- **예산 추천** — 지난 3개월 중 지출이 있는 달이 2개 이상이면 그 평균을 1만 원 단위로 반올림합니다(원본과 같은 계산). 평균을 원 단위로 먼저 반올림하면 14,999.5원이 2만 원이 되므로 한 번만 반올림합니다. 추천은 조회할 때 계산만 하고, 숨기기만 저장합니다.
- **소유권** — 모든 조회·수정·삭제는 로그인한 사용자 조건을 같이 겁니다. 남의 거래·카테고리·구독·결제는 없는 것과 같아 404이고, 도메인마다 이를 테스트합니다.
- **오류 응답** — 모든 오류를 RFC 9457 Problem Details + 고정된 `code`로 돌려줘서, 클라이언트가 문구를 코드별로 고릅니다.

## 실행

Docker와 JDK 25가 필요합니다. 비밀값은 없습니다(Apple 검증은 공개키, DB는 로컬 전용 계정).

```bash
./gradlew bootRun   # deploy/compose.local.yaml의 PostgreSQL이 같이 뜹니다 (local 프로필)
./gradlew check     # 포맷, 컴파일 경고, 테스트, 아키텍처 규칙
```

- local 프로필에는 예시 데이터가 들어갑니다: 개발 로그인 사용자(`POST /api/v1/auth/dev {"key":"demo"}`), 기본 카테고리, 지난 3개월치 거래, 구독 3개(Netflix, YouTube Premium, iCloud+ 자동 결제). 결제는 서버가 뜰 때 채워집니다.
- 개발 로그인(`/auth/dev`)은 local 프로필에만 있습니다. Apple 계정이 없는 시뮬레이터에서 앱을 확인할 때 씁니다.
- Apple 로그인은 Expo Go 번들 ID(`host.exp.Exponent`)를 받도록 설정되어 있습니다. 다른 번들 ID로 빌드하면 `app.auth.apple.audiences`에 추가합니다.
- API 명세는 실행 후 http://localhost:8080/swagger-ui/index.html 에서 볼 수 있습니다.
