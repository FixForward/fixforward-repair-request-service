# FixForward Repair Request Service - Postman

## Files

- `FixForward-Repair-Request-Service.postman_collection.json`
- `FixForward-Local.postman_environment.json`

## Import

1. Open Postman.
2. Import the collection JSON.
3. Import the environment JSON.
4. Select the `FixForward - Local` environment.

## Local configuration

The default Repair Request Service URL is:

`http://localhost:8081`

The default Document Service URL is:

`http://localhost:8089`

The environment variables are:

| Variable | Purpose |
|---|---|
| `baseUrl` | Repair Request Service base URL |
| `documentServiceBaseUrl` | Document Service base URL |
| `accessToken` | Identity-issued customer JWT |
| `providerAccessToken` | Optional provider JWT for authorization tests |
| `productId` | UUID of a product owned by the authenticated customer |
| `unownedProductId` | UUID of an inaccessible or unknown product |
| `repairPhotoDocumentId` | ID returned by the repair photo upload |
| `repairVideoDocumentId` | ID returned by the repair video upload |
| `missingDocumentId` | Test UUID for missing-document rejection |
| `invoiceDocumentId` | ID returned by the invoice upload |
| `repairRequestId` | Saved by a successful create request; used by history checks |
| `otherCustomerAccessToken` | Optional token for another customer, used for the ownership check |
| `rabbitManagementBaseUrl` | Local RabbitMQ management URL, normally `http://localhost:15673` |
| `rabbitUsername` | Local RabbitMQ username for the event simulation |
| `rabbitPassword` | Local RabbitMQ password for the event simulation |

Change the service URLs if your local ports differ.

## Authentication

The Repair Request Service requires an Identity Service-issued JWT. Current Identity customer tokens use RS256 and the `fixforward-api` audience; the service verifies them through Identity JWKS using the configured customer issuer. Machine tokens use their separate issuer and `fixforward-internal-services` audience. Legacy HS256 customer tokens remain supported only for backward compatibility.

1. Log in through Identity Service.
2. Obtain a customer access token containing the `userId` claim.
3. Set `accessToken` in the Postman environment.
4. Keep the token local. Never commit it.

The collection uses:

`Authorization: Bearer {{accessToken}}`

The original Bearer token is forwarded unchanged to Product Service and Document Service.

## Product test data

Set:

| Variable | Required value |
|---|---|
| `productId` | A real product owned by the authenticated customer |
| `unownedProductId` | A product owned by another customer or an unknown UUID |

The successful product ownership request should return HTTP 201.

The inaccessible or unknown product request should return HTTP 404.

## Document attachment workflow

Supporting files must be uploaded to Document Service before repair request creation.

The supported attachment document types are:

- `REPAIR_PHOTO`
- `REPAIR_VIDEO`

Document Service validates and stores the uploaded file and returns its document UUID.

Repair Request Service accepts these UUIDs through the optional `attachmentDocumentIds` array. The `serviceLocation` field is mandatory even when no attachments are supplied.

It verifies document ownership, document type, and completed upload status before persistence. Every repair request must also include a `serviceLocation` object (`city`, `state`, optional `postalCode`, and two-character `country` code); the collection uses Hyderabad, Telangana, IN as its sample location.

Repair Request Service stores document UUID references only. File contents remain under Document Service ownership.

### Recommended execution sequence

Inside `04 - Document Attachments`:

1. `Upload Repair Photo`
2. `Upload Repair Video`
3. `Upload Invoice - Unsupported Attachment Test`
4. `Create Repair Request - With Photo and Video`
5. `Reject Duplicate Attachment IDs - Expect 400`
6. `Reject Missing Document - Expect 404`
7. `Reject Unsupported Attachment Type - Expect 400`

The upload requests save their returned UUIDs into the corresponding environment variables.

Use a valid supported image for the photo upload, a valid supported video for the video upload, and a valid PDF for the invoice upload.

Before running the successful repair request, make sure `productId` belongs to the customer represented by `accessToken`.

### Expected attachment results

| Scenario | Expected result |
|---|---|
| Completed repair photo and video | HTTP 201 |
| Duplicate document UUID | HTTP 400 |
| Missing document UUID | HTTP 404 |
| Invoice attached as repair evidence | HTTP 400 |
| Attachment upload not completed | HTTP 409 |

An omitted or empty attachment list remains supported.

The automated test suite additionally covers cross-customer documents, invalid metadata, token forwarding, and downstream service failures.

## Existing collection folders

### 00 - Health Checks

Tests the public Actuator health endpoint.

### 01 - Repair Request Creation

Creates a request with a valid customer token. The test verifies that the customer identity returned by the service comes from the token even when a different `customerId` is included in the body.

### 02 - Validation Errors

Tests request validation, including blank fault descriptions.

### 03 - Future API Tests

Reserved for later API checks.

### 04 - Document Attachments

Tests document upload, repair request attachment references, duplicate IDs, missing documents, and unsupported document types.

### 05 - Customer Repair Request History

Tests customer history, request detail, and isolation from another customer's request.

### 06 - Synthetic local assessment-event contract check

Publishes a minimal synthetic completion-event fixture through the local RabbitMQ management API, carrying the schema-v2 matching fields needed by the Repair Request consumer. It is not a complete AI assessment DTO and does not exercise AI Service, prove a live AI assessment, or substitute for the end-to-end workflow.

## Full request and assessment walkthrough

1. Start Identity, Product, and Document Service for local development. The repair service `compose.yaml` starts PostgreSQL, RabbitMQ, and Repair Request Service; the other application services remain separate.
2. Log in as a test customer. Put the JWT in `accessToken` and a product owned by that customer in `productId`.
3. In `00 - Health Checks`, run `Health Check`; expect HTTP 200.
4. In `01 - Repair Request Creation`, run `Create Repair Request - Valid and Verify Customer Identity`. It sends a deliberately different body `customerId`; the test confirms that saved customer identity still matches the JWT. The request ID is saved into `repairRequestId`.
5. In `05 - Customer Repair Request History`, run `List My Repair Requests` and then `Get My Repair Request`. Both should return HTTP 200 and include the saved request.
6. If a second test customer is available, put that customer's token in `otherCustomerAccessToken` and run `Another Customer Cannot Read This Request`. It should return HTTP 404.
7. For the local assessment path, set `rabbitManagementBaseUrl`, `rabbitUsername`, and `rabbitPassword` to the local broker values. Run `Publish Successful Assessment Event to Local RabbitMQ`, then `Confirm Request Became Ready for Matching`. If RabbitMQ has not processed the event yet, wait briefly and rerun the confirmation request.

The RabbitMQ event simulation is for a local test broker only. It publishes the `repairRequestId` saved by the create request and uses the current embedded assessment schema version identifier (`2`) and the minimum matching fields (`faultCategory` and non-empty `requiredSkills`) required by the Repair Request consumer. The outer event envelope remains schema version 1. This is a synthetic consumer contract test, not evidence of a live AI Service assessment. The service consumes the event asynchronously, so the status change can take a short moment to appear.

## Start the local stack

From PowerShell in the repository root, create `.env` only if it does not already exist, set local-only database and JWT values, and start the stack:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
docker compose up --build --detach
docker compose ps
Invoke-RestMethod http://localhost:8081/actuator/health
```

Keep real tokens and passwords in the Postman environment or local `.env`; never save them into the collection or commit them.

## Security notes

- Never commit `.env`, real JWTs, passwords, signing keys, or storage credentials.
- Use synthetic test accounts and test documents.
- Never upload real customer documents into development test environments without authorization.
- Document Service remains responsible for file ownership, storage, and downloads.
