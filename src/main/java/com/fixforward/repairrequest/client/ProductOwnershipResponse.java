package com.fixforward.repairrequest.client;

import java.util.UUID;

/** Product Service response fields required after customer ownership is verified. */
public record ProductOwnershipResponse(UUID id, UUID categoryId) {
}
