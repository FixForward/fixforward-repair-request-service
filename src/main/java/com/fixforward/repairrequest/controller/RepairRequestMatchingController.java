package com.fixforward.repairrequest.controller;

import java.util.UUID;

import com.fixforward.repairrequest.dto.response.MatchingSnapshotResponse;
import com.fixforward.repairrequest.dto.response.NotificationRecipientResponse;
import com.fixforward.repairrequest.dto.response.RepairRequestProductReferenceResponse;
import com.fixforward.repairrequest.dto.response.ProviderRepairRequestDetailsResponse;
import com.fixforward.repairrequest.service.RepairRequestMatchingSnapshotService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/repair-requests")
public class RepairRequestMatchingController {
    private final RepairRequestMatchingSnapshotService snapshotService;

    public RepairRequestMatchingController(RepairRequestMatchingSnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    @GetMapping("/{repairRequestId}/notification-recipient")
    public NotificationRecipientResponse getNotificationRecipient(@PathVariable UUID repairRequestId) {
        return snapshotService.getNotificationRecipient(repairRequestId);
    }

    @GetMapping("/{repairRequestId}/product-reference")
    public RepairRequestProductReferenceResponse getProductReference(@PathVariable UUID repairRequestId) {
        return snapshotService.getProductReference(repairRequestId);
    }

    @GetMapping("/{repairRequestId}/provider-details")
    public ProviderRepairRequestDetailsResponse getProviderDetails(@PathVariable UUID repairRequestId) {
        return snapshotService.getProviderDetails(repairRequestId);
    }

    @GetMapping("/{repairRequestId}/matching-snapshot")
    public MatchingSnapshotResponse getMatchingSnapshot(@PathVariable UUID repairRequestId) {
        return snapshotService.getSnapshot(repairRequestId);
    }
}
