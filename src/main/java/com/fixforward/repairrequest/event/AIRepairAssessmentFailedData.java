package com.fixforward.repairrequest.event;

import java.time.Instant;
import java.util.UUID;

/** Event-specific terminal failure data defined by the shared contract. */
public record AIRepairAssessmentFailedData(
        UUID repairRequestId,
        UUID aiTaskId,
        String failureCode,
        String failureStage,
        int attemptCount,
        int maxAttempts,
        boolean terminal,
        Instant retryExhaustedAt
) {
}