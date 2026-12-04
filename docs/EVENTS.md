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

## `AIRepairAssessmentCompleted` v1

The Repair Request Service consumes this event after AI Service has successfully assessed a repair request. The AI Service publisher is a later implementation task; it must use this contract when it is added.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `ai-repair-assessment.completed.v1` |
| Queue | `repair-request.ai-assessment-completed.v1` (durable) |
| Event type | `AIRepairAssessmentCompleted` |
| Schema version | `1` |

Required JSON fields:

```json
{
  "eventId": "2a7e4f4a-1af9-4bd5-a321-75c39edcd913",
  "eventType": "AIRepairAssessmentCompleted",
  "schemaVersion": 1,
  "occurredAt": "2026-12-04T12:30:00Z",
  "repairRequestId": "6170d214-3484-4d9e-a996-c56af173bce9",
  "assessmentId": "7e7c9529-c8d9-4e44-9efc-59b38374555c"
}
```

The consumer validates every required field and the event type/version. When the repair request is `PENDING` or `RETRYING`, it changes the status to `READY_FOR_MATCHING`. Repeated deliveries and late deliveries after the request has moved to another status are safe no-ops. An event for an unknown request is rejected to the durable dead-letter queue `repair-request.ai-assessment-completed.dlq`, bound through `fixforward.events.dlx`. The consumer does not yet implement retry scheduling; that is planned for K4.15.

## `AIRepairAssessmentFailed` v1

The Repair Request Service consumes this event when an assessment attempt fails. The AI Service publisher and retry policy are a later implementation task; the publisher must follow this v1 contract.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `ai-repair-assessment.failed.v1` |
| Queue | `repair-request.ai-assessment-failed.v1` (durable) |
| Event type | `AIRepairAssessmentFailed` |
| Schema version | `1` |

Required JSON fields:

```json
{
  "eventId": "6f1c8dc8-3f62-4b5e-8a9d-e8cb3f598af3",
  "eventType": "AIRepairAssessmentFailed",
  "schemaVersion": 1,
  "occurredAt": "2026-12-04T12:35:00Z",
  "repairRequestId": "6170d214-3484-4d9e-a996-c56af173bce9",
  "failureCode": "AI_PROVIDER_UNAVAILABLE",
  "retryable": true,
  "attemptNumber": 1
}
```

The consumer validates the envelope and required fields. When `retryable` is true, the request moves to `RETRYING`; when false, it moves to `FAILED`. Duplicate events are safe, and a late failure cannot undo a completed assessment. Invalid events and events for unknown requests are routed to `repair-request.ai-assessment-failed.dlq` through `fixforward.events.dlx`.

Retry execution and backoff belong to the AI Service. K4.15 handles the repair request's visible pending/retrying/failed state from these event outcomes; it does not itself call the AI provider or re-publish work.
