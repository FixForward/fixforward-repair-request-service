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

    @RabbitListener(
            queues = RabbitMqConfiguration.AI_ASSESSMENT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handle(AIRepairAssessmentCompletedEvent event) {
        validate(event);
        assessmentService.markAssessmentCompleted(event);
    }

    private void validate(AIRepairAssessmentCompletedEvent event) {
        if (event == null
                || event.eventId() == null
                || !AIRepairAssessmentCompletedEvent.EVENT_NAME.equals(event.eventName())
                || event.schemaVersion() != AIRepairAssessmentCompletedEvent.SCHEMA_VERSION
                || event.occurredAt() == null
                || !AIRepairAssessmentCompletedEvent.PRODUCER.equals(event.producer())
                || event.correlationId() == null
                || event.data() == null
                || event.data().repairRequestId() == null
                || !event.correlationId().equals(event.data().repairRequestId())
                || event.data().aiTaskId() == null
                || event.data().assessmentId() == null
                || !"2".equals(event.data().assessmentSchemaVersion())
                || event.data().assessment() == null
                || !event.data().assessment().isObject()) {
            throw new IllegalArgumentException(
                    "AIRepairAssessmentCompleted v1 envelope or data is invalid");
        }
    }
}