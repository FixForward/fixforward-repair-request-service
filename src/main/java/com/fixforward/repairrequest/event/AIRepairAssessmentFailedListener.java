package com.fixforward.repairrequest.event;

import java.util.Set;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.service.RepairRequestAssessmentService;

@Component
public class AIRepairAssessmentFailedListener {

    private static final Set<String> ALLOWED_FAILURE_STAGES = Set.of(
            "PROVIDER_CALL", "STRUCTURED_OUTPUT", "ASSESSMENT_VALIDATION");

    private final RepairRequestAssessmentService assessmentService;

    public AIRepairAssessmentFailedListener(
            RepairRequestAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @RabbitListener(
            queues = RabbitMqConfiguration.AI_ASSESSMENT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handle(AIRepairAssessmentFailedEvent event) {
        validate(event);
        assessmentService.markAssessmentFailed(event);
    }

    private void validate(AIRepairAssessmentFailedEvent event) {
        if (event == null
                || event.eventId() == null
                || !AIRepairAssessmentFailedEvent.EVENT_NAME.equals(event.eventName())
                || event.schemaVersion() != AIRepairAssessmentFailedEvent.SCHEMA_VERSION
                || event.occurredAt() == null
                || !AIRepairAssessmentFailedEvent.PRODUCER.equals(event.producer())
                || event.correlationId() == null
                || event.data() == null
                || event.data().repairRequestId() == null
                || !event.correlationId().equals(event.data().repairRequestId())
                || event.data().aiTaskId() == null
                || event.data().failureCode() == null
                || event.data().failureCode().isBlank()
                || !ALLOWED_FAILURE_STAGES.contains(event.data().failureStage())
                || event.data().attemptCount() < 1
                || event.data().maxAttempts() < 1
                || event.data().attemptCount() < event.data().maxAttempts()
                || !event.data().terminal()
                || event.data().retryExhaustedAt() == null
                || !event.data().retryExhaustedAt().equals(event.occurredAt())) {
            throw new IllegalArgumentException(
                    "AIRepairAssessmentFailed v1 envelope or data is invalid");
        }
    }
}