package com.fixforward.repairrequest.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

import com.fixforward.repairrequest.entity.RepairRequest;

public record RepairRequestResponse(
        UUID id,
        UUID customerId,
        UUID productId,
        FaultDetailsResponse faultDetails,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static RepairRequestResponse from(RepairRequest request) {
        return new RepairRequestResponse(
                request.getId(),
                request.getCustomerId(),
                request.getProductId(),
                FaultDetailsResponse.from(request.getFaultDetails()),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}