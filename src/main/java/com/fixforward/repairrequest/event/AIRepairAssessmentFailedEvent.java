package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Version 1 event contract published by AI Service when an assessment fails. */
public record AIRepairAssessmentFailedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairRequestId,
        String failureCode,
        boolean retryable,
        int attemptNumber
) {
    public static final String EVENT_TYPE = "AIRepairAssessmentFailed";
    public static final int SCHEMA_VERSION = 1;
}
