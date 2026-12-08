# Repair Request Service Implementation Walkthrough

This guide explains how the FixForward Repair Request Service implementation works and how to run its checks on a Windows computer. It covers the K4.12-K4.22 work: RabbitMQ events, AI assessment status, customer history, tests, Postman, Docker, GitHub Actions, and pull request review. The short version is that a request is saved as pending, an AI result arrives through RabbitMQ, and matching is allowed only after a successful result.

## 1. The customer journey in plain words

1. A customer signs in through Identity Service and receives a signed access token.
2. The customer uploads optional repair pictures or videos to Document Service. Document Service returns document IDs.
3. The customer sends a repair request to Repair Request Service with a product ID, fault description, and optional document IDs.
4. Repair Request Service checks the customer token, confirms the customer owns the product, and checks that each document belongs to the customer and is a completed repair photo or video.
5. The service saves the repair request and publishes a `RepairRequestSubmitted` event to RabbitMQ.
6. AI Service consumes that event, performs its assessment, and sends back either AIRepairAssessmentCompleted or a terminal AIRepairAssessmentFailed.
7. A successful assessment changes the request to READY_FOR_MATCHING and stores a matching-readiness event in the database outbox in the same transaction. A terminal failure changes it to FAILED.
8. A provider can only be matched after the request is ready. The current readiness event carries request and assessment IDs only; matching also needs category, fault/skills, location, appointment time, and duration, whose sources and transport still need agreement.
9. The customer can list their requests or open one request from their own history.

## 2. What K4.12-K4.22 added

| Task | What it does | Main implementation location |
|---|---|---|
| K4.12 | Publishes `RepairRequestSubmitted` only after the request has been saved. | `event/RepairRequestEventPublisher.java`, `service/RepairRequestCreationService.java` |
| K4.13 | Receives a successful AI assessment event and marks the request ready. | `event/AIRepairAssessmentCompletedListener.java`, `service/RepairRequestAssessmentService.java` |
| K4.14 | Receives the terminal AI assessment failure event and records final failure. | AIRepairAssessmentFailedListener, RepairRequestAssessmentService |
| K4.15 | Keeps request statuses in sync with retry and failure handling. | `entity/RepairRequestStatus.java`, `service/RepairRequestAssessmentService.java` |
| K4.16 | Blocks any general status update from skipping the successful AI assessment step. | `entity/RepairRequest.java`, `entity/RepairRequestStatus.java` |
| K4.17 | Adds customer-owned request list and request detail endpoints. | `controller/RepairRequestController.java`, `service/RepairRequestService.java`, `repository/RepairRequestRepository.java` |
| K4.18 | Adds unit and database-backed integration coverage for assessment, matching, history, and ownership. | `src/test/java/` |
| K4.19 | Adds an importable Postman collection and environment for manual HTTP workflow checks. | `postman/` |
| K4.20 | Adds a container image, local Compose stack, and pull request build workflow. | `Dockerfile`, `compose.yaml`, `.github/workflows/ci.yml` |
| K4.21 | Documents the API, local commands, event workflow, and Postman steps. | `README.md`, `docs/API.md`, this guide, `postman/README.md` |
| K4.22 | Creates a pull request and requests a review. A human reviewer must still submit their review. | GitHub pull request page |

## 3. Status flow and the matching safety check

The statuses mean:

| Status | Plain meaning |
|---|---|
| `PENDING` | The request is saved and the AI assessment is not finished. |
| `RETRYING` | AI Service is retrying internally; intermediate retry updates are not sent as terminal failure events. |
| `READY_FOR_MATCHING` | AI Service reported success and the readiness event can be sent; matching waits until its required data sources are agreed and available. |
| `MATCHED` | A provider has been matched. |
| `FAILED` | The AI assessment failed permanently or ran out of attempts. |
| `CANCELLED` | The request was cancelled. |

Allowed workflow:

