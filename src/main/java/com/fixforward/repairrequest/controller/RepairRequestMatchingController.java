package com.fixforward.repairrequest.controller;

import java.util.UUID;

import com.fixforward.repairrequest.dto.response.MatchingSnapshotResponse;
import com.fixforward.repairrequest.service.RepairRequestMatchingSnapshotService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/repair-requests")
public class RepairRequestMatchingController {
    private final RepairRequestMatchingSnapshotService snapshotService;

    public RepairRequestMatchingController(
            RepairRequestMatchingSnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    @GetMapping("/{repairRequestId}/matching-snapshot")
    public MatchingSnapshotResponse getMatchingSnapshot(
            @PathVariable UUID repairRequestId) {
        return snapshotService.getSnapshot(repairRequestId);
    }
}
