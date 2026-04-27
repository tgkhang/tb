# Digital Bank Onboarding System

A Spring Boot 3.x microservices project that orchestrates a multi-step customer onboarding flow for a digital bank.

## Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│                        UI / API Gateway                          │
└─────────────────────────────┬────────────────────────────────────┘
                              │ REST
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│              onboarding-orchestrator  (:8080)                    │
│                                                                  │
│  Session state machine:                                          │
│  INITIATED → DETAILS_PENDING → DOCS_UPLOADED → IDENTITY_CHECKING│
│  → COMPLIANCE_PENDING → ACCOUNT_CREATING → COMPLETE             │
│  Error: IDV_FAILED | NEEDS_REVIEW | FAILED                       │
│                                                                  │
│  Downstream HTTP (via Resilience4j):                             │
│    Document Service  (:8081)  POST /document/upload              │
│    IDV Service       (:8082)  POST /idv/verify                   │
│    CIS Service       (:8083)  POST /customers                    │
│    Compliance        (:8084)  POST /compliance/check (async)     │
│                                                                  │
│  Kafka PRODUCES: account.requested, onboarding.status.changed   │
│  Kafka CONSUMES: account.opened, account.failed                 │
└────────────────────────┬────────────────────────────────────────┘
                         │ Kafka
                         ▼
┌────────────────────────────────────────────────────────────────┐
│           account-creation-service  (:8086)                     │
│                                                                 │
│  CONSUMES: account.requested                                    │
│  Calls:    mock-core-banking (:8085) POST /accounts             │
│  PRODUCES: account.opened | account.failed                      │
│  DLQ:      account.requested.dlq (after 3 failed attempts)      │
└────────────────────────────────────────────────────────────────┘
```

## Project Structure

```
service-itergration/
├── pom.xml                          # Root multi-module Maven POM
├── docker-compose.yml               # Full local stack
├── onboarding-orchestrator/         # Main orchestrator service
│   ├── src/main/java/com/digitalbank/onboarding/
│   │   ├── domain/                  # JPA entities, enums
│   │   ├── application/             # Session state machine service
│   │   ├── web/                     # REST controllers, DTOs, filters
│   │   └── infrastructure/          # Kafka, HTTP clients, persistence
│   └── src/main/resources/
│       ├── application.yml
│       ├── logback-spring.xml       # JSON structured logging
│       └── db/migration/            # Flyway migrations
├── account-creation-service/        # Account creation consumer
│   └── src/main/java/com/digitalbank/account/
├── mock-services/
│   └── wiremock/                    # WireMock JSON stubs per service
└── observability/
    ├── loki-config.yaml
    ├── promtail-config.yaml
    └── grafana/provisioning/        # Auto-provisioned Loki datasource
```

## Tech Stack

| Concern | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.x |
| Messaging | Apache Kafka (Confluent 7.7) |
| Database | PostgreSQL 16 + Flyway migrations |
| Resilience | Resilience4j (circuit breaker, retry, rate limiter) |
| Mocks | WireMock 3.x (Docker + test mode) |
| Testing | JUnit 5, Mockito, Testcontainers |
| Logging | Logback + logstash-logback-encoder (JSON) |
| Observability | Loki + Promtail + Grafana |
| Build | Maven (multi-module) |

## Prerequisites

- **Java 21** (`java -version` should show 21)
- **Maven 3.9+** (or use `./mvnw`)
- **Docker & Docker Compose** (for local stack)

## Running Locally

### 1. Start the full infrastructure stack

```bash
docker compose up -d postgres kafka zookeeper \
  mock-document-service mock-idv-service mock-cis-service \
  mock-compliance-service mock-core-banking \
  loki promtail grafana
```

### 2. Run the orchestrator

```bash
cd onboarding-orchestrator
mvn spring-boot:run
```

### 3. Run the account creation service

```bash
cd account-creation-service
mvn spring-boot:run
```

### 4. Or start everything at once

```bash
# Build JARs first
mvn clean package -DskipTests

