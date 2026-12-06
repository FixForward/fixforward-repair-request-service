package com.fixforward.repairrequest.event;

import java.io.IOException;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Dispatches both AI assessment event variants from the shared queue.
 *
 * A single listener is intentional: completion and failure routing keys are
 * bound to the same queue, so separate typed listeners would compete for
 * messages rather than select the correct handler by payload type.
 */
@Component
public class AIRepairAssessmentEventDispatcher {

    private final ObjectMapper objectMapper;
    private final AIRepairAssessmentCompletedListener completedListener;
    private final AIRepairAssessmentFailedListener failedListener;

    public AIRepairAssessmentEventDispatcher(
            ObjectMapper objectMapper,
            AIRepairAssessmentCompletedListener completedListener,
            AIRepairAssessmentFailedListener failedListener) {
        this.objectMapper = objectMapper;
        this.completedListener = completedListener;
        this.failedListener = failedListener;
    }

    @RabbitListener(queues = RabbitMqConfiguration.AI_ASSESSMENT_QUEUE)
    public void handle(Message message) throws IOException {
        if (message == null || message.getBody() == null || message.getBody().length == 0) {
            throw new IllegalArgumentException("AI assessment event message body is empty");
        }

        JsonNode envelope = objectMapper.readTree(message.getBody());
        if (envelope == null || !envelope.hasNonNull("eventName")) {
            throw new IllegalArgumentException("AI assessment event is missing eventName");
        }

        String eventName = envelope.get("eventName").asString();
        switch (eventName) {
            case AIRepairAssessmentCompletedEvent.EVENT_NAME ->
                    completedListener.handle(
                            objectMapper.treeToValue(
                                    envelope, AIRepairAssessmentCompletedEvent.class));
            case AIRepairAssessmentFailedEvent.EVENT_NAME ->
                    failedListener.handle(
                            objectMapper.treeToValue(
                                    envelope, AIRepairAssessmentFailedEvent.class));
            default -> throw new IllegalArgumentException(
                    "Unsupported AI assessment eventName: " + eventName);
        }
    }
}
