package com.fixforward.repairrequest.dto.request;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import com.fixforward.repairrequest.validation.UniqueUuidList;

public class CreateRepairRequestRequest {
    @NotNull
    private UUID productId;

    @NotNull
    @Valid
    private CreateFaultDetailsRequest faultDetails;

    @NotNull
    @Valid
    private ServiceLocationRequest serviceLocation;

    @UniqueUuidList
    private List<UUID> attachmentDocumentIds;

    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public CreateFaultDetailsRequest getFaultDetails() { return faultDetails; }
    public void setFaultDetails(CreateFaultDetailsRequest faultDetails) { this.faultDetails = faultDetails; }
    public ServiceLocationRequest getServiceLocation() { return serviceLocation; }
    public void setServiceLocation(ServiceLocationRequest serviceLocation) { this.serviceLocation = serviceLocation; }
    public List<UUID> getAttachmentDocumentIds() { return attachmentDocumentIds; }
    public void setAttachmentDocumentIds(List<UUID> attachmentDocumentIds) {
        this.attachmentDocumentIds = attachmentDocumentIds;
    }
}
