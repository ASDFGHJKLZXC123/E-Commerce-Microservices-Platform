# E-Commerce Microservices Platform

A production-style e-commerce backend built on Java 17, Spring Boot 3.2, and the Spring Cloud ecosystem. Six business services plus a gateway, Eureka service discovery, and a Spring Cloud Config Server — orchestrated by Kafka for async workflows and PostgreSQL / MongoDB / Redis for persistence.

This repository implements the design document `ecommerce-microservices-design-v2.md`.

## Architecture

```
                              ┌─────────────┐
                   client ──▶ │ API Gateway │ (port 8080)
                              └──────┬──────┘
                                     │ lb://
         ┌───────────────────┬───────┴───────┬──────────────────┬─────────────────┐
         ▼                   ▼               ▼                  ▼                 ▼
  ┌───────────┐       ┌──────────┐    ┌────────────┐    ┌──────────┐      ┌──────────────┐
  │   User    │       │ Product  │    │ Inventory  │    │  Order   │      │   Payment    │
  │  (8081)   │       │  (8082)  │    │  (8085)    │    │  (8083)  │      │   (8084)     │
  └─────┬─────┘       └────┬─────┘    └─────┬──────┘    └─────┬────┘      └──────┬───────┘
        │                  │                │                 │                  │
        ▼                  ▼                ▼                 ▼                  ▼
   Postgres           MongoDB          Postgres          Postgres           Postgres
                       Redis             Redis             Redis
                                                                                  │
                                                                                  ▼
                                                       ┌─────────────────────────────────┐
                                       ┌───────────────│  Kafka  (order/payment/inventory│
                                       │                │          /user  events)         │
                                       │                └─────────────────────────────────┘
                                       ▼
                                 ┌─────────────┐
                                 │Notification │ (8086)  ─▶  MailHog
                                 └─────────────┘
```

### Key patterns implemented

- **Saga (choreography)** — services react to each other's events; no central orchestrator.
- **Transactional outbox** — order DB commit and Kafka publish are atomic via an `event_outbox` table polled by a leader-elected publisher (Redis lock).
- **Idempotency** — `Idempotency-Key` header on order creation; webhook event deduplication via unique `provider_event_id`; notification dedup via Redis.
- **Optimistic / pessimistic locking** — pessimistic row locks on inventory during reservation to prevent oversell.
- **Circuit breakers** — Resilience4j on Feign clients (product, inventory).
- **JWT auth** — gateway validates access tokens, propagates `X-User-Id` / `X-User-Roles` to downstream services, which simply trust those headers via `GatewayAuthFilter`.
- **Correlation IDs** — generated at the gateway, forwarded via `X-Correlation-Id`, stamped into every log line via Logback MDC.

## Verified end-to-end

Every capability below has been exercised against the running stack:

| Area | Evidence |
|---|---|
| Registration / login / JWT | Valid + duplicate + weak-password + invalid-email paths; BCrypt cost 12; claims contain `sub`/`email`/`roles`/`type`/`exp` = 15 min |
| Refresh rotation | Old refresh marked `revoked=true`; reusing revoked token → 401 and **all** user's refresh rows revoked (theft response) |
| Password reset | Always returns 200 (no enumeration); token stored as SHA-256 hash; completion revokes all refresh tokens |
| RBAC | Customer → 403 on admin endpoints; admin → 200 |
| Product cache | `products::{id}` key in Redis after first read; update evicts and re-populates |
| Reviews | One-per-user-per-product enforced by compound Mongo unique index; `averageRating` recalculated on submit |
| Inventory no-oversell | 20-thread concurrent reservation race with stock=1 → exactly 1×200 and 19×409 |
| Order saga | `PAYMENT_PENDING → PAID → SHIPPED → DELIVERED` end-to-end via Kafka; all `event_outbox` rows drained within ~1s |
| Idempotency | Same `Idempotency-Key` returns same `orderId`; webhook replayed 3× → 1 `payment_events` row and 1 state change |
| State machine | Cancelling `DELIVERED` → 409 `INVALID_TRANSITION` |
| Circuit breaker | With `product-service` stopped, order creation fails fast (no hang) and service resumes after restart |
| Notifications | 7 event types each produce exactly one email per `(event_id, channel)`; visible in MailHog |
| Gateway | Rate limit trips to 429 after burst; correlation ID round-trips; CORS preflight 200; public endpoints bypass JWT |

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 / Spring Cloud 2023 |
| Gateway | Spring Cloud Gateway (reactive) |
| Service discovery | Netflix Eureka |
| Config | Spring Cloud Config Server (native, classpath-backed) |
| Messaging | Apache Kafka 3.8 (KRaft — no Zookeeper) |
| SQL | PostgreSQL 15 (one DB per service) |
| NoSQL | MongoDB 7 (products) |
| Cache | Redis 7 (product cache, outbox lock, notification dedup, gateway rate limit) |
| Auth | JWT (access + refresh with rotation) |
| Migrations | Flyway |
| Resilience | Resilience4j |
| Build | Maven multi-module |
| Container | Docker + Docker Compose |

