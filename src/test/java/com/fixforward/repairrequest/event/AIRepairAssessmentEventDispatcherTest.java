package com.fixforward.repairrequest.event;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class AIRepairAssessmentEventDispatcherTest {

    private ObjectMapper objectMapper;
    private AIRepairAssessmentCompletedListener completedListener;
    private AIRepairAssessmentFailedListener failedListener;
    private AIRepairAssessmentEventDispatcher dispatcher;
    private JsonNode envelope;
    private JsonNode eventNameNode;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = mock(ObjectMapper.class);
        completedListener = mock(AIRepairAssessmentCompletedListener.class);
        failedListener = mock(AIRepairAssessmentFailedListener.class);
        dispatcher = new AIRepairAssessmentEventDispatcher(
                objectMapper, completedListener, failedListener);
        envelope = mock(JsonNode.class);
        eventNameNode = mock(JsonNode.class);
        when(objectMapper.readTree(any(byte[].class))).thenReturn(envelope);
        when(envelope.hasNonNull("eventName")).thenReturn(true);
        when(envelope.get("eventName")).thenReturn(eventNameNode);
    }

    @Test
    void dispatchesCompletionEventToCompletionHandler() throws Exception {
        AIRepairAssessmentCompletedEvent event =
                mock(AIRepairAssessmentCompletedEvent.class);
        when(eventNameNode.asString())
                .thenReturn(AIRepairAssessmentCompletedEvent.EVENT_NAME);
        when(objectMapper.treeToValue(
                eq(envelope), eq(AIRepairAssessmentCompletedEvent.class)))
                .thenReturn(event);

        dispatcher.handle(message());

        verify(completedListener).handle(event);
        verify(failedListener, never()).handle(any(AIRepairAssessmentFailedEvent.class));
    }

    @Test
    void dispatchesFailureEventToFailureHandler() throws Exception {
        AIRepairAssessmentFailedEvent event =
                mock(AIRepairAssessmentFailedEvent.class);
        when(eventNameNode.asString())
                .thenReturn(AIRepairAssessmentFailedEvent.EVENT_NAME);
        when(objectMapper.treeToValue(
                eq(envelope), eq(AIRepairAssessmentFailedEvent.class)))
                .thenReturn(event);

        dispatcher.handle(message());

        verify(failedListener).handle(event);
        verify(completedListener, never()).handle(any(AIRepairAssessmentCompletedEvent.class));
    }

    @Test
    void rejectsUnsupportedEventName() throws Exception {
        when(eventNameNode.asString()).thenReturn("UnexpectedEvent");

        assertThrows(IllegalArgumentException.class, () -> dispatcher.handle(message()));

        verify(completedListener, never()).handle(any(AIRepairAssessmentCompletedEvent.class));
        verify(failedListener, never()).handle(any(AIRepairAssessmentFailedEvent.class));
    }

    @Test
    void rejectsEnvelopeWithoutEventName() throws Exception {
        when(envelope.hasNonNull("eventName")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> dispatcher.handle(message()));

        verify(completedListener, never()).handle(any(AIRepairAssessmentCompletedEvent.class));
        verify(failedListener, never()).handle(any(AIRepairAssessmentFailedEvent.class));
    }

    @Test
    void rejectsEmptyMessageBody() {
        Message emptyMessage = new Message(new byte[0], new MessageProperties());

        assertThrows(IllegalArgumentException.class, () -> dispatcher.handle(emptyMessage));
    }

    private Message message() {
        return new Message(
                "{\"eventName\":\"test\"}".getBytes(StandardCharsets.UTF_8),
                new MessageProperties());
    }
}
