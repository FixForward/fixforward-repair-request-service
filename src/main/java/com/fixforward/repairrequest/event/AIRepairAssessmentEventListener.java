package com.fixforward.repairrequest.event;

import java.io.IOException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes the shared assessment queue once and dispatches by eventName.
 *
 * Both completed and failed events share a queue, so separate typed
 * @RabbitListener methods would compete for messages and could deserialize
 * an event into the wrong record type.
 */
@Component
public class AIRepairAssessmentEventListener {

    private final ObjectMapper objectMapper;
    private final AIRepairAssessmentCompletedListener completedListener;
    private final AIRepairAssessmentFailedListener failedListener;

    public AIRepairAssessmentEventListener(
            ObjectMapper objectMapper,
            AIRepairAssessmentCompletedListener completedListener,
            AIRepairAssessmentFailedListener failedListener) {
        this.objectMapper = objectMapper;
        this.completedListener = completedListener;
        this.failedListener = failedListener;
    }

    @RabbitListener(
            queues = RabbitMqConfiguration.AI_ASSESSMENT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handle(Message message) throws IOException {
        JsonNode envelope = objectMapper.readTree(message.getBody());
        JsonNode eventName = envelope == null ? null : envelope.get("eventName");

        if (eventName == null || !eventName.isTextual()) {
            throw new IllegalArgumentException("AI assessment eventName is required");
        }

        switch (eventName.asText()) {
            case AIRepairAssessmentCompletedEvent.EVENT_NAME ->
                    completedListener.handle(
                            objectMapper.treeToValue(
                                    envelope, AIRepairAssessmentCompletedEvent.class));
            case AIRepairAssessmentFailedEvent.EVENT_NAME ->
                    failedListener.handle(
                            objectMapper.treeToValue(
                                    envelope, AIRepairAssessmentFailedEvent.class));
            default -> throw new IllegalArgumentException(
                    "Unsupported AI assessment event: " + eventName.asText());
        }
    }
}