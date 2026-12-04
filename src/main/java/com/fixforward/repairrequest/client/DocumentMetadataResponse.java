package com.fixforward.repairrequest.client;

import java.util.UUID;

public record DocumentMetadataResponse(
        UUID id,
        UUID ownerId,
        String documentType,
        String uploadStatus
) {
}