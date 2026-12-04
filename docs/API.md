
# Repair Request Service API

## 1. Create Repair Request

Creates a repair request and its associated fault details for the authenticated customer.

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

`customerId` is not accepted as an input field. It is derived from the authenticated JWT.

### Successful Response

HTTP `201 Created`

```json
{
  "id": "770e8400-e29b-41d4-a716-446655440000",
  "customerId": "550e8400-e29b-41d4-a716-446655440000",
  "productId": "660e8400-e29b-41d4-a716-446655440000",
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

## 2. Error Responses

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

## 3. Authentication and Identity Contract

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
5. The controller extracts the verified `userId`.
6. The service persists that UUID as `repair_requests.customer_id`.

The same configured Base64-encoded `JWT_SECRET` is used for HS256 verification by the participating services under the agreed J2.9 contract.

## 4. Current Implementation Boundaries

- Repair Request Service owns its database and persistence.
- RepairRequest and FaultDetails are persisted transactionally.
- Customer identity is derived from authenticated JWT claims.
- Product identifiers remain external UUID references.
- Product ownership verification belongs to a subsequent task.
- Document attachments are not included yet.
- RabbitMQ publishing and mandatory AI assessment are not included yet.
- No cross-service database access or cross-service foreign keys are introduced.

## 5. Technology

- Java 21
- Spring Boot 4.2.0
- Spring MVC
- Spring Security
- OAuth2 Resource Server
- JWT / HS256
- Spring Data JPA
- PostgreSQL
- Flyway
- Bean Validation
- PostgreSQL Testcontainers
