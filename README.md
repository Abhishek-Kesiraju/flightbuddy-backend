# FlightBuddy Backend

Spring Boot 3 / Java 21 backend for **FlightBuddy** — a same-flight travel companion marketplace. Built as a well-modularised Spring Modulith (a monolith with strict module boundaries) that can be split into microservices along those boundaries when scale demands it.

Companion repo: [`flightbuddy-frontend`](../flightbuddy-frontend) (Nx workspace — Angular web + Ionic/Capacitor mobile).

Full design detail lives in the team's BRD and SDS (v1.1); this README summarises what's needed to build and run the service.

## Tech stack

| Concern | Choice |
| --- | --- |
| Language / runtime | Java 21 (virtual threads for I/O-heavy integrations) |
| Framework | Spring Boot 3.3+, Spring Modulith |
| Security | Spring Security + OIDC, short-lived JWTs + rotating refresh tokens |
| Persistence | Spring Data JPA / Hibernate, Flyway migrations, PostgreSQL 16 (schema per module) |
| Cache | Redis (search cache, rate limiting, OTP store, WebSocket session registry) |
| API | REST + OpenAPI 3 (springdoc); WebSocket/STOMP for chat and live trip status |
| Payments | PaymentPort abstraction — StripeAdapter (Canada/US), RazorpayAdapter/Cashfree (India) |
| Flight data | Adapter over FlightAware AeroAPI / Cirium |
| KYC | KycPort — Persona/Onfido (NA), Signzy/HyperVerge/IDfy + Aadhaar eKYC (India) |
| Build | Gradle, GitHub Actions, Docker (Jib), Testcontainers |
| Observability | Micrometer + Prometheus/Grafana, OpenTelemetry, Loki |

## Module map

Each top-level package under `com.flightbuddy.*` is a Spring Modulith module with its own schema, communicating with the others only through domain events.

| Module | Responsibility | BRD reqs |
| --- | --- | --- |
| `identity` | Registration, login, OTP, OAuth2/OIDC, roles, token issuance | FR-01 |
| `profile` | Buddy profiles, KYC orchestration, badges, verification states | FR-02, 03, 06 |
| `flight` | Flight catalogue cache, validation, live status polling, arrival detection | FR-04, 32 |
| `trip` | Buddy trip enrolments, boarding-pass confirmation | FR-04, 05 |
| `matching` | Search by flight+date, ranking, companion requests, accept/decline | FR-10–14 |
| `booking` | Bookings, cancellation policy, escrow orchestration, refunds, disputes | FR-14, 15, 20–24, 34 |
| `points` | Points ledger, accrual rules, rewards catalogue, redemptions, expiry | FR-40–44 |
| `messaging` | Match-scoped chat (WebSocket/STOMP), contact masking | FR-30 |
| `safety` | Check-in QR/PIN handshake, SOS, ratings/reviews, moderation, fraud signals | FR-31, 33, 51, 52 |
| `admin` | Back-office APIs: KYC queue, disputes, refunds, config, audit log | FR-50, 53, 54 |

Module boundaries are enforced at build/test time via Spring Modulith's verification tests — see `ApplicationModulesTest` (add under `src/test/java/com/flightbuddy` once modules have real classes).

## Prerequisites

- JDK 21
- Docker (for Testcontainers-backed integration tests and local Postgres/Redis)
- PostgreSQL 16 and Redis running locally, or via `docker compose up` (compose file TBD)

## Getting started

```bash
./gradlew bootRun
```

The app starts on `:8080`. OpenAPI docs are served at `/api/v1/docs` (Swagger UI) and `/api/v1/openapi` (raw spec) once the app is running.

## Testing

```bash
./gradlew test          # unit tests (JUnit 5 + Mockito, jqwik property tests)
./gradlew check         # includes Testcontainers-backed integration tests
```

External providers (Stripe, Razorpay/Cashfree, flight-data, KYC) are stubbed in tests via stripe-mock, sandbox recordings, and WireMock — no live provider calls in CI.

## Critical invariants (do not violate)

- A booking's settlement (payment transfer + points accrual) executes **exactly once** — idempotency keys on `payments` and `points_ledger`, guarded by the booking state machine.
- The points balance is always the sum of the ledger; there is no mutable balance column.
- A `buddy_trip` can hold at most one active booking.
- India-region payment and KYC records are written **only** to the `ap-south-1` (Mumbai) data store per RBI localisation — never replicated cross-region.

## Deployment

Two regions from launch: `ca-central-1` (Canada/US) and `ap-south-1` (India), with latency-based routing at the edge. Docker images built with Jib, deployed to ECS Fargate (MVP), with an upgrade path to EKS. DB migrations run via Flyway, gated before rollout. See `.github/workflows/ci.yml` for the build/test pipeline.

## Repo layout

```
src/main/java/com/flightbuddy/
  identity/ profile/ flight/ trip/ matching/
  booking/  points/  messaging/ safety/ admin/
  common/            # cross-cutting: event, security, web, config
src/main/resources/
  application.yml
  db/migration/<module>/   # Flyway migrations, one dir per module schema
docs/                       # architecture notes, ADRs
```
