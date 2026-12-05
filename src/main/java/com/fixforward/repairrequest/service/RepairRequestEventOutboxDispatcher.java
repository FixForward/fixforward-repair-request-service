package com.fixforward.repairrequest.service;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.entity.RepairRequestEventOutboxEntry;
import com.fixforward.repairrequest.repository.RepairRequestEventOutboxRepository;

@Component
public class RepairRequestEventOutboxDispatcher {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RepairRequestEventOutboxDispatcher.class);
    private static final int MAX_RETRY_DELAY_SECONDS = 300;

    private final RepairRequestEventOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final long confirmTimeoutMillis;

    public RepairRequestEventOutboxDispatcher(
            RepairRequestEventOutboxRepository outboxRepository,
            RabbitTemplate rabbitTemplate,
            @Value("${fixforward.rabbitmq.publisher.confirm-timeout:5s}")
            java.time.Duration confirmTimeout) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.confirmTimeoutMillis = confirmTimeout.toMillis();
    }

    @Scheduled(fixedDelayString = "${fixforward.repair-request-service.outbox.fixed-delay:1000}")
    @Transactional
    public void dispatchNextDueEvent() {
        outboxRepository.findNextDueForUpdate(Instant.now())
                .ifPresent(this::publish);
    }

    private void publish(RepairRequestEventOutboxEntry outboxEvent) {
        CorrelationData correlationData =
                new CorrelationData(outboxEvent.getEventId().toString());

        try {
            rabbitTemplate.convertAndSend(
                    RabbitMqConfiguration.EVENTS_EXCHANGE,
                    outboxEvent.getRoutingKey(),
                    outboxEvent.getEventPayload(),
                    message -> {
                        message.getMessageProperties().setContentType("application/json");
                        message.getMessageProperties().setDeliveryMode(
                                MessageDeliveryMode.PERSISTENT);
                        message.getMessageProperties().setMessageId(
                                outboxEvent.getEventId().toString());
                        message.getMessageProperties().setType(outboxEvent.getEventType());
                        message.getMessageProperties().setHeader("schemaVersion", 1);
                        return message;
                    },
                    correlationData);

            CorrelationData.Confirm confirm = correlationData.getFuture().get(
                    confirmTimeoutMillis, TimeUnit.MILLISECONDS);
            if (!confirm.ack()) {
                throw new PublicationFailure("BROKER_NACK");
            }
            if (correlationData.getReturned() != null) {
                throw new PublicationFailure("MESSAGE_RETURNED");
            }

            outboxEvent.markPublished(Instant.now());

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            retry(outboxEvent, "PUBLISH_INTERRUPTED");
        } catch (TimeoutException exception) {
            retry(outboxEvent, "CONFIRM_TIMEOUT");
        } catch (ExecutionException exception) {
            retry(outboxEvent, "CONFIRM_FAILED");
        } catch (PublicationFailure exception) {
            retry(outboxEvent, exception.code);
        } catch (RuntimeException exception) {
            retry(outboxEvent, "PUBLISH_FAILED");
        }
    }

    private void retry(RepairRequestEventOutboxEntry event, String errorCode) {
        int nextAttempt = event.getPublishAttempts() + 1;
        int exponent = Math.min(nextAttempt, 8);
        long delaySeconds = Math.min(MAX_RETRY_DELAY_SECONDS, 1L << exponent);
        event.recordPublishFailure(
                Instant.now().plusSeconds(delaySeconds),
                errorCode);
        LOGGER.warn("Readiness event {} publish attempt failed ({}); retrying in {} seconds",
                event.getEventId(), errorCode, delaySeconds);
    }

    private static final class PublicationFailure extends RuntimeException {
        private final String code;

        private PublicationFailure(String code) {
            this.code = code;
        }
    }
}