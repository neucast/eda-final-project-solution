# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

DeliverEats — a Java microservices food delivery platform for teaching Event-Driven Architecture (EDA). The starting state is a synchronous blocking chain of 6 services; the goal is to refactor to async Kafka-based communication. See ISSUES.md for the 5 progressive tasks (pub/sub, DLQs, CQRS, Saga, SSE).

## Build & Run

```bash
docker-compose up --build          # Build and start all services + infrastructure
docker-compose stop payment-service  # Simulate failure scenarios
docker-compose start payment-service
```

Individual service builds (from service directory):
```bash
mvn package -DskipTests
```

No test suite or linter is configured.

## Service Ports

| Service       | External Port | Internal Port |
|---------------|---------------|---------------|
| Order         | 8081          | 8080          |
| Kitchen       | 8082          | 8080          |
| Payment       | 8083          | 8080          |
| Rider         | 8084          | 8080          |
| Notification  | 8085          | 8080          |
| Tracking      | 8086          | 8080          |
| Frontend      | 3000          | 80 (nginx)    |
| Kafka         | 9092          | 9092          |
| SQL Server    | 1433          | 1433          |

## Architecture

**Hexagonal Architecture** — every service follows this layout:
```
{service}/src/main/java/com/delivereats/{service}/
├── application/         # DTOs, ApplicationService (use case impl)
├── domain/
│   ├── event/           # Domain events (Java records)
│   ├── model/           # Entities, value objects
│   └── port/in/ out/    # Inbound use-case interfaces, outbound driven ports
└── infrastructure/
    ├── adapter/in/rest/   # Jersey REST resources
    ├── adapter/in/event/  # (Kafka subscribers — to implement)
    ├── adapter/out/rest/  # HTTP adapters to next service (current sync chain)
    ├── adapter/out/event/ # (Kafka publishers — to implement)
    └── config/            # Application bootstrap & wiring
```

**Current flow (synchronous):** Client → Order → Kitchen → Payment → Rider → Notification → Tracking (each blocks ~10s, total ~60s).

**Target flow (async):** Each service publishes a domain event to a Kafka topic; the next service subscribes and reacts independently.

## Shared Kernel (`shared-kernel/`)

Contains the cross-cutting event infrastructure all services depend on:
- `DomainEvent` — marker interface
- `EventBus` — publish/subscribe abstraction
- `KafkaEventBus` — Kafka implementation (producer + consumer with daemon threads)
- `EventHandler<T>` — functional callback interface
- `JsonEventSerializer` — Jackson-based serialization

## Key Environment Variables (docker-compose)

- `BROKER=none` — switch to `kafka` when enabling async messaging
- `KAFKA_BOOTSTRAP_SERVERS=kafka:9092`
- `NEXT_SERVICE_URL` — HTTP URL of next service in the sync chain
- `SQLSERVER_URL`, `SQLSERVER_USER`, `SQLSERVER_PASSWORD` — SQL Server connection

## Kafka Topics

Events: `orders.created`, `kitchen.confirmed`, `payment.completed`, `rider.assigned`, `notification.sent`, `tracking.created`
Errors: `{topic}.dlq` (Dead Letter Queues)

## Database (SQL Server)

`init.sql` creates two tables in the `delivereats` database:
- `order_read_model` — CQRS projection (order status, rider, tracking info)
- `saga_state` — Saga orchestration state tracking

## Frontend (`frontend/`)

Vanilla JS/HTML served by nginx. `js/app.js` handles ordering, `js/tracking.js` polls `/api/orders/{id}/status` every 10s. The "Pizza Imposible" menu item (€99.99) is designed to trigger kitchen failure for Saga testing.

## Tech Stack

- Java 21, Maven, Jersey 3.1.9 (JAX-RS) + Grizzly HTTP server
- Jackson 2.17.0, Apache Kafka clients 3.9.0
- Docker & Docker Compose
- JUnit 5 (dependency present, no tests written)
