package com.fixforward.repairrequest.event;

import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** Event-specific data defined by the shared J2.5-J2.7 contract. */
public record AIRepairAssessmentCompletedData(
        UUID repairRequestId,
        UUID aiTaskId,
        UUID assessmentId,
        String assessmentSchemaVersion,
        JsonNode assessment
) {
}