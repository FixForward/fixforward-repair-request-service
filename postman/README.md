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

The default base URL is:

`http://localhost:8081`

Change `baseUrl` if the service is running on another port.

## Authentication setup

The Repair Request Service requires an Identity Service-issued JWT.

1. Log in through the Identity Service.
2. Obtain the newly issued access token containing the `userId` claim.
3. Set the `accessToken` environment variable to that token.
4. Keep the token local. Do not commit tokens or secrets.

The collection automatically sends:

`Authorization: Bearer {{accessToken}}`

The `providerAccessToken` variable is optional. Populate it with a valid provider JWT to execute the provider authorization test, which should return HTTP 403.

## Collection folders

### 00 - Health Checks

Checks the public Actuator health endpoint.

### 01 - Repair Request Creation

Creates a repair request for the authenticated customer.

The request body contains:
- productId
- faultDetails

It does not require customerId.

### 02 - Validation Errors

Tests rejection of a blank fault description.

Expected response: HTTP 400.

### 03 - Authentication and Authorization

Tests:
- Missing Bearer token: HTTP 401.
- Invalid Bearer token: HTTP 401.
- Authenticated provider: HTTP 403.
- Customer ID spoofing attempt: authenticated customer's UUID must be persisted.

## Important security note

The spoofing request deliberately includes an untrusted `customerId` field. The service must derive the persisted customer identity from the verified JWT `userId` claim.

JWT tokens and signing secrets must never be stored in the collection or committed to the repository.