```text

PENDING or RETRYING --successful AI assessment--> READY_FOR_MATCHING --> MATCHED
PENDING or RETRYING --terminal AI failure--> FAILED
READY_FOR_MATCHING --> CANCELLED
```

The ordinary `transitionTo` method cannot move `PENDING` or `RETRYING` directly to `READY_FOR_MATCHING`. The assessment service has a dedicated successful-assessment method for that single step. This stops unrelated code from turning an unassessed request into a matching candidate. `MATCHED` is allowed only from `READY_FOR_MATCHING`.

## 4. Open the project in VS Code

1. Start Visual Studio Code.
2. Choose **File > Open Folder**.
3. Open `D:\Projects\FixForward\fixforward-repair-request-service`.
4. Choose **Terminal > New Terminal**. The commands below assume the terminal is PowerShell and its current folder is the repository root.
5. You can check the folder with:

```powershell
Get-Location
```

It should end with `fixforward-repair-request-service`.

## 5. Prepare local settings safely

The `.env` file holds local credentials and must not be committed. If it already exists, keep it and edit only the values you need. If it does not exist, create it from the example:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Set local values for:

- `DB_PASSWORD`: password for the repair request database container.
- `JWT_SECRET`: legacy HS256 compatibility key, Base64-encoded and at least 32 bytes after decoding. RS256 customer and machine tokens are verified through Identity JWKS.
- `PRODUCT_SERVICE_BASE_URL` and `DOCUMENT_SERVICE_BASE_URL`: addresses used when running the Java service directly on Windows.
- `IDENTITY_JWKS_URI`, `IDENTITY_CUSTOMER_ISSUER` (customer token issuer), `IDENTITY_ISSUER` (machine token issuer), `IDENTITY_CUSTOMER_AUDIENCE` (default `fixforward-api`), and `OAUTH2_AUDIENCE` (default `fixforward-internal-services`) for Identity RS256 verification.
- RABBITMQ_USERNAME and RABBITMQ_PASSWORD: use the dedicated local service account shown in .env.example. For a shared broker, ask the broker administrator to provide a separate account scoped to this service and its required queues/exchanges.

Do not paste real passwords, JWTs, or signing keys into this guide, the Postman collection, GitHub, or a source file.

## 6. Start PostgreSQL, RabbitMQ, and the service with Docker

The Compose file starts three containers: the service database, RabbitMQ, and Repair Request Service. It keeps separate local data volumes. It publishes on ports 5433, 5673, 15673, and 8081 so it can sit beside the shared FixForward PostgreSQL service.

In the VS Code PowerShell terminal, run these one at a time:

```powershell
docker compose up --build --detach
```

This builds the Java application image and starts all three containers. The first run may download base images and Maven dependencies.

```powershell
docker compose ps
```

Wait until PostgreSQL and RabbitMQ show as healthy and the Repair Request Service is running.

```powershell
Invoke-RestMethod http://localhost:8081/actuator/health
```

A healthy service returns JSON containing `"status":"UP"`.

To watch startup messages:

```powershell
docker compose logs --follow repair-request-service
```

Press **Ctrl+C** to stop following the log. This does not stop the containers.

To stop the local containers but keep the database and RabbitMQ data for next time:

```powershell
docker compose down
```

The Compose service reaches Product Service and Document Service through `host.docker.internal`. By default, those services are expected at host ports 8082 and 8080. Change `PRODUCT_SERVICE_DOCKER_URL` or `DOCUMENT_SERVICE_DOCKER_URL` in the local `.env` if your setup uses different ports.

Behind the scenes, the Dockerfile uses two stages. The first stage copies the Maven wrapper, project settings, and Java source, fixes Windows line endings in the wrapper, and builds the JAR. The second stage copies only that JAR into a smaller Java runtime image and runs it as a limited-permission user. This keeps build tools out of the final running container.

## 7. Run all automated checks

