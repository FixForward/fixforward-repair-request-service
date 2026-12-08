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
- JWT authentication using Identity RS256/JWKS for customer and machine tokens, with HS256 retained only for legacy customer-token compatibility.
- Customer identity derivation from the verified JWT `userId` claim.
- Customer-role authorization for repair request creation.
- Customer-scoped repair request history and detail APIs, ordered newest first.
- Prevention of matching until the successful AI assessment completion event marks a request `READY_FOR_MATCHING`.
- Product ownership verification through the Product Service API.
- Original Bearer token propagation to Product Service.
- Document metadata verification through the Document Service API.
- Original Bearer token propagation to Document Service.
- Optional repair-photo and repair-video attachments.
- Persistence of external document UUID references without storing file binaries.
- Prevention of repair request persistence when Product Service or Document Service verification fails.
- Persisted request lifecycle statuses with enforced transition rules.
- Customer-scoped history list and detail APIs, with ownership checked against the verified JWT.
- A successful AI assessment is required before a request can enter READY_FOR_MATCHING; actual matching also depends on the still-pending field sources documented in docs/EVENTS.md.
- RabbitMQ connection settings, a durable topic exchange, JSON message conversion, and `RepairRequestSubmitted` v1 publishing after request persistence.
- One durable consumer queue for canonical AI completion and terminal-failure events. Successful completion advances eligible requests to READY_FOR_MATCHING; terminal failure advances them to FAILED.
- Database-backed inbox deduplication for AI event deliveries.
- A transactional outbox publisher for the matching-readiness event after a request becomes ready.
- An ID-only readiness event followed by an authenticated internal matching snapshot that supplies authoritative matching facts and the persisted customer owner ID.

The Repair Request Service owns its database. Product, customer, and document identifiers remain external UUID references. The service does not access another service's database or introduce cross-service foreign keys.

The service declares the shared events exchange, publishes RepairRequestSubmitted, and consumes AI completion and terminal-failure events from its own durable queue. When a request becomes ready, a database outbox publishes RepairRequestReadyForMatching. See Event Contract (docs/EVENTS.md) for routes, delivery behavior, and the matching-data limitation. AI Service owns its retry/backoff policy.

## Matching snapshot contract

`GET /internal/v1/repair-requests/{repairRequestId}/matching-snapshot` is restricted to the `matching.read` scope. It returns `customerId` from the persisted repair request alongside the authoritative matching facts. The RabbitMQ readiness event remains unchanged and does not carry customer ownership. Matching Service must persist the snapshot owner with its result and enforce customer access using the verified Identity JWT `userId` claim. The owner ID is not accepted from a public request parameter or inferred from a repair-request UUID.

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

## Tests and local API walkthrough

Run the unit and integration test suite from the repository root:

```powershell
.\mvnw.cmd --batch-mode verify
```

Integration tests use Testcontainers and therefore need Docker Desktop running. Import the collection and environment from `postman/` into Postman, select `FixForward - Local`, and set the test customer's `accessToken` and owned `productId`. See `postman/README.md` for the click-by-click request order and the optional local RabbitMQ assessment-event simulation.

For a plain-language explanation of how the implementation works and how to run the local workflow, see [Implementation Walkthrough](docs/IMPLEMENTATION_WALKTHROUGH.md).

## Docker and GitHub Actions

The service includes a multi-stage `Dockerfile`, a local `compose.yaml`, and a GitHub Actions workflow at `.github/workflows/ci.yml`. The compose stack starts this service with its own PostgreSQL database and RabbitMQ. Product Service and Document Service remain separate dependencies and must be running on the host for request-creation checks.

If you do not already have a `.env`, copy `.env.example` and set a local database password, a local RabbitMQ password, and a Base64-encoded JWT secret of at least 32 bytes. The example uses a dedicated repair_request_service broker username instead of RabbitMQ guest. Then start the stack:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
docker compose up --build --detach
docker compose ps
Invoke-RestMethod http://localhost:8081/actuator/health
```

The Postman environment uses `http://localhost:8081` for this compose setup and the RabbitMQ management page at `http://localhost:15673`. The compose stack publishes its own PostgreSQL and RabbitMQ on ports 5433, 5673, and 15673 to avoid colliding with the shared FixForward infrastructure. Docker Compose uses `host.docker.internal` to reach Product Service on port 8082 and Document Service on port 8080; adjust `PRODUCT_SERVICE_DOCKER_URL` or `DOCUMENT_SERVICE_DOCKER_URL` if your ports differ. Stop the services while keeping their local data with `docker compose down`.

GitHub Actions runs the full Maven verification and builds the Docker image for every pull request and for pushes to `main`. The workflow does not publish an image.

## Database ownership

The Repair Request Service owns a dedicated PostgreSQL database named `repair_request_db` and a dedicated login role named `repair_request_user`.

The local `compose.yaml` creates its own repair request database and database user. For a separately managed PostgreSQL server, set the database URL, username, and password in `.env` using the names shown in `.env.example`.

Flyway manages the database schema:

| Migration | Responsibility |
|---|---|
| V1 | Initial repair request and fault details schema |
| V2 | Additional repair request database constraints and indexes |
| V3 | Repair request attachment UUID reference table |
| V4 | Repair request status lifecycle |
| V5 | AI event deduplication inbox and matching readiness outbox |

The `repair_request_attachments` table references `repair_requests` through a local foreign key. It deliberately does not have a foreign key to Document Service data.

Hibernate validates the schema. Flyway remains the schema owner.

## Prerequisites

- Java Development Kit 21.
- Docker Desktop with a running Docker Engine for PostgreSQL Testcontainers tests.
- PostgreSQL for local application execution.
- Product Service running and reachable for repair request creation.
- Document Service running and reachable when attachments are submitted.
- Identity JWKS URL, separate customer/machine issuers, customer audience (`fixforward-api`), and machine audience (`fixforward-internal-services`) configured for RS256 validation.
- A shared Base64-encoded JWT secret is required only for legacy HS256 customer-token compatibility.
- A reachable RabbitMQ broker for local event publishing.
- Network access for the first Maven Wrapper run.

## RabbitMQ configuration

The service reads RabbitMQ host, port, username, and password from `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`. Local Compose creates a dedicated repair_request_service account so the container does not try to use RabbitMQ guest from another container. For shared environments, have the broker administrator provide a unique service account with only the permissions this service needs.

```powershell
docker compose up --detach rabbitmq
```

The service enables correlated publisher confirms, returned-message reporting, and mandatory routing. The JSON event is published after the repair request transaction commits. Queues and bindings belong to the receiving service, which should declare and bind its queue to the agreed event exchange and routing key.

If this machine already has a RabbitMQ data volume from an older setup, RabbitMQ keeps the user that was created when that volume was first initialized. Changing the username in .env does not create a new user in that existing volume. To keep the saved broker data, open the RabbitMQ management page, sign in with the current broker account, and add the repair_request_service user under Admin > Users, then grant it permission on the local default virtual host (/). For a brand-new local broker, Compose creates the account from .env automatically. Do not delete the volume unless you intend to remove its local RabbitMQ data.

## Local configuration

If you do not already have a local `.env` file, create one from the tracked example. Then edit the local values:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env