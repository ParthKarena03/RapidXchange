<div align="center">

<img src="docs/logo.svg" alt="RapidXchange" width="96" />

<br/><br/>

# RapidXchange

**High-performance multi-asset order matching engine with real-time market data**

*Author: [Parth Karena](#author)*

*Java 21 · Spring Boot 3.3 · Hexagonal Architecture · Event Sourcing · LMAX Disruptor*

<br/>

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=flat-square&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Kafka](https://img.shields.io/badge/Kafka-3.7-231F20?style=flat-square&logo=apachekafka&logoColor=white)](https://kafka.apache.org/)
[![Redis](https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white)](https://redis.io/)
[![License](https://img.shields.io/badge/License-MIT-6366F1?style=flat-square)](LICENSE)

<br/>

[![Architecture](https://img.shields.io/badge/Architecture-Hexagonal%20%2F%20Ports%20%26%20Adapters-818CF8?style=flat-square)](docs/adr/ADR-001-hexagonal-architecture.md)
[![Concurrency](https://img.shields.io/badge/Concurrency-LMAX%20Disruptor%20%2B%20Virtual%20Threads-818CF8?style=flat-square)](docs/adr/ADR-003-disruptor-virtual-threads.md)
[![Testing](https://img.shields.io/badge/Tests-ArchUnit%20%7C%20Testcontainers%20%7C%20Gatling-818CF8?style=flat-square)]()

<br/>

[Architecture](#architecture) · [Market Data](#real-time-market-data) · [Getting Started](#getting-started) · [Performance](#performance-targets) · [ADRs](#architecture-decision-records) · [Dashboard](#endpoints)

</div>

---

A high-performance, multi-asset order matching engine built with Java 21 and Spring Boot 3.3,
using hexagonal architecture, event sourcing, LMAX Disruptor concurrency, and a full
observability stack.

RapidXchange is a study of exchange-grade engineering built in the open: the goal is a codebase where
every significant decision is written down and enforced by tests, not just described. It is not
a production trading venue and has never handled real orders — see
[Project Status](#project-status).

---

## What This Project Does

RapidXchange accepts limit and market orders via REST, gRPC, or WebSocket; matches them using
price-time priority; publishes trade executions to Kafka; and provides a real-time order book
**and real-time market data** (statistics, trade tape, candles) via REST, WebSocket and a live
trading dashboard.

```
Client → REST / gRPC / WebSocket
             ↓
        [RapidXchange Engine]
             │
             ├─→ PostgreSQL   (event store — source of truth)
             ├─→ Redis        (idempotency keys)
             └─→ Kafka        (trade execution stream)
```

The domain is intentionally decoupled from every framework. The matching logic in `modules/domain`
has zero Spring, zero Kafka, zero JDBC — it is plain Java 21. Hexagonal boundary violations
break the build via ArchUnit.

---

## Project Status

RapidXchange is functional end-to-end on a local machine and is under active development. Before you
build on it, know what it is and is not:

- **Not a production trading venue.** There is no authentication, authorization, rate limiting,
  position or risk management, settlement, or regulatory reporting. Do not expose it to the
  public internet or point real money at it.
- **Single-node.** Matching is deliberately single-writer per JVM (see
  [ADR-003](docs/adr/ADR-003-disruptor-virtual-threads.md)). There is no clustering, leader
  election, or cross-node failover.
- **The dashboard simulates activity when idle.** With an empty book the UI at
  `http://localhost:8080` renders a generated mock feed (and simulated 24h figures) so the page is
  not blank, and shows a **DEMO** badge. As soon as real orders arrive for a symbol, that symbol
  switches to live engine data; its High / Low / Volume / VWAP / Change come from real trades —
  never from the simulation. Orders you place via REST/gRPC are always real — only the idle
  animation is synthetic.
- **Performance figures are targets, not benchmark results.** See
  [Performance Targets](#performance-targets).

Bug reports and pull requests are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Architecture

### Hexagonal Architecture (Ports & Adapters)

```
adapter-rest  ┐
adapter-grpc  ├──→ port/inbound  →  application  →  domain
adapter-ws    ┘         ↑                  ↓
                   port/outbound ←── adapter-persistence
                                ←── adapter-kafka
                                ←── adapter-redis
```

The application layer knows only about Java interfaces (ports). Adapters implement those
interfaces. The domain knows nothing outside `java.*`. See [ADR-001](docs/adr/ADR-001-hexagonal-architecture.md).

### LMAX Disruptor — Single-Writer Principle

All matching runs on **one thread**. HTTP/gRPC threads publish commands to the Disruptor ring
buffer; the single `MatchingEventHandler` dequeues them and owns every `OrderBook` exclusively.
Zero locks in the hot path. I/O (Kafka, PostgreSQL) dispatches to virtual threads off the
critical path.

```
[REST thread]  ┐
[gRPC thread]  ├──→ RingBuffer (4096) ──→ MatchingEventHandler (1 thread)
[WS thread]    ┘                                    │
                                       ┌────────────┴────────────┐
                                  Kafka publish           PostgreSQL write
                               (virtual thread)          (virtual thread)
```

See [ADR-003](docs/adr/ADR-003-disruptor-virtual-threads.md).

### Event Sourcing + CQRS

Every state change is persisted as an immutable event before it takes effect. The `OrderBook`
reconstructs its state by replaying events on startup. The read side is served from immutable
snapshots that the matching thread publishes after each order (book snapshots and market data),
so readers never touch live book state.

```sql
order_events(id, symbol, sequence, event_type, payload JSONB, occurred_at, idempotency_key)
```

See [ADR-002](docs/adr/ADR-002-event-sourcing-cqrs.md).

### Price Representation (ADR-006)

Prices are stored as `long` ticks and quantities as `long` lots inside the domain. `BigDecimal`
only appears at REST/gRPC boundaries. This eliminates floating-point rounding in the critical
path and makes the matching logic trivially testable.

See [ADR-006](docs/adr/ADR-006-long-ticks-bigdecimal.md).

---

## Real-Time Market Data

RapidXchange derives market data **from the trades the engine actually executes** — no simulated
numbers once a symbol has traded. The design is recorded in
[ADR-008](docs/adr/ADR-008-market-data-derivado-de-trades.md).

| What | Detail |
|---|---|
| Statistics | Last, open, high, low, VWAP, change, change %, volume, trade count |
| Trade tape | Newest first, last 100 trades, each with a price direction (`UP` / `DOWN` / `FLAT`) |
| Candles | One-minute OHLC + volume, last 120 per symbol |
| Window | Rolling **24 hours anchored at the most recent trade** (see notes below) |

### REST

| Endpoint | Returns |
|---|---|
| `GET /api/v1/markets/{symbol}/stats` | Rolling 24h statistics |
| `GET /api/v1/markets/{symbol}/trades?limit=50` | Trade tape, newest first (`limit` 1–100) |
| `GET /api/v1/markets/{symbol}/candles?limit=60` | One-minute candles, oldest first (`limit` 1–120) |

```bash
curl http://localhost:8080/api/v1/markets/PETR4/stats
```

```json
{
  "symbol": "PETR4",
  "lastPrice": 30.60,
  "openPrice": 30.50,
  "highPrice": 30.60,
  "lowPrice": 30.50,
  "vwap": 30.5600,
  "change": 0.10,
  "changePercent": 0.33,
  "volume": 250,
  "tradeCount": 2,
  "asOf": "2026-11-18T03:36:16.778592831Z"
}
```

```bash
curl "http://localhost:8080/api/v1/markets/PETR4/trades?limit=2"
```

```json
[
  { "tradeId": "d81ace0b-…", "price": 30.60, "quantity": 150, "time": "2026-11-18T03:36:16.778Z", "direction": "UP" },
  { "tradeId": "d5086c51-…", "price": 30.50, "quantity": 100, "time": "2026-11-18T03:36:16.778Z", "direction": "FLAT" }
]
```

```bash
curl http://localhost:8080/api/v1/markets/PETR4/candles
```

```json
[
  { "openTime": "2026-11-18T03:36:00Z", "open": 30.50, "high": 30.60, "low": 30.50, "close": 30.60, "volume": 250, "trades": 2 }
]
```

### WebSocket

Subscribe to `/topic/market/{SYMBOL}` (STOMP over SockJS at `/ws`). A message carries the complete
current state — `stats`, the latest 30 `trades` and the latest 60 `candles` — every 500 ms
(`rapidxchange.ws.market-push-interval-ms`), so a client that connects mid-stream is fully up to date
after one interval. Symbols that have never traded are not pushed.

### Behaviour worth knowing

- **A symbol that has not traded is a valid, empty market**, not an error: `/stats` returns `200` with
  `null` prices and `tradeCount: 0`; `/trades` and `/candles` return `[]`. Resting orders alone do not
  create market data — only executed trades do.
- **The window is anchored at the last trade, not the wall clock.** An idle market keeps its last
  known high, low and volume instead of reporting zeros; `asOf` tells you how fresh it is.
- **The tape shows price direction, not the aggressor side.** The engine does not record who
  initiated a trade, so `direction` follows the tick rule: a price change sets it, an unchanged
  price keeps the previous direction.
- **Read-your-writes.** Statistics are published before an order is acknowledged, so a client whose
  `POST /orders` has returned can immediately read statistics that include its own trades.
- **Restart-safe.** Market data is rebuilt from the persisted `TradeExecuted` events with their
  original ids and timestamps.
- **Prices are exact.** Ticks are converted to decimals only at the REST/WebSocket boundary
  (ADR-006); VWAP and change % are `BigDecimal`, never floating point.
- **Out-of-range `limit` values are clamped**; a non-numeric `limit` returns `400`.

---

## Module Structure

```
modules/
├── domain/              # Pure Java — OrderBook, Order, matching logic, domain events, market data
├── application/         # Use cases, inbound/outbound port interfaces
├── adapter-rest/        # Spring MVC controllers (orders, books, market data), DTOs, Swagger/OpenAPI
├── adapter-grpc/        # gRPC service (PlaceOrder, CancelOrder, StreamBookUpdates)
├── adapter-ws/          # WebSocket STOMP push (book every 250ms, market data every 500ms)
├── adapter-persistence/ # Spring Data JDBC + Flyway, PostgreSQL event store
├── adapter-kafka/       # Avro producers (Confluent Schema Registry)
├── adapter-redis/       # Lettuce client — idempotency store
├── observability/       # Micrometer, OpenTelemetry, structured logging (Logback)
├── bootstrap/           # @SpringBootApplication, Disruptor wiring, static dashboard
└── tests-architecture/  # ArchUnit rules — 14 hexagonal boundary checks
```

---

## Technology Stack

| Layer | Technology | Why |
|---|---|---|
| Language | Java 21 | Virtual Threads (Loom), Records, Sealed Interfaces, Pattern Matching |
| Framework | Spring Boot 3.3 | Auto-configuration, Actuator, dependency injection — kept out of domain |
| Concurrency | LMAX Disruptor 4 | Lock-free ring buffer; single-writer eliminates synchronization on matching |
| Concurrency | Virtual Threads (JEP 444) | High-throughput I/O without reactive complexity |
| Persistence | PostgreSQL 16 + Spring Data JDBC | Append-only event store; JDBC chosen over JPA to avoid lazy-load surprises |
| Migrations | Flyway 10 | Schema evolution in version control alongside code |
| Messaging | Apache Kafka 3.7 | At-least-once delivery of trade executions to downstream consumers |
| Schema | Confluent Avro + Schema Registry | Backwards-compatible schema evolution with compile-time contracts |
| Cache | Redis 7 (Lettuce) | Sub-millisecond idempotency checks |
| REST | Spring MVC + OpenAPI 3 | Swagger UI at `/swagger-ui.html` |
| gRPC | grpc-java 1.65 + Spring gRPC | Server-streaming for real-time book updates |
| WebSocket | Spring WebSocket + STOMP | Push book snapshots (250ms) and market data (500ms) to the browser dashboard |
| Resilience | Resilience4j | Circuit breaker on external dependencies |
| Observability | Micrometer + OpenTelemetry | Metrics → Prometheus, Traces → Grafana Tempo |
| Logging | Logback + Logstash encoder | Structured JSON logs → Grafana Loki |
| Dashboards | Grafana | Pre-provisioned dashboards: JVM, Kafka lag, matching throughput |
| Testing | JUnit 5, AssertJ, Mockito | Unit + integration tests; the domain is tested without mocks |
| Property tests | jqwik | Randomised invariant verification of OrderBook |
| Architecture | ArchUnit | Hexagonal boundary violations break `mvn verify` |
| Integration | Testcontainers | PostgreSQL 16 + Redis 7 — never H2 or in-memory substitutes |
| Load testing | Gatling | REST scenarios: smoke / steady-state 50 VU / ramp to 200 VU |
| Benchmarks | JMH | Throughput and latency of the matching hot path |
| Build | Maven 3.9 (multi-module) | Consistent build lifecycle; JIB for Docker image production |
| Container | Google JIB | Reproducible Docker images without a Dockerfile |
| Formatting | Spotless + google-java-format | Enforced on every push via GitHub Actions |

---

## Key Engineering Practices

### Idempotency

Every write operation requires an `Idempotency-Key` UUID header. Duplicate requests return the
original result without re-processing. Keys are stored in Redis with a 24-hour TTL.

### No Lombok

Records cover immutable value objects. Builders and factory methods (`Order.limitBuy(...)`) cover
construction. Keeping the code standard Java reduces onboarding friction and IDE configuration
requirements.

### No `@Transactional` in the Domain or Application Layer

`@Transactional` lives exclusively on the persistence adapter. The application layer is
framework-agnostic and testable without a Spring context.

### Structured Logging

Every log statement uses key-value pairs (`kv("orderId", id), kv("price", price)`). String
concatenation is prohibited. TraceId and SpanId propagate via MDC.

### No H2 / Embedded Databases

Integration tests use real PostgreSQL and Redis via Testcontainers. Mock-based tests that passed
while real tests would have failed are a class of defect this project explicitly avoids.

### ArchUnit — Compile-Time Boundary Enforcement

14 rules check that:
- Domain classes import nothing outside `java.*` and the domain package
- Application layer imports nothing from adapters
- Controllers do not reach into the domain directly (must go through use cases)
- `@Transactional` is not used in the domain or application layer

A violation fails `mvn verify` and blocks the CI pipeline.

---

## Performance Targets

These are the design targets the engine is built and tuned against, verified locally with JMH
(micro-benchmarks) and Gatling (end-to-end load tests). They are not published results from a
controlled benchmark environment — numbers on your hardware will differ, so measure before you
quote them:

| Metric | Target |
|---|---|
| Matching throughput per symbol | > 100,000 orders/s |
| Matching latency p50 | < 10 µs |
| Matching latency p99 | < 100 µs |
| REST submit p99 (steady 50 VU) | < 5 ms |
| gRPC submit p99 | < 2 ms |
| REST error rate at peak | < 0.1% |

Run benchmarks: `make bench`  
Run load test (requires running instance): `make load`

---

## Getting Started

### Prerequisites

- Java 21+
- Docker + Docker Compose
- GNU Make

### Run Locally

```bash
# 1. Start all infrastructure (PostgreSQL, Redis, Kafka, Grafana stack)
make infra-up

# 2. Compile and install all modules
./mvnw install -DskipTests

# 3. Start the application
make run
```

### Endpoints

| Endpoint | URL |
|---|---|
| Trading Dashboard | http://localhost:8080 |
| Market data (REST) | http://localhost:8080/api/v1/markets/{symbol}/stats |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:9081/actuator/health |
| Prometheus metrics | http://localhost:9081/actuator/prometheus |
| gRPC | localhost:9091 |
| Grafana | http://localhost:3000 (admin / admin) |

### Place an Order (curl)

```bash
# Limit buy: 100 units of PETR4 at R$ 38.50
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"symbol":"PETR4","side":"BUY","type":"LIMIT","price":38.50,"quantity":100}'

# Market sell: 50 units of PETR4
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"symbol":"PETR4","side":"SELL","type":"MARKET","quantity":50}'

# Get book snapshot
curl http://localhost:8080/api/v1/books/PETR4

# Cancel an order
curl -X DELETE http://localhost:8080/api/v1/orders/{orderId} \
  -H "Idempotency-Key: $(uuidgen)"

# Market data (available once the symbol has traded)
curl http://localhost:8080/api/v1/markets/PETR4/stats
curl "http://localhost:8080/api/v1/markets/PETR4/trades?limit=20"
curl "http://localhost:8080/api/v1/markets/PETR4/candles?limit=60"
```

To see market data appear, cross the book: place a limit **sell** and then a limit **buy** at the
same price for the same symbol, then call `/stats`.

### Run Tests

```bash
# Unit tests only (fast, no Docker needed)
./mvnw test

# Full verification: compile, unit tests, ArchUnit rules, formatting check (JDK 21)
make verify

# Plus the Testcontainers integration tests (requires Docker)
make verify-it

# Architecture tests only
./mvnw test -pl modules/tests-architecture

# End-to-end smoke test against a running instance (needs curl + jq)
make smoke

# Dashboard JavaScript tests in jsdom (needs Node 18+; no browser or engine)
make ui-test

# JMH benchmarks
make bench
```

---

## IntelliJ IDEA Setup

1. Open the project root as a Maven project.
2. Run `./mvnw generate-sources compile -DskipTests` once to generate Avro and Protobuf sources.
3. In IntelliJ: **Maven → Reload All Maven Projects**.
4. Mark generated source roots if IntelliJ does not pick them up automatically:
   - `modules/adapter-kafka/target/generated-sources/avro`
   - `modules/adapter-grpc/target/generated-sources/protobuf/java`
5. Use JDK 21 (not 22+) for local builds to keep Spotless formatting checks consistent with CI.

---

## Observability

Start the full stack with `make infra-up`. Pre-provisioned Grafana dashboards at
`http://localhost:3000`:

| Dashboard | What it shows |
|---|---|
| JVM / Spring Boot | Heap, GC, thread pool, HTTP latency histograms |
| Matching Engine | Ring buffer fill, orders/s, trade rate, p99 matching latency |
| Kafka | Consumer lag, producer throughput, topic partition health |
| Distributed Traces | End-to-end request trace from HTTP → Disruptor → Kafka |

Logs are shipped to Loki in JSON format and queryable via Grafana Explore.

---

## Architecture Decision Records

| ADR | Decision |
|---|---|
| [ADR-001](docs/adr/ADR-001-hexagonal-architecture.md) | Hexagonal Architecture (Ports & Adapters) |
| [ADR-002](docs/adr/ADR-002-event-sourcing-cqrs.md) | Event Sourcing + CQRS |
| [ADR-003](docs/adr/ADR-003-disruptor-virtual-threads.md) | LMAX Disruptor + Virtual Threads |
| [ADR-006](docs/adr/ADR-006-long-ticks-bigdecimal.md) | `long` ticks in domain, `BigDecimal` at REST/gRPC boundary |
| [ADR-007](docs/adr/ADR-007-observability-strategy.md) | Observability strategy (Micrometer, OTel, Loki) |
| [ADR-008](docs/adr/ADR-008-market-data-derivado-de-trades.md) | Market data derived from trades, published as an immutable snapshot |

---

## Makefile Targets

```
make infra-up     Start the full local stack (Postgres, Redis, Kafka, observability)
make infra-down   Stop and remove all local infrastructure containers
make db-migrate   Run Flyway migrations against the local database
make build        Compile all modules (skip tests)
make test         Run unit tests (no containers required)
make format       Apply Spotless / google-java-format (JDK 21)
make verify       Compile, unit tests, ArchUnit, JaCoCo, formatting check
make verify-it    Full verification including integration tests (requires Docker)
make run          Start the application locally (requires infra-up first)
make smoke        Run smoke tests against a running local instance
make ui-test      Test the dashboard JavaScript in jsdom (needs Node 18+)
make bench        Run JMH micro-benchmarks
make load         Run Gatling load tests (requires a running instance)
make image        Build the Docker image with JIB
make deploy-demo  Build the image and start the full demo stack
```

---

## Contributing

Issues and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) covers IDE setup,
commit conventions, the Java style rules this codebase enforces, and the Definition of Done.

Before opening a PR, run `make verify-it` — it runs the unit tests, the Testcontainers integration
tests, and the ArchUnit boundary rules that gate the build.

---

## Author

**Parth Karena** — author of RapidXchange, including the real-time market-data engine, the dashboard
integration and the project documentation. See the [CHANGELOG](CHANGELOG.md) for what changed.

## License

Released under the [MIT License](LICENSE). RapidXchange builds on the MIT-licensed *Athena Matching
Engine* by Rodrigo Scharp; the original copyright notice is retained in [LICENSE](LICENSE) as the
license requires.