Docker Desktop must be running because integration tests use temporary PostgreSQL and RabbitMQ containers. In a PowerShell terminal at the project root, run:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean verify
```

What the command does:

1. `clean` removes only Maven's generated `target` folder.
2. `verify` compiles the service and its tests, runs the test suite, and packages the application.
3. Testcontainers starts temporary PostgreSQL and RabbitMQ containers for integration checks and removes them after the test run.

The success message is `BUILD SUCCESS`. The test summary should report zero failures and zero errors. The integration checks cover saving requests and events, database migrations, status transitions, customer history access, and rejection of cross-customer access.

## 8. Import and configure the Postman collection

### Import the files

1. Open Postman.
2. Click **Import**.
3. Select `postman/FixForward-Repair-Request-Service.postman_collection.json`.
4. Click **Import**.
5. Click **Import** again and select `postman/FixForward-Local.postman_environment.json`.
6. In the environment selector near the top right, choose **FixForward - Local**.

### Fill the local environment values

Open the environment editor and set:

| Variable | Value |
|---|---|
| `baseUrl` | `http://localhost:8081` when using the included Compose file |
| `documentServiceBaseUrl` | The local Document Service address, normally `http://localhost:8080` |
| `accessToken` | A customer access token from your local Identity Service |
| `productId` | A product UUID owned by that customer |
| `otherCustomerAccessToken` | Optional token for a second customer, used by the privacy check |
| `rabbitManagementBaseUrl` | `http://localhost:15673` when using the included Compose file |
| `rabbitUsername` and `rabbitPassword` | The local RabbitMQ credentials from your local settings |

Click **Save** in the environment editor. Keep access tokens and passwords in the environment's local/current values. Do not save them into the shared collection file.

## 9. Run the customer flow in Postman

First make sure Identity, Product, and Document Service are reachable. Product and document ownership checks call those services, so a successful repair request needs a real local test product owned by the customer in the token.

1. In the collection sidebar, open **00 - Health Checks** and click **Health Check**. Click **Send**. Expect HTTP 200.
2. Open **01 - Repair Request Creation** and click **Create Repair Request - Valid and Verify Customer Identity**. Click **Send**. Expect HTTP 201. The request intentionally includes a different `customerId` in its body; the test checks that the saved customer comes from the signed token. The test saves the response ID as `repairRequestId`.
3. Open **05 - Customer Repair Request History** and click **List My Repair Requests**. Click **Send**. Expect HTTP 200, a JSON array, and the new request in the list.
4. Click **Get My Repair Request**, then **Send**. Expect HTTP 200 and the same request ID.
5. If you configured a second customer's token, click **Another Customer Cannot Read This Request**, then **Send**. Expect HTTP 404. The service hides whether another customer's request exists.

Postman displays each assertion under the **Test Results** tab. The saved `repairRequestId` is reused by the later requests. If you create another request, the newest ID replaces the saved one.

## 10. Check the RabbitMQ assessment path locally

This step simulates an AI Service message against the local RabbitMQ broker only. Never point it at a shared production broker.

1. Make sure the customer create request has saved `repairRequestId`.
2. Set the three local broker variables described above.
3. In Postman, open **06 - Local AI Assessment Event Check**.
4. Click **Publish Successful Assessment Event to Local RabbitMQ**, then click **Send**. The request uses RabbitMQ local management API to publish the canonical AIRepairAssessmentCompleted v1 JSON envelope to fixforward.events with routing key ai.repair-assessment.completed.v1.
5. Expect HTTP 200 and `routed: true`. This means RabbitMQ delivered the event to the service's bound queue.
6. Click **Confirm Request Became Ready for Matching**, then **Send**. Expect `READY_FOR_MATCHING`. Event processing is asynchronous; wait briefly and send the confirmation request again if the first read happens too soon.

Both AI event routes feed the same durable queue. Invalid or repeatedly unprocessable messages are sent to its dead-letter queue. AI Service owns retries for its AI work. The repair service deduplicates incoming events by event ID. After success, it publishes the ID-only RepairRequestReadyForMatching event through a database outbox with RabbitMQ confirms and capped retries. Matching must wait for the missing matching-data sources and transport to be agreed.

