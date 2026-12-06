package com.fixforward.repairrequest.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Binding.DestinationType;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.datatype.jsr310.JavaTimeModule;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;

@Testcontainers
class AIRepairAssessmentEventDispatcherRabbitMqIntegrationTest {

    @Container
    private static final RabbitMQContainer RABBIT =
            new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    private static final String QUEUE = RabbitMqConfiguration.AI_ASSESSMENT_QUEUE;

    private static CachingConnectionFactory connectionFactory;
    private static RabbitAdmin rabbitAdmin;
    private static RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .build();

    private AIRepairAssessmentCompletedListener completedListener;
    private AIRepairAssessmentFailedListener failedListener;
    private AIRepairAssessmentEventDispatcher dispatcher;

    @BeforeAll
    static void initializeRabbitClients() {
        connectionFactory = connectionFactory();
        rabbitAdmin = new RabbitAdmin(connectionFactory);
        rabbitTemplate = new RabbitTemplate(connectionFactory);
    }

    @BeforeEach
    void setUp() {
        rabbitAdmin.declareExchange(
                new TopicExchange(RabbitMqConfiguration.EVENTS_EXCHANGE, true, false));
        rabbitAdmin.declareQueue(new Queue(QUEUE, true, false, false));
        rabbitAdmin.declareBinding(new Binding(
                QUEUE,
                DestinationType.QUEUE,
                RabbitMqConfiguration.EVENTS_EXCHANGE,
                RabbitMqConfiguration.AI_ASSESSMENT_COMPLETED_ROUTING_KEY,
                null));
        RABBIT_ADMIN.declareBinding(new Binding(
                QUEUE,
                DestinationType.QUEUE,
                RabbitMqConfiguration.EVENTS_EXCHANGE,
                RabbitMqConfiguration.AI_ASSESSMENT_FAILED_ROUTING_KEY,
                null));
        rabbitAdmin.purgeQueue(QUEUE);

        completedListener = mock(AIRepairAssessmentCompletedListener.class);
        failedListener = mock(AIRepairAssessmentFailedListener.class);
        dispatcher = new AIRepairAssessmentEventDispatcher(
                objectMapper, completedListener, failedListener);
    }

    @AfterAll
    static void closeConnectionFactory() {
        connectionFactory.destroy();
    }

    @Test
    void completionEnvelopeFromSharedQueueDeserializesAndReachesOnlyCompletionHandler()
            throws Exception {
        UUID repairRequestId = UUID.randomUUID();
        AIRepairAssessmentCompletedEvent expected = new AIRepairAssessmentCompletedEvent(
                UUID.randomUUID(),
                AIRepairAssessmentCompletedEvent.EVENT_NAME,
                AIRepairAssessmentCompletedEvent.SCHEMA_VERSION,
                Instant.parse("2026-12-06T10:15:30Z"),
                AIRepairAssessmentCompletedEvent.PRODUCER,
                repairRequestId,
                new AIRepairAssessmentCompletedData(
                        repairRequestId,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "1",
                        objectMapper.readTree("{\"result\":\"assessed\"}")));

        publish(
                RabbitMqConfiguration.AI_ASSESSMENT_COMPLETED_ROUTING_KEY,
                objectMapper.writeValueAsString(expected));

        Message received = rabbitTemplate.receive(QUEUE, 5_000);
        assertThat(received).isNotNull();

        dispatcher.handle(received);

        verify(completedListener).handle(expected);
        verify(failedListener, never()).handle(
                org.mockito.ArgumentMatchers.any(AIRepairAssessmentFailedEvent.class));
    }

    @Test
    void terminalFailureEnvelopeFromSharedQueueDeserializesAndReachesOnlyFailureHandler()
            throws Exception {
        UUID repairRequestId = UUID.randomUUID();
        Instant failedAt = Instant.parse("2026-12-06T10:20:30Z");
        AIRepairAssessmentFailedEvent expected = new AIRepairAssessmentFailedEvent(
                UUID.randomUUID(),
                AIRepairAssessmentFailedEvent.EVENT_NAME,
                AIRepairAssessmentFailedEvent.SCHEMA_VERSION,
                failedAt,
                AIRepairAssessmentFailedEvent.PRODUCER,
                repairRequestId,
                new AIRepairAssessmentFailedData(
                        repairRequestId,
                        UUID.randomUUID(),
                        "AI_PROVIDER_ERROR",
                        "PROVIDER_CALL",
                        3,
                        3,
                        true,
                        failedAt));

        publish(
                RabbitMqConfiguration.AI_ASSESSMENT_FAILED_ROUTING_KEY,
                objectMapper.writeValueAsString(expected));

        Message received = RABBIT_TEMPLATE.receive(QUEUE, 5_000);
        assertThat(received).isNotNull();

        dispatcher.handle(received);

        verify(failedListener).handle(expected);
        verify(completedListener, never()).handle(
                org.mockito.ArgumentMatchers.any(AIRepairAssessmentCompletedEvent.class));
    }

    @Test
    void dispatcherIsTheOnlyRabbitListenerForTheSharedAssessmentQueue() throws Exception {
        assertThat(AIRepairAssessmentEventDispatcher.class
                .getDeclaredMethod("handle", Message.class)
                .getAnnotation(RabbitListener.class))
                .isNotNull();

        assertThat(AIRepairAssessmentCompletedListener.class
                .getDeclaredMethod("handle", AIRepairAssessmentCompletedEvent.class)
                .getAnnotation(RabbitListener.class))
                .isNull();

        assertThat(AIRepairAssessmentFailedListener.class
                .getDeclaredMethod("handle", AIRepairAssessmentFailedEvent.class)
                .getAnnotation(RabbitListener.class))
                .isNull();
    }

    private void publish(String routingKey, String json) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbitTemplate.send(
                RabbitMqConfiguration.EVENTS_EXCHANGE,
                routingKey,
                new Message(json.getBytes(StandardCharsets.UTF_8), properties));
    }

    private static CachingConnectionFactory connectionFactory() {
        CachingConnectionFactory factory =
                new CachingConnectionFactory(RABBIT.getHost(), RABBIT.getAmqpPort());
        factory.setUsername(RABBIT.getAdminUsername());
        factory.setPassword(RABBIT.getAdminPassword());
        return factory;
    }
}
