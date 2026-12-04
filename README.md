# FixForward Repair Request Service

Repair request management microservice for FixForward. It owns repair request creation, fault details, customer request history, request status, and the mandatory AI assessment workflow.

## Current implementation

The Repair Request Service implementation includes:

- Java 21 and Spring Boot 4.2.0.
- Maven Wrapper 3.3.4 using Maven 3.10.1.
- Spring MVC and Spring Boot Actuator health/info endpoints.
- Spring Data JPA with PostgreSQL JDBC.
- Flyway-managed database migrations.
- Environment-driven database URL and credentials.
- PostgreSQL Testcontainers integration tests.
- JWT authentication using HS256.
- Customer identity derivation from the verified JWT `userId` claim.
- Customer-role authorization for repair request creation.
- Product ownership verification through the Product Service API.
- Original Bearer token propagation to Product Service.
- Prevention of repair request persistence when product ownership verification fails.

The Repair Request Service owns its database. Product and customer identifiers remain external UUID references; no cross-service database access or foreign keys are introduced.

RabbitMQ publishing, document attachments, and AI assessment processing remain in their assigned future tasks.

## Prerequisites

- Java Development Kit 21.
- Docker Desktop with a running Docker Engine (required by PostgreSQL Testcontainers integration tests).
- PostgreSQL for local application execution.
- Product Service running and reachable for repair request creation.
- A shared Base64-encoded JWT secret configured consistently across participating services.
- Network access for the first Maven Wrapper run.

## Local configuration

The service owns a dedicated PostgreSQL database named `repair_request_db` and a dedicated login role named `repair_request_user`.

Follow [Database Configuration](docs/DATABASE.md) to create the database role and database.

Copy the tracked environment example:

```powershell
Copy-Item .env.example .env