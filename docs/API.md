# Repair Request Service API

## 1. Create Repair Request

Creates a repair request and its associated fault details for the authenticated customer.

Before persistence, the service verifies that the authenticated customer owns or can access the referenced product through Product Service.

### Endpoint

POST `/api/v1/repair-requests`

### Authentication

Authentication is required.

The client must provide an Identity Service-issued JWT in the Authorization header.

```http
Authorization: Bearer <access-token>
Content-Type: application/json
```

The Repair Request Service:

- Validates the JWT signature using HS256.
- Validates token expiration.
- Requires the `ROLE_CUSTOMER` authority.
- Extracts the customer UUID from the verified `userId` claim.
- Uses that UUID as the persisted `customer_id`.

The API Gateway forwards the original Bearer token unchanged according to the agreed authentication propagation contract.

The customer identity must never be supplied or controlled by the request body.

### Request Body

```json
{
  "productId": "660e8400-e29b-41d4-a716-446655440000",
  "faultDetails": {
    "faultDescription": "Washing machine is not draining",
    "errorCode": null,
    "additionalInformation": "Machine makes a humming noise"
  }
}
```

### Request Fields

| Field | Type | Required | Description |
|---|---|---|---|
| productId | UUID | Yes | Product reference |
| faultDetails | Object | Yes | Fault information |
| faultDetails.faultDescription | String | Yes | Description of the fault |
| faultDetails.errorCode | String | No | Error code, maximum 100 characters |
| faultDetails.additionalInformation | String | No | Additional fault information |

### Request validation

- productId and faultDetails are required.
- faultDetails.faultDescription must contain at least one non-whitespace character.
- faultDetails.errorCode is optional and may contain at most 100 characters.
- attachmentDocumentIds is optional; when provided, every ID must be present only once.
- Each attachment must be an accessible, fully uploaded REPAIR_PHOTO or REPAIR_VIDEO document. The service verifies this with Document Service before saving the repair request.
- Invalid request fields return HTTP 400 with a fieldErrors object. Invalid attachment ownership or document state is rejected before persistence.

`customerId` is not accepted as an input field. It is derived from the authenticated JWT.

## 2. Product Ownership Verification

The Repair Request Service must not trust a product UUID merely because it was supplied in the request body.

Before saving a repair request, it calls the Product Service endpoint:

```http
GET /api/products/{productId}
Authorization: Bearer <original-access-token>
```

### Product Service contract

| Property | Contract |
|---|---|
| Method | GET |
| Endpoint | `/api/products/{productId}` |
| Authentication | JWT Bearer token |
| Token propagation | Original caller token forwarded unchanged |
| Successful response | HTTP 200 with Product response containing `id` |
| Missing or non-owned product | HTTP 404 |

Product Service independently validates the JWT and obtains the authenticated customer UUID from its `userId` claim.

Product Service checks the product using the authenticated customer identity and requested product UUID. It returns the product only when it is accessible to that customer.

A missing product and a product owned by another customer are represented by the same not-found response. The Repair Request Service does not disclose whether another customer's product exists.

### Persistence ordering

The service follows this sequence:

1. Authenticate the caller and require the CUSTOMER role.
2. Extract the customer UUID from the verified JWT.
3. Validate the repair request body.
4. Call Product Service with the requested product UUID.
5. Forward the original Bearer token unchanged.
6. Confirm that Product Service returned the requested product ID.
7. Persist the repair request and associated fault details.

If ownership verification fails, the repair request is not persisted.

The Product Service HTTP call is completed before the persistence service starts its database transaction.

### Product Service configuration

The Product Service base URL is configured using:

```properties
PRODUCT_SERVICE_BASE_URL=http://localhost:8082
```

The application property is:

```properties
fixforward.product-service.base-url=${PRODUCT_SERVICE_BASE_URL:http://localhost:8082}
```

The Product Service and Repair Request Service must use the agreed shared Base64-encoded HS256 JWT secret so that the original token can be independently verified by both services.

## 3. Successful Response

HTTP `201 Created`

