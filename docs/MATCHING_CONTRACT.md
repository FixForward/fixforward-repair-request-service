# Internal Matching Snapshot Contract

This contract supports Matching Service R3.4 and is restricted to trusted service identities.

## Endpoint
`GET /internal/v1/repair-requests/{repairRequestId}/matching-snapshot`

Required OAuth2 scope: `matching.read`. This endpoint is not a customer-facing API and must not accept an arbitrary caller-supplied customer ID.

## Readiness rules
- Return 200 only when the persisted repair request status is exactly `READY_FOR_MATCHING`.
- Return 404 when the repair request does not exist.
- Return 409 for PENDING, RETRYING, FAILED or any other non-ready state.
- The assessment ID must correspond to the successful assessment that moved this request to READY_FOR_MATCHING.
- The endpoint must read committed state and must not mutate the request.

## Response schema v2
```json
{
  "repairRequestId":"uuid",
  "status":"READY_FOR_MATCHING",
  "assessmentId":"uuid",
  "productId":"uuid",
  "productCategoryId":"uuid",
  "faultCategory":"string",
  "requiredSkills":["string"],
  "serviceLocation":{"city":"string","state":"string","postalCode":"string","country":"IN"},
  "requestedAppointmentStart":"2035-06-01T10:00:00Z",
  "requestedAppointmentEnd":"2035-06-01T12:00:00Z",
  "snapshotVersion":2
}
```

Repair Request owns request status, fault description and the service location explicitly captured for the request. Product Service owns product category. The implementation must resolve product category through the existing authorised Product Service integration; it must not derive it from free text. AI output may populate fault category/required skills only after validation against repair assessment schema version 2 and persistence as part of the completed assessment. The outer AI RabbitMQ event envelope remains schema version 1; its embedded `assessmentSchemaVersion` must be `2` before this service transitions a request to `READY_FOR_MATCHING`. Legacy schema-v1 assessments do not contain authoritative matching facts and must not enter matching. Missing category, location or assessment data returns 409 with a stable error code such as `MATCHING_SNAPSHOT_INCOMPLETE`; Matching Service must fail closed.

## Compatibility
The requested appointment interval is authoritative and must be present for new requests. Existing requests created before V7 have a null interval and cannot provide a complete v2 matching snapshot. The existing `RepairRequestReadyForMatching` v1 RabbitMQ event remains unchanged and acts only as a trigger; matching API snapshot versioning carries the contract change.
