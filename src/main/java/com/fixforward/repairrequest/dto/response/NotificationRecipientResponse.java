package com.fixforward.repairrequest.dto.response;

import java.util.UUID;

/** Minimal authoritative owner reference for trusted notification delivery. */
public record NotificationRecipientResponse(UUID repairRequestId, UUID customerId) { }
