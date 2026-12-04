package com.fixforward.repairrequest.dto.request;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public class CreateRepairRequestRequest {

    @NotNull
    private UUID customerId;

    @NotNull
    private UUID productId;

    @NotNull
    @Valid
    private CreateFaultDetailsRequest faultDetails;

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public CreateFaultDetailsRequest getFaultDetails() {
        return faultDetails;
    }

    public void setFaultDetails(CreateFaultDetailsRequest faultDetails) {
        this.faultDetails = faultDetails;
    }
}