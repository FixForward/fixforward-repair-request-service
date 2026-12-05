package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Common J2.7 envelope for an exhausted AI assessment failure. */
public record AIRepairAssessmentFailedEvent(
        UUID eventId,
        String eventName,
        int schemaVersion,
        Instant occurredAt,
        String producer,
        UUID correlationId,
        AIRepairAssessmentFailedData data
) {
    public static final String EVENT_NAME = "AIRepairAssessmentFailed";
    public static final String PRODUCER = "fixforward-ai-service";
    public static final int SCHEMA_VERSION = 1;
}