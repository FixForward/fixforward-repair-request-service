package com.fixforward.repairrequest.event;

import java.time.Instant;

import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import com.fixforward.repairrequest.dto.response.RepairRequestResponse;
import com.fixforward.repairrequest.entity.RepairRequestSubmissionOutboxEntry;
import com.fixforward.repairrequest.repository.RepairRequestSubmissionOutboxRepository;

/**
 * Records the initial event in the same database transaction as request creation.
 * A separate scheduled publisher performs broker delivery and retry.
 */
@Component
public class RepairRequestEventPublisher {
    private final RepairRequestSubmissionOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public RepairRequestEventPublisher(
            RepairRequestSubmissionOutboxRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    public void publishSubmitted(RepairRequestResponse request) {
        RepairRequestSubmittedEvent event = RepairRequestSubmittedEvent.from(request);
        outboxRepository.saveAndFlush(new RepairRequestSubmissionOutboxEntry(
                event.eventId(),
                request.id(),
                objectMapper.valueToTree(event),
                Instant.now()));
    }
}
