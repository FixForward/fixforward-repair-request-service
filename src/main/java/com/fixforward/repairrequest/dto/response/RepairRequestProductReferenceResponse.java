package com.fixforward.repairrequest.dto.response;

import java.util.UUID;

/** Authoritative product/customer mapping returned only to trusted booking clients. */
public record RepairRequestProductReferenceResponse(
        UUID repairRequestId, UUID customerId, UUID productId) { }
