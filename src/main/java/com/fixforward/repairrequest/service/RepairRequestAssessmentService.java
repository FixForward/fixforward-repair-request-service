package com.fixforward.repairrequest.service;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fixforward.repairrequest.entity.RepairRequest;
import com.fixforward.repairrequest.entity.RepairRequestEventInboxEntry;
import com.fixforward.repairrequest.entity.RepairRequestEventOutboxEntry;
import com.fixforward.repairrequest.entity.RepairRequestStatus;
import com.fixforward.repairrequest.event.AIRepairAssessmentCompletedEvent;
import com.fixforward.repairrequest.event.AIRepairAssessmentFailedEvent;
import com.fixforward.repairrequest.event.RepairRequestReadyForMatchingEvent;
import com.fixforward.repairrequest.repository.RepairRequestEventInboxRepository;
import com.fixforward.repairrequest.repository.RepairRequestEventOutboxRepository;
import com.fixforward.repairrequest.repository.RepairRequestRepository;

@Service
public class RepairRequestAssessmentService {

    private final RepairRequestRepository repairRequestRepository;
    private final RepairRequestEventInboxRepository inboxRepository;
    private final RepairRequestEventOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public RepairRequestAssessmentService(
            RepairRequestRepository repairRequestRepository,
            RepairRequestEventInboxRepository inboxRepository,
            RepairRequestEventOutboxRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.repairRequestRepository = repairRequestRepository;
        this.inboxRepository = inboxRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void markAssessmentCompleted(AIRepairAssessmentCompletedEvent event) {
        if (inboxRepository.existsById(event.eventId())) {
            return;
        }

        UUID repairRequestId = event.data().repairRequestId();
        RepairRequest repairRequest = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found for completed AI assessment"));

        RepairRequestStatus currentStatus = repairRequest.getStatus();
        if (currentStatus == RepairRequestStatus.PENDING
                || currentStatus == RepairRequestStatus.RETRYING) {
            repairRequest.markAssessmentCompleted();
            repairRequestRepository.saveAndFlush(repairRequest);
            saveReadyForMatchingOutbox(repairRequestId, event.data().assessmentId());
        }

        inboxRepository.saveAndFlush(new RepairRequestEventInboxEntry(
                event.eventId(), event.eventName(), Instant.now()));
    }

    @Transactional
    public void markAssessmentFailed(AIRepairAssessmentFailedEvent event) {
        if (inboxRepository.existsById(event.eventId())) {
            return;
        }

        UUID repairRequestId = event.data().repairRequestId();
        RepairRequest repairRequest = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found for failed AI assessment"));

        RepairRequestStatus currentStatus = repairRequest.getStatus();
        if (currentStatus == RepairRequestStatus.PENDING
                || currentStatus == RepairRequestStatus.RETRYING) {
            repairRequest.transitionTo(RepairRequestStatus.FAILED);
            repairRequestRepository.saveAndFlush(repairRequest);
        }

        inboxRepository.saveAndFlush(new RepairRequestEventInboxEntry(
                event.eventId(), event.eventName(), Instant.now()));
    }

    private void saveReadyForMatchingOutbox(UUID repairRequestId, UUID assessmentId) {
        Instant occurredAt = Instant.now();
        RepairRequestReadyForMatchingEvent event =
                new RepairRequestReadyForMatchingEvent(
                        UUID.randomUUID(),
                        RepairRequestReadyForMatchingEvent.EVENT_TYPE,
                        RepairRequestReadyForMatchingEvent.SCHEMA_VERSION,
                        occurredAt,
                        repairRequestId,
                        assessmentId);

        outboxRepository.saveAndFlush(new RepairRequestEventOutboxEntry(
                event.eventId(),
                event.eventType(),
                RepairRequestReadyForMatchingEvent.ROUTING_KEY,
                repairRequestId,
                objectMapper.valueToTree(event),
                occurredAt));
    }
}