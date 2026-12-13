package com.fixforward.repairrequest.dto.response;

import java.util.List;
import java.util.UUID;
import java.time.Instant;

public record MatchingSnapshotResponse(
        UUID repairRequestId,
        UUID customerId,
        String status,
        UUID assessmentId,
        UUID productId,
        UUID productCategoryId,
        String faultCategory,
        List<String> requiredSkills,
        ServiceLocation serviceLocation,
        Instant requestedAppointmentStart,
        Instant requestedAppointmentEnd,
        int snapshotVersion) {

    public record ServiceLocation(
            String city, String state, String postalCode, String country) {
    }
}