## Quick start

```bash
cd ecommerce-platform
cp .env.example .env               # defaults are fine for local dev

# 1. Build every JAR (uses local Maven; Java 17 required)
./scripts/build-all.sh

# 2. Boot the whole platform
docker compose up -d --build

# 3. Wait ~60–90 seconds for services to register with Eureka, then verify
./scripts/healthcheck.sh

# 4. Register demo users
./scripts/seed-data.sh

# 5. (optional) Grant admin role to admin@ecommerce.local
./scripts/grant-admin.sh admin@ecommerce.local
```

## Sample end-to-end flow

```bash
# Register
curl -X POST http://localhost:8080/api/v1/users/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"Alice@12345","firstName":"Alice","lastName":"J"}'

# Login and capture access token
ALICE=$(curl -s -X POST http://localhost:8080/api/v1/users/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"Alice@12345"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["accessToken"])')

# Create a product (needs ADMIN; see grant-admin.sh)
ADMIN=$(curl -s -X POST http://localhost:8080/api/v1/users/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@ecommerce.local","password":"Admin@12345"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["accessToken"])')

curl -X POST http://localhost:8080/api/v1/products \
  -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' \
  -d '{
    "name":"Wireless Headphones","slug":"wireless-headphones",
    "description":"Noise-cancelling","basePrice":199.99,"currency":"USD",
    "categoryId":"electronics","brand":"Acme",
    "variants":[{"sku":"WH-BLK","attributes":{"color":"black"},"priceDelta":0}],
    "images":[],"tags":["audio"]
  }'

# Seed inventory (admin)
curl -X POST http://localhost:8080/api/v1/inventory \
  -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' \
  -d '{"sku":"WH-BLK","productId":"<product-id>","quantity":50}'

# Place an order (customer)
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Authorization: Bearer $ALICE" \
  -H "Idempotency-Key: $(uuidgen)" \
  -H 'Content-Type: application/json' \
  -d '{
    "items":[{"sku":"WH-BLK","quantity":1}],
    "shippingAddressId":"addr_dev",
    "paymentMethodId":"pm_card_visa"
  }'
```

