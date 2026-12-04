# FixForward Repair Request Service

Repair request management microservice for FixForward. It owns repair request creation, fault details, customer request history, request status, and the mandatory AI assessment workflow.

## Current implementation

The Repair Request Service currently includes:

- Java 21 and Spring Boot 4.2.0.
- Maven Wrapper.
- Spring MVC and Spring Boot Actuator health/info endpoints.
- Spring Data JPA with PostgreSQL.
- Flyway-managed database migrations.
- PostgreSQL Testcontainers integration tests.
- JWT authentication using HS256.
- Customer identity derivation from the verified JWT `userId` claim.
- Customer-role authorization for repair request creation.
- Product ownership verification through the Product Service API.
- Original Bearer token propagation to Product Service.
- Document metadata verification through the Document Service API.
- Original Bearer token propagation to Document Service.
- Optional repair-photo and repair-video attachments.
- Persistence of external document UUID references without storing file binaries.
- Prevention of repair request persistence when Product Service or Document Service verification fails.
- Persisted request lifecycle statuses with enforced transition rules.
- RabbitMQ connection and reliable publisher configuration, with JSON message conversion.

The Repair Request Service owns its database. Product, customer, and document identifiers remain external UUID references. The service does not access another service's database or introduce cross-service foreign keys.

The RabbitMQ connection and publisher are configured. Publishing the specific repair request event and finalizing shared exchanges, queues, and payload contracts remain in their assigned tasks.

## Service responsibilities

The Repair Request Service owns:

- Repair request records.
- Fault details associated with repair requests.
- Customer repair request history.
- Repair request status and lifecycle.
- References to documents attached to repair requests.
- Repair request events and AI assessment orchestration in their assigned implementation tasks.

The Product Service owns product information and product ownership.

The Document Service owns:

- File upload and validation.
- Document metadata and upload status.
- Private object storage.
- Document retrieval and download.
- Document ownership authorization.

The Repair Request Service stores only document UUID references. It does not receive or persist attachment file contents.

## Attachment workflow

A customer must upload supporting files to Document Service before submitting a repair request with attachment references.

1. The customer uploads a file directly to Document Service using `POST /api/v1/documents`.
2. Document Service derives the document owner from the authenticated JWT `userId` claim.
3. Document Service validates the file, stores it in private object storage, and persists its metadata.
4. The customer receives the document UUID after successful upload.
5. The customer submits a repair request with the UUIDs in the optional `attachmentDocumentIds` array.
6. Repair Request Service first verifies product ownership through Product Service.
7. Repair Request Service verifies every attachment through the owner-scoped Document Service endpoint `GET /api/v1/documents/{documentId}`.
8. Only `REPAIR_PHOTO` and `REPAIR_VIDEO` documents with `COMPLETED` upload status are accepted.
9. Repair Request Service persists the repair request and its document UUID references only after all required checks succeed.

The original caller Bearer token is forwarded unchanged to both downstream services.

The attachment list is optional. Existing repair request creation without attachments remains supported.

See [API Documentation](docs/API.md) for request and response examples, validation rules, and downstream error handling.

## Database ownership

The Repair Request Service owns a dedicated PostgreSQL database named `repair_request_db` and a dedicated login role named `repair_request_user`.

Follow [Database Configuration](docs/DATABASE.md) to create the database role and database.

Flyway manages the database schema:

| Migration | Responsibility |
|---|---|
| V1 | Initial repair request and fault details schema |
| V2 | Additional repair request database constraints and indexes |
| V3 | Repair request attachment UUID reference table |

The `repair_request_attachments` table references `repair_requests` through a local foreign key. It deliberately does not have a foreign key to Document Service data.

Hibernate validates the schema. Flyway remains the schema owner.

## Prerequisites

- Java Development Kit 21.
- Docker Desktop with a running Docker Engine for PostgreSQL Testcontainers tests.
- PostgreSQL for local application execution.
- Product Service running and reachable for repair request creation.
- Document Service running and reachable when attachments are submitted.
- A shared Base64-encoded JWT secret configured consistently across participating services.
- A reachable RabbitMQ broker for local event publishing.
- Network access for the first Maven Wrapper run.

## RabbitMQ configuration

The service reads RabbitMQ host, port, username, and password from `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`. The tracked `.env.example` uses the local RabbitMQ defaults. For local development, start a broker with Docker:

```powershell
docker run --rm --detach --name fixforward-rabbitmq -p 5672:5672 rabbitmq:4-management
```

The publisher uses correlated broker confirms, returned-message handling, mandatory routing, and JSON conversion. Event exchange, queue, routing-key, and payload definitions are introduced with the shared event contract and the event publication task.

## Local configuration

Copy the tracked environment example:

```powershell
Copy-Item .env.example .env
