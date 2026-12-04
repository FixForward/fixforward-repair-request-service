package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fixforward.repairrequest.dto.response.FaultDetailsResponse;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;

/** Versioned integration event sent after a repair request is committed. */
public record RepairRequestSubmittedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairRequestId,
        UUID customerId,
        UUID productId,
        String status,
        List<UUID> attachmentDocumentIds,
        FaultDetailsResponse faultDetails
) {
    public static final String EVENT_TYPE = "RepairRequestSubmitted";
    public static final int SCHEMA_VERSION = 1;
    public static final String ROUTING_KEY = "repair-request.submitted.v1";

    public RepairRequestSubmittedEvent {
        attachmentDocumentIds = attachmentDocumentIds == null
                ? List.of()
                : List.copyOf(attachmentDocumentIds);
    }

    public static RepairRequestSubmittedEvent from(RepairRequestResponse request) {
        return new RepairRequestSubmittedEvent(
                UUID.randomUUID(),
                EVENT_TYPE,
                SCHEMA_VERSION,
                Instant.now(),
                request.id(),
                request.customerId(),
                request.productId(),
                request.status().name(),
                request.attachmentDocumentIds(),
                request.faultDetails()
        );
    }
}
