# RabbitMQ Events

## `RepairRequestSubmitted` v1

The Repair Request Service publishes this event after it has persisted a new repair request. Product ownership and any document attachment checks have already succeeded. The event is sent only after the database transaction commits.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `repair-request.submitted.v1` |
| Content type | `application/json` |
| Event type | `RepairRequestSubmitted` |
| Schema version | `1` |

Payload fields include a unique `eventId`, event type/version/time, repair request/customer/product IDs, initial status, attachment document IDs, and fault details. The `eventId` lets consumers deduplicate deliveries. The payload contains identifiers and request data only; it does not include document binaries or authentication tokens.

The exchange is declared by this service. Downstream services declare their own durable queues and bindings using the shared integration topology. Publisher confirms and mandatory routing are enabled in application configuration; retry/outbox handling is a separate follow-up task.

## AI repair-assessment events — J2.5–J2.7 shared contract

The following contract is jointly agreed by Kashyap and Raja. It supersedes the earlier per-event queue names, routing keys, flat payload examples and `eventType` envelope used in this document. The canonical, complete specification is maintained in the Infrastructure repository at [RabbitMQ Event Contract — J2.5–J2.7](https://github.com/FixForward/fixforward-infrastructure/blob/main/docs/architecture/rabbitmq-event-contracts.md).

### Shared topology

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Consumer queue | `fixforward.repair-request-service.ai-assessment` (durable) |
| Completion routing key | `ai.repair-assessment.completed.v1` |
| Terminal failure routing key | `ai.repair-assessment.failed.v1` |
| Dead-letter exchange | `fixforward.events.dlx` (durable direct) |
| Dead-letter queue | `fixforward.repair-request-service.ai-assessment.dlq` (durable) |
| DLQ routing key | `repair-request-service.ai-assessment.dead` |

The Repair Request Service owns its consumer queue, bindings, dead-letter association, retry policy and DLQ. The AI Service declares/uses the main topic exchange only. Both event routes bind to the same consumer queue.

### Event names and envelope

- `AIRepairAssessmentCompleted`
- `AIRepairAssessmentFailed`

The common JSON envelope is `eventId` (UUID), `eventName`, `schemaVersion` (integer, currently 1), `occurredAt` (ISO-8601), `producer` (exactly `fixforward-ai-service`), `correlationId` (the `repairRequestId`), and nested `data`. The envelope `schemaVersion` versions the RabbitMQ event contract; it is independent of the embedded `assessmentSchemaVersion`.

### Completion data

- `repairRequestId` (UUID)
- `aiTaskId` (UUID)
- `assessmentId` (UUID)
- `assessmentSchemaVersion` (string; exactly `"2"` for matching readiness)
- `assessment` (persisted validated assessment object matching schema v2). It includes `faultCategory` and `requiredSkills`, which are the structured matching hints consumed by Repair Request Service.

Repair Request Service rejects schema-v1 assessments before moving a request to `READY_FOR_MATCHING`. Schema v1 may remain readable as historical AI data, but it is not valid input for matching readiness. Schema v2 requires a non-empty `faultCategory` and `requiredSkills` as validated by AI Service.

### Terminal failure data

- `repairRequestId` (UUID)
- `aiTaskId` (UUID)
- `failureCode` (sanitised stable code)
- `failureStage`: `PROVIDER_CALL`, `STRUCTURED_OUTPUT`, or `ASSESSMENT_VALIDATION`
- `attemptCount` and `maxAttempts` (integers)
- `terminal` (always `true`)
- `retryExhaustedAt` (ISO-8601 timestamp, equal to persisted `failedAt`)

### Lifecycle and delivery

- `RETRYING` is intermediate and emits no terminal failure event.
- `COMPLETED` emits the completion event after persistence.
- `FAILED` emits the failure event only after attempts are exhausted and the terminal state is persisted.
- AI Service persists the terminal outcome and outbox event in the same transaction, then publishes persistent JSON with publisher confirms and capped retry for unpublished outbox records.
- Delivery is at-least-once. Repair Request Service deduplicates by `eventId`, validates the envelope and supported version, and acknowledges only after successful processing/persistence.
- Consumer retries and DLQ handling belong to Repair Request Service and its infrastructure.

See the canonical Infrastructure contract for full JSON examples, compatibility rules and ownership boundaries.

## Matching readiness event — R3.4

After a valid AI completion event is processed, this service changes the request to READY_FOR_MATCHING and stores a RepairRequestReadyForMatching v1 event in its database in the same transaction. A background publisher sends the stored event to RabbitMQ only after that transaction commits.

| Setting | Value |
|---|---|
| Exchange | fixforward.events (durable topic) |
| Event type | RepairRequestReadyForMatching |
| Schema version | 1 |
| Routing key | repair-request.ready-for-matching.v1 |
| Matching Service queue | matching-service.repair-request-ready-for-matching.v1 |

The agreed event body contains eventId, eventType, schemaVersion, occurredAt, repairRequestId, and assessmentId. It remains an ID-only trigger. Matching retrieves authoritative data through `GET /internal/v1/repair-requests/{repairRequestId}/matching-snapshot` using the `matching.read` service scope. The snapshot includes the persisted `customerId` owner together with the assessment, product/category, validated fault/skills, and captured service location. The customer ID is returned only to the authenticated internal Matching Service; it is not added to the RabbitMQ event. Matching persists this owner with its result so its customer API can enforce resource ownership.

The publisher uses persistent JSON, publisher confirms, and mandatory routing. It keeps an event in the outbox until RabbitMQ confirms it was accepted and routed, and retries temporary failures with a capped delay. A crash after broker acceptance but before the database records confirmation can cause the same event to be delivered again; consumers must deduplicate by eventId. The stable event ID lets the consumer safely handle this at-least-once delivery.