package com.fixforward.repairrequest.config;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitMqConfiguration {

    public static final String EVENTS_EXCHANGE = "fixforward.events";
    public static final String EVENTS_DEAD_LETTER_EXCHANGE = "fixforward.events.dlx";
    public static final String AI_ASSESSMENT_COMPLETED_QUEUE =
            "repair-request.ai-assessment-completed.v1";
    public static final String AI_ASSESSMENT_COMPLETED_ROUTING_KEY =
            "ai-repair-assessment.completed.v1";
    public static final String AI_ASSESSMENT_COMPLETED_DEAD_LETTER_QUEUE =
            "repair-request.ai-assessment-completed.dlq";
    public static final String AI_ASSESSMENT_COMPLETED_DEAD_LETTER_ROUTING_KEY =
            "repair-request.ai-assessment-completed.dead";
    public static final String AI_ASSESSMENT_FAILED_QUEUE =
            "repair-request.ai-assessment-failed.v1";
    public static final String AI_ASSESSMENT_FAILED_ROUTING_KEY =
            "ai-repair-assessment.failed.v1";
    public static final String AI_ASSESSMENT_FAILED_DEAD_LETTER_QUEUE =
            "repair-request.ai-assessment-failed.dlq";
    public static final String AI_ASSESSMENT_FAILED_DEAD_LETTER_ROUTING_KEY =
            "repair-request.ai-assessment-failed.dead";

    @Bean
    public TopicExchange fixforwardEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange fixforwardDeadLetterExchange() {
        return new TopicExchange(EVENTS_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue aiAssessmentCompletedQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_COMPLETED_QUEUE)
                .deadLetterExchange(EVENTS_DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(AI_ASSESSMENT_COMPLETED_DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding aiAssessmentCompletedBinding(
            @Qualifier("aiAssessmentCompletedQueue")
            Queue aiAssessmentCompletedQueue,
            @Qualifier("fixforwardEventsExchange")
            TopicExchange fixforwardEventsExchange) {
        return BindingBuilder.bind(aiAssessmentCompletedQueue)
                .to(fixforwardEventsExchange)
                .with(AI_ASSESSMENT_COMPLETED_ROUTING_KEY);
    }

    @Bean
    public Queue aiAssessmentCompletedDeadLetterQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_COMPLETED_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding aiAssessmentCompletedDeadLetterBinding(
            @Qualifier("aiAssessmentCompletedDeadLetterQueue")
            Queue aiAssessmentCompletedDeadLetterQueue,
            @Qualifier("fixforwardDeadLetterExchange")
            TopicExchange fixforwardDeadLetterExchange) {
        return BindingBuilder.bind(aiAssessmentCompletedDeadLetterQueue)
                .to(fixforwardDeadLetterExchange)
                .with(AI_ASSESSMENT_COMPLETED_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Queue aiAssessmentFailedQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_FAILED_QUEUE)
                .deadLetterExchange(EVENTS_DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(AI_ASSESSMENT_FAILED_DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding aiAssessmentFailedBinding(
            @Qualifier("aiAssessmentFailedQueue")
            Queue aiAssessmentFailedQueue,
            @Qualifier("fixforwardEventsExchange")
            TopicExchange fixforwardEventsExchange) {
        return BindingBuilder.bind(aiAssessmentFailedQueue)
                .to(fixforwardEventsExchange)
                .with(AI_ASSESSMENT_FAILED_ROUTING_KEY);
    }

    @Bean
    public Queue aiAssessmentFailedDeadLetterQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_FAILED_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding aiAssessmentFailedDeadLetterBinding(
            @Qualifier("aiAssessmentFailedDeadLetterQueue")
            Queue aiAssessmentFailedDeadLetterQueue,
            @Qualifier("fixforwardDeadLetterExchange")
            TopicExchange fixforwardDeadLetterExchange) {
        return BindingBuilder.bind(aiAssessmentFailedDeadLetterQueue)
                .to(fixforwardDeadLetterExchange)
                .with(AI_ASSESSMENT_FAILED_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter rabbitMessageConverter,
            @Value("${spring.rabbitmq.listener.simple.auto-startup:true}")
            boolean autoStartup) {
        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(rabbitMessageConverter);
        factory.setAutoStartup(autoStartup);
        // Invalid or unprocessable events go to the queue's DLQ instead of
        // being requeued forever. Transient retry policy is handled separately.
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