In mock payment mode (`STRIPE_SECRET_KEY=sk_test_mock`) the payment auto-succeeds, so within a few seconds the order transitions from `PAYMENT_PENDING` → `PAID` and a confirmation email lands in [MailHog](http://localhost:8025).

## URLs

| URL | Purpose |
|---|---|
| http://localhost:8080 | API Gateway (all API calls go here) |
| http://localhost:8761 | Eureka dashboard |
| http://localhost:8888/application/default | Config Server (view shared config) |
| http://localhost:8025 | MailHog (captured emails) |
| http://localhost:9411 | Zipkin |
| http://localhost:8081/swagger-ui.html | User Service docs |
| http://localhost:8082/swagger-ui.html | Product Service docs |
| http://localhost:8083/swagger-ui.html | Order Service docs |
| http://localhost:8084/swagger-ui.html | Payment Service docs |
| http://localhost:8085/swagger-ui.html | Inventory Service docs |

## Module layout

```
ecommerce-platform/
├── pom.xml                        # Maven parent (BOM + module list)
├── docker-compose.yml
├── common-lib/                    # shared DTOs, JWT, exceptions, correlation IDs
├── config-server/                 # Spring Cloud Config (classpath-backed)
├── eureka-server/                 # Netflix Eureka
├── api-gateway/                   # Spring Cloud Gateway + JWT validation + rate limiting
├── user-service/                  # Auth, profiles, addresses (Postgres)
├── product-service/               # Catalog + reviews (Mongo + Redis cache)
├── inventory-service/             # Stock, reservations (Postgres + Redis)
├── order-service/                 # Orders, saga, outbox (Postgres + Redis)
├── payment-service/               # Mock Stripe, refunds (Postgres)
├── notification-service/          # Email via MailHog (Postgres + Redis dedup)
└── scripts/                       # build, healthcheck, seed, grant-admin
```

## Service → port map

| Service | Port | Database |
|---|---|---|
| api-gateway | 8080 | — |
| user-service | 8081 | postgres-user (5432) |
| product-service | 8082 | mongodb (27017) |
| order-service | 8083 | postgres-order (5434) |
| payment-service | 8084 | postgres-payment (5435) |
| inventory-service | 8085 | postgres-inventory (5433) |
| notification-service | 8086 | postgres-notification (5436) |
| eureka-server | 8761 | — |
| config-server | 8888 | — |

## Design decisions (recap)

Full ADRs live in `../ecommerce-microservices-design-v2.md`. Short form:

1. **Microservices over monolith** — showcase distributed patterns.
2. **Kafka over RabbitMQ** — log-based replay, partition ordering.
3. **Mongo for products, Postgres for the rest** — right tool per domain.
4. **JWT with refresh rotation** — stateless at the gateway; refresh reuse → revoke-all as theft response.
5. **Database per service** — no cross-service joins; data duplicated via events.
6. **Choreography saga** — no central orchestrator; services react to events.
7. **Transactional outbox** — guaranteed publish without 2PC.
8. **Spring Cloud Gateway** — consistent JVM stack with the services.

## Stripe integration

The `payment-service` ships with a mock gateway (`MockStripeGateway`) that auto-confirms payments and accepts any webhook signature matching the configured secret. This lets you run the full checkout saga end-to-end without a real Stripe account.

To use real Stripe:

1. Add the `stripe-java` dependency to `payment-service/pom.xml`.
2. Replace `MockStripeGateway` with an implementation that calls the real Stripe API and verifies webhooks via `Webhook.constructEvent(payload, signature, secret)`.
3. Set `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` in `.env`.
4. Run `stripe listen --forward-to localhost:8080/api/v1/payments/webhooks/stripe`.

## Known limitations

- Mock Stripe integration in MVP (swap with `stripe-java` SDK for production).
- No dedicated search engine — relying on MongoDB text search.
- K8s manifests, Terraform, and observability infra (Prometheus/Grafana/Kibana dashboards) are in the design document but not checked in; Micrometer Prometheus endpoints are exposed on every service at `/actuator/prometheus`.
- Admin role must be granted via SQL for the MVP (see `scripts/grant-admin.sh`).
- No frontend. Use curl / Postman / Swagger UI.

## Troubleshooting

- **JARs missing when `docker compose up`** — run `./scripts/build-all.sh` first. The Dockerfiles copy pre-built JARs from each module's `target/`.
- **`Connection refused` on Kafka** — Kafka takes ~20s. Re-run `docker compose logs -f kafka` until you see `Kafka Server started`.
- **`Service not registered with Eureka`** — check Eureka dashboard at http://localhost:8761. If a service is missing, look at its logs for DB / Kafka connection errors.
- **503 from gateway right after restarting a backend** — Spring Cloud LoadBalancer caches Eureka entries; wait ~30s for the next heartbeat or `docker compose restart api-gateway`.
- **Order creation returns `INSUFFICIENT_STOCK`** — you need to seed inventory first via `POST /api/v1/inventory` (admin).
- **Product read returns 500 after toggling cache config** — stale Redis entries from an earlier serializer. Flush with `docker exec $(docker compose ps -q redis) redis-cli FLUSHALL`.
