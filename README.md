# FixForward Repair Request Service

Repair request management microservice for FixForward. It owns repair request creation, fault details, customer request history, request status, and the mandatory AI assessment workflow.

## Current implementation

K4.1 and K4.2 establish the application and persistence foundation:

- Java 21 and Spring Boot 4.2.0
- Maven Wrapper 3.3.4 using Maven 3.10.1
- Spring MVC and Spring Boot Actuator health/info endpoints
- Spring Data JPA with PostgreSQL JDBC
- Flyway-managed database migrations
- Environment-driven database URL and credentials
- PostgreSQL Testcontainers integration tests

RepairRequest and FaultDetails entities and their business tables are introduced in K4.3. Authentication, external service integrations, RabbitMQ, and AI assessment processing remain in their assigned K4 tasks.

## Prerequisites

- Java Development Kit 21
- Docker Desktop with a running Docker Engine (required by the PostgreSQL Testcontainers integration tests)
- Network access for the first Maven Wrapper run, so it can download the configured Maven distribution

## Local database setup

The service owns a dedicated PostgreSQL database named `repair_request_db` and a dedicated login role named `repair_request_user`. A local PostgreSQL server may be shared with other FixForward services, but do not reuse another service's database or application credentials.

Follow [Database Configuration](docs/DATABASE.md) to create the database role and database. Copy `.env.example` to `.env` in the service root and set a local database password. The real `.env` file is ignored by Git and must never be committed.

## Build and verify

Windows PowerShell:

```powershell
.\mvnw.cmd clean verify
```

macOS / Linux:

```bash
./mvnw clean verify
```

The integration tests start a disposable PostgreSQL 16 container and verify database connectivity, Flyway migration application, Hibernate schema validation, repair request and fault details persistence, and database constraints.

## Run locally

Start the application from the service root after completing database setup.

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
./mvnw spring-boot:run
```

The default application port is `8080`. Override it by setting `SERVER_PORT`.

## Health endpoint

Once the application is running:

```text
GET http://localhost:8080/actuator/health
```

The endpoint returns the standard Spring Boot Actuator health response. With database health auto-configuration enabled, an unavailable configured database will affect application health.

## Database migrations

Flyway loads versioned SQL migrations from `src/main/resources/db/migration`. Hibernate is configured with `ddl-auto=validate`; it validates the schema and does not create or update tables. Add future schema changes as new Flyway migrations rather than relying on Hibernate DDL generation.

## Contribution workflow

See [CONTRIBUTING.md](CONTRIBUTING.md) for the repository branch, commit, and pull-request rules.

## API Documentation

See [API Documentation](docs/API.md) for the repair request creation
endpoint, request/response formats and validation error responses.