# Start everything
docker compose up
```

## REST API

### Create an onboarding session

```bash
curl -X POST http://localhost:8080/onboarding/sessions \
  -H "Content-Type: application/json" \
  -H "X-Idempotency-Key: my-unique-key-001" \
  -d '{"productType": "CURRENT_ACCOUNT"}'
```

Response:
```json
{ "sessionId": "...", "correlationId": "..." }
```

### Submit personal details

```bash
curl -X PUT http://localhost:8080/onboarding/sessions/{sessionId}/details \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Test",
    "dateOfBirth": "1990-01-01",
    "email": "john.test@example.com",
    "phone": "+44700000000"
  }'
```

### Trigger identity verification (document upload + IDV)

```bash
curl -X POST http://localhost:8080/onboarding/sessions/{sessionId}/identity
```

### Poll session status

```bash
curl http://localhost:8080/onboarding/sessions/{sessionId}/status
```

### Get final result (account number etc.)

```bash
curl http://localhost:8080/onboarding/sessions/{sessionId}/result
```

## Kafka Topics

| Topic | Direction | Description |
|---|---|---|
| `account.requested` | orchestrator → account-svc | Triggers account creation |
| `onboarding.status.changed` | orchestrator produces | Every state transition |
| `account.opened` | account-svc → orchestrator | Account created successfully |
| `account.failed` | account-svc → orchestrator | Account creation failed |
| `account.requested.dlq` | dead-letter | After 3 failed attempts |

## Resilience4j Config

All downstream HTTP calls have:
- **Retry**: 3 attempts, exponential backoff (1s → 2s → 4s), on 5xx / IOException
- **Circuit Breaker**: opens after 50% failure rate in a 10-call sliding window
- **Rate Limiter**: 10 req/s across all downstream calls
- **Timeout**: 10–15s per HTTP call (configured on the Apache HTTP client)

## Running Tests

```bash
# Unit tests only
mvn test

# Integration tests (requires Docker for Testcontainers)
mvn verify

# Single module
mvn test -pl onboarding-orchestrator
```

Integration tests use **Testcontainers** to spin up real PostgreSQL and Kafka, and **WireMock** for all HTTP downstream stubs. No external services needed.

## Observability

| Service | URL | Credentials |
|---|---|---|
| Grafana | http://localhost:3000 | admin / admin |
| Loki | http://localhost:3100 | — |
| Kafka | localhost:9092 | — |
| PostgreSQL | localhost:5432 | onboarding / onboarding |

All logs are JSON (via logstash-logback-encoder). Every log line includes `correlationId`, `sessionId`, `service`, `level`, and `timestamp`. Promtail ships Docker container logs to Loki. Grafana is pre-provisioned with the Loki datasource.

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/onboarding` | |
| `SPRING_DATASOURCE_USERNAME` | `onboarding` | |
| `SPRING_DATASOURCE_PASSWORD` | `onboarding` | |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | |
| `SERVICES_DOCUMENT_URL` | `http://localhost:8081` | |
| `SERVICES_IDV_URL` | `http://localhost:8082` | |
| `SERVICES_CIS_URL` | `http://localhost:8083` | |
| `SERVICES_COMPLIANCE_URL` | `http://localhost:8084` | |
| `SERVICES_CORE_BANKING_URL` | `http://localhost:8085` | |

## Database Schema

```sql
onboarding_sessions      -- main session state, document refs (JSONB), optimistic locking
session_state_history    -- append-only audit log of every state transition
account_requests         -- idempotency + attempt tracking in account-creation-service
```

Migrations are managed by Flyway and run automatically on startup.

## IDE Setup Note

After opening the project, **reload the Maven project** (right-click `pom.xml` → Maven → Reload Project) to pick up the compiler configuration. The project requires Java 21 — make sure your IDE SDK is set to JDK 21.
