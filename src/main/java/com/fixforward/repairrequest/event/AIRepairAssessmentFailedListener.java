package com.fixforward.repairrequest.event;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.service.RepairRequestAssessmentService;

@Component
public class AIRepairAssessmentFailedListener {

    private final RepairRequestAssessmentService assessmentService;

    public AIRepairAssessmentFailedListener(
            RepairRequestAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @RabbitListener(queues = RabbitMqConfiguration.AI_ASSESSMENT_FAILED_QUEUE)
    public void handle(AIRepairAssessmentFailedEvent event) {
        validate(event);
        assessmentService.markAssessmentFailed(event);
    }

    private void validate(AIRepairAssessmentFailedEvent event) {
        if (event == null
                || event.eventId() == null
                || !AIRepairAssessmentFailedEvent.EVENT_TYPE.equals(event.eventType())
                || event.schemaVersion() != AIRepairAssessmentFailedEvent.SCHEMA_VERSION
                || event.occurredAt() == null
                || event.repairRequestId() == null
                || event.failureCode() == null
                || event.failureCode().isBlank()
                || event.attemptNumber() < 1) {
            throw new IllegalArgumentException(
                    "AIRepairAssessmentFailed event is missing required v1 fields"
            );
        }
    }
}