```json
{
  "id": "770e8400-e29b-41d4-a716-446655440000",
  "customerId": "550e8400-e29b-41d4-a716-446655440000",
  "productId": "660e8400-e29b-41d4-a716-446655440000",
  "status": "PENDING",
  "faultDetails": {
    "id": "880e8400-e29b-41d4-a716-446655440000",
    "faultDescription": "Washing machine is not draining",
    "errorCode": null,
    "additionalInformation": "Machine makes a humming noise"
  },
  "createdAt": "2026-12-04T13:30:00",
  "updatedAt": "2026-12-04T13:30:00"
}
```

The response's `customerId` represents the authenticated customer, not a client-supplied value.

The response is returned only after Product Service confirms that the product is accessible to the authenticated customer and the repair request has been persisted.

### Status lifecycle

New requests start in PENDING while mandatory AI assessment is pending. Status is included in the creation response. Only backend workflow code may change it; clients cannot set status in the request body.

| Status | Meaning |
|---|---|
| PENDING | Awaiting the mandatory assessment or a new processing attempt |
| RETRYING | An assessment retry is scheduled or running |
| READY_FOR_MATCHING | Assessment succeeded; the request may enter provider matching |
| MATCHED | Matching selected providers |
| FAILED | Assessment could not be completed under the retry policy |
| CANCELLED | Request was cancelled before matching completed |

Allowed transitions are PENDING to RETRYING, READY_FOR_MATCHING, FAILED, or CANCELLED; RETRYING to PENDING, READY_FOR_MATCHING, FAILED, or CANCELLED; and READY_FOR_MATCHING to MATCHED or CANCELLED. MATCHED, FAILED, and CANCELLED are terminal. Repeating the current status is idempotent.

## 4. Error Responses

### 400 Bad Request

Returned when request validation fails or the request body contains malformed values.

Example:

```json
{
  "timestamp": "2026-12-04T13:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "fieldErrors": {
    "faultDetails.faultDescription": "must not be blank"
  }
}
```

### 401 Unauthorized

Returned when:

- Authentication is missing.
- The JWT is invalid.
- The JWT signature cannot be verified.
- The JWT has expired.
- The authenticated JWT does not contain a valid `userId` UUID.

### 403 Forbidden

Returned when the authenticated identity does not have the required CUSTOMER role.

### 404 Not Found

Returned when Product Service reports that the requested product is not found or is not accessible to the authenticated customer.

The response intentionally does not disclose whether a product belongs to another customer.

### 502 Bad Gateway

Returned when Product Service rejects the downstream request with an unexpected client error, or returns an invalid or unexpected response.

### 503 Service Unavailable

Returned when Product Service is unavailable, returns a server error, or cannot be reached within the configured connection/read timeout.

A failed downstream ownership check never creates a repair request.

## 5. Authentication and Identity Contract

The Identity Service issues JWTs containing:

| Claim | Description |
|---|---|
| sub | Authenticated user's email |
| userId | Persisted Identity User UUID |
| roles | User authorities, such as `ROLE_CUSTOMER` |
| iat | Token issuance timestamp |
| exp | Token expiration timestamp |

The JWT is signed using HS256.

The agreed authentication propagation flow is:

1. Identity Service issues the signed JWT.
2. API Gateway validates the JWT and forwards the original Bearer token.
3. Repair Request Service independently verifies the JWT signature and expiration.
4. Repair Request Service checks the CUSTOMER role.
5. Repair Request Service extracts the verified `userId`.
6. Repair Request Service forwards the same Bearer token to Product Service.
7. Product Service independently verifies the token and checks product ownership using `userId`.
8. Repair Request Service persists the repair request only after successful ownership verification.

The same configured Base64-encoded `JWT_SECRET` is used for HS256 verification by participating services under the agreed J2.9 contract.

## 6. Current Implementation Boundaries

- Repair Request Service owns its database and persistence.
- RepairRequest and FaultDetails are persisted transactionally.
- Customer identity is derived from authenticated JWT claims.
- Product ownership is verified through the Product Service API.
- Product identifiers remain external UUID references.
- No cross-service database access or cross-service foreign keys are introduced.
- Optional repair-photo and repair-video attachments are supported through Document Service.
- RabbitMQ publishing and mandatory AI assessment are not included yet.

## 7. Technology

- Java 21
- Spring Boot 4.2.0
- Spring MVC
- Spring Security
- OAuth2 Resource Server
- JWT / HS256
- Spring RestClient
- Spring Data JPA
- PostgreSQL
- Flyway
- Bean Validation
- PostgreSQL Testcontainers

