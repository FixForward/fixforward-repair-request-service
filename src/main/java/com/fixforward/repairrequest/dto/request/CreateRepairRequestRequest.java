package com.fixforward.repairrequest.dto.request;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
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

    @NotNull
    @Future
    private Instant requestedAppointmentStart;

    @NotNull
    @Future
    private Instant requestedAppointmentEnd;

    @UniqueUuidList
    private List<UUID> attachmentDocumentIds;

    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public CreateFaultDetailsRequest getFaultDetails() { return faultDetails; }
    public void setFaultDetails(CreateFaultDetailsRequest faultDetails) { this.faultDetails = faultDetails; }
    public ServiceLocationRequest getServiceLocation() { return serviceLocation; }
    public void setServiceLocation(ServiceLocationRequest serviceLocation) { this.serviceLocation = serviceLocation; }
    public Instant getRequestedAppointmentStart() { return requestedAppointmentStart; }
    public void setRequestedAppointmentStart(Instant requestedAppointmentStart) {
        this.requestedAppointmentStart = requestedAppointmentStart;
    }
    public Instant getRequestedAppointmentEnd() { return requestedAppointmentEnd; }
    public void setRequestedAppointmentEnd(Instant requestedAppointmentEnd) {
        this.requestedAppointmentEnd = requestedAppointmentEnd;
    }

    @AssertTrue(message = "requestedAppointmentEnd must be after requestedAppointmentStart")
    public boolean isRequestedAppointmentWindowValid() {
        return requestedAppointmentStart == null || requestedAppointmentEnd == null
                || requestedAppointmentEnd.isAfter(requestedAppointmentStart);
    }
    public List<UUID> getAttachmentDocumentIds() { return attachmentDocumentIds; }
    public void setAttachmentDocumentIds(List<UUID> attachmentDocumentIds) {
        this.attachmentDocumentIds = attachmentDocumentIds;
    }
}
