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

`http://localhost:8080`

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

Change the service URLs if your local ports differ.

## Authentication

The Repair Request Service requires an Identity Service-issued JWT.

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

Repair Request Service accepts these UUIDs through the optional `attachmentDocumentIds` array.

It verifies document ownership, document type, and completed upload status before persistence.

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

### 01 - Product Ownership Verification

Tests successful and rejected product ownership verification.

### 02 - Validation Errors

Tests request validation, including blank fault descriptions.

### 03 - Authentication and Authorization

Tests missing tokens, invalid tokens, non-customer roles, and customer identity spoofing.

### 04 - Document Attachments

Tests document upload, repair request attachment references, duplicate IDs, missing documents, and unsupported document types.

## Security notes

- Never commit `.env`, real JWTs, passwords, signing keys, or storage credentials.
- Use synthetic test accounts and test documents.
- Never upload real customer documents into development test environments without authorization.
- Document Service remains responsible for file ownership, storage, and downloads.