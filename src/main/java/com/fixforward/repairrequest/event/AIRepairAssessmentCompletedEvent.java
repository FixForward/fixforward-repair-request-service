package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Version 1 event contract published by AI Service after assessment succeeds. */
public record AIRepairAssessmentCompletedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairRequestId,
        UUID assessmentId
) {
    public static final String EVENT_TYPE = "AIRepairAssessmentCompleted";
    public static final int SCHEMA_VERSION = 1;
}
