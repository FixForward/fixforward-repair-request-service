package com.fixforward.repairrequest.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.event.AIRepairAssessmentCompletedEvent;
import com.fixforward.repairrequest.event.AIRepairAssessmentFailedEvent;
import com.fixforward.repairrequest.repository.RepairRequestRepository;

@Service
public class RepairRequestAssessmentService {

    private final RepairRequestRepository repairRequestRepository;

    public RepairRequestAssessmentService(
            RepairRequestRepository repairRequestRepository) {
        this.repairRequestRepository = repairRequestRepository;
    }

    @Transactional
    public void markAssessmentCompleted(AIRepairAssessmentCompletedEvent event) {
        UUID repairRequestId = event.repairRequestId();
        RepairRequest repairRequest = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found for completed AI assessment"
                ));

        RepairRequestStatus currentStatus = repairRequest.getStatus();
        if (currentStatus == RepairRequestStatus.PENDING
                || currentStatus == RepairRequestStatus.RETRYING) {
            repairRequest.markAssessmentCompleted();
            repairRequestRepository.saveAndFlush(repairRequest);
        }
        // A redelivery or a late completion after matching/cancellation is a
        // safe no-op. Status transitions remain the source of truth.
    }

    @Transactional
    public void markAssessmentFailed(AIRepairAssessmentFailedEvent event) {
        UUID repairRequestId = event.repairRequestId();
        RepairRequest repairRequest = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found for failed AI assessment"
                ));

        RepairRequestStatus currentStatus = repairRequest.getStatus();
        if (currentStatus != RepairRequestStatus.PENDING
                && currentStatus != RepairRequestStatus.RETRYING) {
            // A stale failure must not undo a completed assessment or a later
            // terminal status. Duplicate failure deliveries remain harmless.
            return;
        }

        RepairRequestStatus nextStatus = event.retryable()
                ? RepairRequestStatus.RETRYING
                : RepairRequestStatus.FAILED;
        if (currentStatus != nextStatus) {
            repairRequest.transitionTo(nextStatus);
            repairRequestRepository.saveAndFlush(repairRequest);
        }
    }
}
