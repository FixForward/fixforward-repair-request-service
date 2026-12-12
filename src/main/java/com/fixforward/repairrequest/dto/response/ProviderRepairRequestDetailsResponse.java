package com.fixforward.repairrequest.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.fixforward.repairrequest.entity.RepairRequest;

/** Minimum repair context Matching Service may return to an eligible provider candidate. */
public record ProviderRepairRequestDetailsResponse(
        UUID repairRequestId,
        UUID productId,
        UUID productCategoryId,
        UUID assessmentId,
        String faultCategory,
        List<String> requiredSkills,
        ServiceLocation serviceLocation,
        FaultDetailsResponse faultDetails,
        List<UUID> attachmentDocumentIds,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public record ServiceLocation(String city, String state, String postalCode, String country) {}

    public static ProviderRepairRequestDetailsResponse from(RepairRequest request) {
        return new ProviderRepairRequestDetailsResponse(
                request.getId(),
                request.getProductId(),
                request.getProductCategoryId(),
                request.getAssessmentId(),
                request.getFaultCategory(),
                List.copyOf(request.getRequiredSkills()),
                new ServiceLocation(request.getServiceCity(), request.getServiceState(),
                        request.getServicePostalCode(), request.getServiceCountry()),
                request.getFaultDetails() == null ? null : FaultDetailsResponse.from(request.getFaultDetails()),
                List.copyOf(request.getAttachmentDocumentIds()),
                request.getCreatedAt(),
                request.getUpdatedAt());
    }
}
