@'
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

The default Repair Request Service base URL is:

`http://localhost:8081`

Change `baseUrl` if the service is running on another port.

Product Service must also be running and reachable from the Repair Request Service using its configured `PRODUCT_SERVICE_BASE_URL`.

The default Product Service base URL is:

`http://localhost:8082`

## Authentication setup

The Repair Request Service requires an Identity Service-issued JWT.

1. Log in through the Identity Service.
2. Obtain an access token containing the `userId` claim.
3. Set the `accessToken` environment variable to that token.
4. Keep the token local. Do not commit tokens or secrets.

The collection automatically sends:

`Authorization: Bearer {{accessToken}}`

The original Bearer token is forwarded by the Repair Request Service to Product Service for independent authentication and product ownership verification.

The `providerAccessToken` variable is optional. Populate it with a valid provider JWT to execute the provider authorization test, which should return HTTP 403.

## Product test data

Set the following environment variables before running the ownership verification requests:

| Variable | Value |
|---|---|
| `productId` | UUID of a product owned by the customer represented by `accessToken` |
| `unownedProductId` | UUID of a product owned by a different customer, or a UUID that does not exist |

The `productId` request should return HTTP 201.

The `unownedProductId` request should return HTTP 404. Product Service does not disclose whether a product is missing or belongs to another customer.

Do not use an arbitrary UUID for the successful ownership request. It must refer to a real product owned by the authenticated customer.

## Collection folders

### 00 - Health Checks

Checks the public Actuator health endpoint.

### 01 - Product Ownership Verification

Tests:

- Product owned by the authenticated customer: HTTP 201.
- Product not owned by the authenticated customer or unknown product: HTTP 404.

The automated integration tests additionally verify that failed ownership verification does not persist a repair request.

### 02 - Validation Errors

Tests rejection of a blank fault description.

Expected response: HTTP 400.

### 03 - Authentication and Authorization

Tests:

- Missing Bearer token: HTTP 401.
- Invalid Bearer token: HTTP 401.
- Authenticated provider: HTTP 403.
- Customer ID spoofing attempt: the persisted customer UUID must come from the authenticated JWT.

## Important security notes

The spoofing request deliberately includes an untrusted `customerId` field. The service must derive the persisted customer identity from the verified JWT `userId` claim.

Product ownership is verified by Product Service using the same original Bearer token.

JWT tokens, signing secrets, and real local environment files must never be stored in the collection or committed to the repository.
'@ | Set-Content -Path ".\postman\README.md" -Encoding utf8