# DeliverEats - Event-Driven Architecture Project

## Project Overview
DeliverEats is a Java-based microservices food delivery platform designed to demonstrate and teach Event-Driven Architecture (EDA). The project is structured to evolve from a synchronous, blocking chain of services to an asynchronous, Kafka-based communication model.

### Key Technologies
- **Java 21** with **Maven** for build management.
- **Jersey (JAX-RS)** & **Grizzly** for RESTful APIs and HTTP server.
- **Apache Kafka** for event-driven messaging.
- **SQL Server** for persistence (CQRS read models and Saga state).
- **Docker & Docker Compose** for containerization and orchestration.
- **Nginx** & **Vanilla JS** for the frontend.

### Architecture
The project follows **Hexagonal Architecture** (Ports and Adapters) principles. Each service is organized into:
- `application/`: DTOs and use case implementations (Application Services).
- `domain/`: Business logic, entities, value objects, and domain events.
- `infrastructure/`: External adapters (REST, Kafka) and configuration.

#### Synchronous Flow (Initial State)
`Client -> Order -> Kitchen -> Payment -> Rider -> Notification -> Tracking`
Each service calls the next one via blocking HTTP, resulting in high latency.

#### Asynchronous Flow (Target State)
Services publish domain events to Kafka topics, and subsequent services subscribe to these events to react independently.

## Building and Running

### Full System with Docker Compose
To build and start all infrastructure and services:
```bash
docker-compose up --build
```

### Individual Service Build
From the specific service directory (e.g., `order-service/`):
```bash
mvn package -DskipTests
```
*Note: The `shared-kernel` must be installed (`mvn install`) if building services locally without Docker.*

### Infrastructure
- **Kafka**: Accessible on `localhost:9092`.
- **SQL Server**: Accessible on `localhost:1433`.
- **Frontend**: Accessible on `http://localhost:3000`.

## Service Reference

| Service | Port | Description |
|---------|------|-------------|
| Order | 8081 | Orchestrates the order lifecycle. |
| Kitchen | 8082 | Manages kitchen confirmations and failures. |
| Payment | 8083 | Processes payments. |
| Rider | 8084 | Assigns riders to orders. |
| Notification | 8085 | Sends notifications to users. |
| Tracking | 8086 | Manages order tracking information. |

## Development Conventions

### Coding Style
- **Hexagonal Architecture**: Maintain the separation between domain logic and infrastructure adapters.
- **Domain Events**: Use Java `records` for domain events located in `{service}.domain.event`.
- **Kafka Integration**: Use the `shared-kernel` messaging abstractions (`EventBus`, `KafkaEventBus`) for pub/sub.

### Refactoring Tasks (as per ISSUES.md)
1.  **Task 1 (Pub/Sub)**: Transition from REST to Kafka for `Order -> Kitchen` and `Kitchen -> Payment`.
2.  **Task 2 (DLQs)**: Implement Dead Letter Queues for error handling.
3.  **Task 3 (CQRS)**: Implement a read model for the tracking UI.
4.  **Task 4 (Saga)**: Implement a Saga for distributed transactions (e.g., rolling back order on kitchen failure).
5.  **Task 5 (SSE)**: Implement Server-Sent Events for real-time tracking updates.

### Configuration
- `BROKER=none`: Service uses synchronous HTTP.
- `BROKER=kafka`: Service uses Kafka for communication.
- `NEXT_SERVICE_URL`: Used for synchronous HTTP chaining.
