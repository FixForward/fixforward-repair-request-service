package com.fixforward.repairrequest.event;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.service.RepairRequestAssessmentService;

@Component
public class AIRepairAssessmentCompletedListener {

    private final RepairRequestAssessmentService assessmentService;

    public AIRepairAssessmentCompletedListener(
            RepairRequestAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @RabbitListener(queues = RabbitMqConfiguration.AI_ASSESSMENT_COMPLETED_QUEUE)
    public void handle(AIRepairAssessmentCompletedEvent event) {
        validate(event);
        assessmentService.markAssessmentCompleted(event);
    }

    private void validate(AIRepairAssessmentCompletedEvent event) {
        if (event == null
                || event.eventId() == null
                || !AIRepairAssessmentCompletedEvent.EVENT_TYPE.equals(event.eventType())
                || event.schemaVersion() != AIRepairAssessmentCompletedEvent.SCHEMA_VERSION
                || event.occurredAt() == null
                || event.repairRequestId() == null
                || event.assessmentId() == null) {
            throw new IllegalArgumentException(
                    "AIRepairAssessmentCompleted event is missing required v1 fields"
            );
        }
    }
}
