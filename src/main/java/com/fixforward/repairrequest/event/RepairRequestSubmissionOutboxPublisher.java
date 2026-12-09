package com.fixforward.repairrequest.event;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.entity.RepairRequestSubmissionOutboxEntry;
import com.fixforward.repairrequest.repository.RepairRequestSubmissionOutboxRepository;

@Component
public class RepairRequestSubmissionOutboxPublisher {
    private static final Duration CONFIRM_TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_BACKOFF_SECONDS = 300;

    private final RepairRequestSubmissionOutboxRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public RepairRequestSubmissionOutboxPublisher(
            RepairRequestSubmissionOutboxRepository repository,
            RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.rabbitTemplate.setMandatory(true);
    }

    @Scheduled(fixedDelayString = "${repair-request.submission-outbox.poll-delay-ms:1000}")
    @Transactional
    public void publishNextDueEvent() {
        repository.findNextDueForUpdate(Instant.now()).ifPresent(this::publish);
    }

    private void publish(RepairRequestSubmissionOutboxEntry entry) {
        try {
            CorrelationData correlation = new CorrelationData(entry.getEventId().toString());
            MessagePostProcessor jsonContentType = message -> {
                message.getMessageProperties().setContentType(MessageProperties.CONTENT_TYPE_JSON);
                message.getMessageProperties().setDeliveryMode(
                        org.springframework.amqp.core.MessageDeliveryMode.PERSISTENT);
                return message;
            };
            rabbitTemplate.convertAndSend(
                    RabbitMqConfiguration.EVENTS_EXCHANGE,
                    RepairRequestSubmittedEvent.ROUTING_KEY,
                    entry.getEventPayload(),
                    jsonContentType,
                    correlation);

            CorrelationData.Confirm confirm = correlation.getFuture()
                    .get(CONFIRM_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (!confirm.isAck()) {
                throw new IllegalStateException("RabbitMQ publisher confirm was negative");
            }
            if (correlation.getReturned() != null) {
                throw new IllegalStateException("RepairRequestSubmitted was returned as unroutable");
            }
            entry.markPublished(Instant.now());
        } catch (Exception exception) {
            int attempt = entry.getPublishAttempts() + 1;
            int delay = Math.min(1 << Math.min(attempt, 8), MAX_BACKOFF_SECONDS);
            String errorCode = exception.getClass().getSimpleName();
            entry.recordFailure(Instant.now().plusSeconds(delay), errorCode.substring(
                    0, Math.min(errorCode.length(), 100)));
        }
    }
}