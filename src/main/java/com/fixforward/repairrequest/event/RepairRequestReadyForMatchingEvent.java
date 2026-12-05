package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Agreed minimum R3.4 identity/readiness hand-off to Matching Service. */
public record RepairRequestReadyForMatchingEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairRequestId,
        UUID assessmentId
) {
    public static final String EVENT_TYPE = "RepairRequestReadyForMatching";
    public static final int SCHEMA_VERSION = 1;
    public static final String ROUTING_KEY = "repair-request.ready-for-matching.v1";
}