## 11. API calls and example bodies

### Create a request

```http
POST http://localhost:8081/api/v1/repair-requests
Authorization: Bearer <customer-token>
Content-Type: application/json
```

```json
{
  "productId": "<uuid-of-product-owned-by-this-customer>",
  "faultDetails": {
    "faultDescription": "Washing machine is not draining",
    "errorCode": null,
    "additionalInformation": "There is a humming noise"
  },
  "attachmentDocumentIds": []
}
```

The service gets the customer ID from the verified token's `userId` claim. Do not send a customer ID as the source of identity.

### List the customer's requests

```http
GET http://localhost:8081/api/v1/repair-requests
Authorization: Bearer <customer-token>
```

Returns only the authenticated customer's requests, newest first.

### Read one request

```http
GET http://localhost:8081/api/v1/repair-requests/<repair-request-uuid>
Authorization: Bearer <customer-token>
```

An unknown ID and another customer's ID both return HTTP 404.

## 12. How GitHub Actions checks pull requests

The workflow is `.github/workflows/ci.yml`. GitHub automatically starts it when a pull request is opened or updated, and when a commit is pushed to `main`.

It checks out the code, installs Java 21, runs `./mvnw verify`, and builds the Docker image. It does not publish that image. Testcontainers starts temporary databases and RabbitMQ on the GitHub runner.

## 13. Pull request and review steps

The K4.22 pull request is the review package for this implementation. To check it in GitHub:

1. Open the repository page in a browser.
2. Click **Pull requests**.
3. Open the pull request titled for K4.12-K4.22.
4. Check the **Checks** tab for the CI result.
5. Check the **Files changed** tab for the service code and docs.
6. The requested reviewer opens **Review changes**, leaves comments or an approval, and clicks **Submit review**.

Opening a pull request and requesting Raja's review does not mean that Raja has reviewed or approved it. That last step can only be completed by Raja in GitHub.

## 14. Quick problem guide

| What you see | What to check |
|---|---|
| Docker says it cannot connect to the engine | Open Docker Desktop, wait for it to say the engine is running, then retry. |
| Compose says `DB_PASSWORD` or `JWT_SECRET` is missing | Open the existing local `.env` and fill in the local values; do not overwrite an existing `.env`. |
| Port is already in use | Check if another local app uses ports 5433, 5673, 15673, or 8081. Set the corresponding host-port variable in `.env` to a free port. |
| Health request cannot connect | Run `docker compose ps` and `docker compose logs --follow repair-request-service`. |
| Create request returns 401 or 403 | Get a fresh customer token and confirm it has the `userId` claim and CUSTOMER role. |
| Create request returns 404 | Check that `productId` belongs to the customer, and each attached document belongs to that customer. |
| Request stays `PENDING` | Confirm AI Service published a correctly routed assessment event and the event is in the service queue rather than the dead-letter queue. |
| Tests fail before starting containers | Start Docker Desktop, then rerun the Maven command. |

## 15. Files to know

| File or folder | Purpose |
|---|---|
| `src/main/java/com/fixforward/repairrequest/event/` | RabbitMQ event formats, listener methods, and publishing code. |
| `src/main/java/com/fixforward/repairrequest/entity/` | Database entities and allowed request statuses. |
| `src/main/java/com/fixforward/repairrequest/controller/` | HTTP routes, including customer history. |
| `src/main/java/com/fixforward/repairrequest/service/` | Product/document validation, persistence, and assessment status changes. |
| `src/main/java/com/fixforward/repairrequest/repository/` | Database read and write operations. |
| `src/test/java/` | Unit tests and PostgreSQL-backed integration tests. |
| `postman/` | Importable requests, local environment, and click-by-click Postman notes. |
| `Dockerfile` and `compose.yaml` | Container build and local PostgreSQL/RabbitMQ/service startup. |
| `.github/workflows/ci.yml` | Automatic build and test on pull requests. |
| `docs/API.md` and `docs/EVENTS.md` | API and RabbitMQ contracts. |