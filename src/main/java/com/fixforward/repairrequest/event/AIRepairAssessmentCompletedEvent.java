package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Common J2.7 envelope for a successful AI assessment. */
public record AIRepairAssessmentCompletedEvent(
        UUID eventId,
        String eventName,
        int schemaVersion,
        Instant occurredAt,
        String producer,
        UUID correlationId,
        AIRepairAssessmentCompletedData data
) {
    public static final String EVENT_NAME = "AIRepairAssessmentCompleted";
    public static final String PRODUCER = "fixforward-ai-service";
    public static final int SCHEMA_VERSION = 1;
}