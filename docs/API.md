
# Repair Request Service API

## 1. Create Repair Request

Creates a repair request and its associated fault details.

### Endpoint

POST `/api/v1/repair-requests`

### Request Headers

`Content-Type: application/json`

### Request Body

```json
{
  "customerId": "550e8400-e29b-41d4-a716-446655440000",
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
| customerId | UUID | Yes | Customer reference |
| productId | UUID | Yes | Product reference |
| faultDetails | Object | Yes | Fault information |
| faultDetails.faultDescription | String | Yes | Description of the fault |
| faultDetails.errorCode | String | No | Error code, maximum 100 characters |
| faultDetails.additionalInformation | String | No | Additional fault information |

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

### Validation Error Response

HTTP `400 Bad Request`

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

Malformed JSON or invalid UUID values also produce HTTP 400.

## 2. Current Implementation Boundaries

- RepairRequest and FaultDetails are persisted transactionally.
- Customer and Product identifiers are stored as external UUID references.
- Customer authentication is not yet implemented.
- Customer identity must eventually be derived from the authenticated principal rather than trusted from the request body.
- Product ownership verification is assigned to a subsequent task.
- Document attachments are not included yet.
- RabbitMQ publishing and mandatory AI assessment are not included yet.

## 3. Technology

- Java 21
- Spring Boot 4.2.0
- Spring MVC
- Spring Data JPA
- PostgreSQL
- Flyway
- Bean Validation
- PostgreSQL Testcontainers
