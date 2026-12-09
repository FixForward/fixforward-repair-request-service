package com.fixforward.repairrequest.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.aopalliance.intercept.MethodInterceptor;

@Configuration(proxyBeanMethods = false)
@EnableRabbit
public class RabbitMqConfiguration {

    public static final String EVENTS_EXCHANGE = "fixforward.events";
    public static final String EVENTS_DEAD_LETTER_EXCHANGE = "fixforward.events.dlx";
    public static final String AI_ASSESSMENT_QUEUE =
            "fixforward.repair-request-service.ai-assessment";
    public static final String AI_ASSESSMENT_COMPLETED_ROUTING_KEY =
            "ai.repair-assessment.completed.v1";
    public static final String AI_ASSESSMENT_FAILED_ROUTING_KEY =
            "ai.repair-assessment.failed.v1";
    public static final String AI_ASSESSMENT_DEAD_LETTER_QUEUE =
            "fixforward.repair-request-service.ai-assessment.dlq";
    public static final String AI_ASSESSMENT_DEAD_LETTER_ROUTING_KEY =
            "repair-request-service.ai-assessment.dead";

    @Bean
    public TopicExchange fixforwardEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange fixforwardDeadLetterExchange() {
        return new DirectExchange(EVENTS_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue aiAssessmentQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_QUEUE)
                .deadLetterExchange(EVENTS_DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(AI_ASSESSMENT_DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding aiAssessmentCompletedBinding(
            @Qualifier("aiAssessmentQueue") Queue aiAssessmentQueue,
            @Qualifier("fixforwardEventsExchange") TopicExchange eventsExchange) {
        return BindingBuilder.bind(aiAssessmentQueue)
                .to(eventsExchange)
                .with(AI_ASSESSMENT_COMPLETED_ROUTING_KEY);
    }

    @Bean
    public Binding aiAssessmentFailedBinding(
            @Qualifier("aiAssessmentQueue") Queue aiAssessmentQueue,
            @Qualifier("fixforwardEventsExchange") TopicExchange eventsExchange) {
        return BindingBuilder.bind(aiAssessmentQueue)
                .to(eventsExchange)
                .with(AI_ASSESSMENT_FAILED_ROUTING_KEY);
    }

    @Bean
    public Queue aiAssessmentDeadLetterQueue() {
        return QueueBuilder.durable(AI_ASSESSMENT_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding aiAssessmentDeadLetterBinding(
            @Qualifier("aiAssessmentDeadLetterQueue") Queue deadLetterQueue,
            @Qualifier("fixforwardDeadLetterExchange") DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue)
                .to(deadLetterExchange)
                .with(AI_ASSESSMENT_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public MethodInterceptor rabbitListenerRetryAdvice() {
        return RetryInterceptorBuilder.stateless()
                .maxRetries(2)
                .backOffOptions(500, 2.0, 5_000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter rabbitMessageConverter,
            MethodInterceptor rabbitListenerRetryAdvice,
            @Value("${spring.rabbitmq.listener.simple.auto-startup:true}")
            boolean autoStartup) {
        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(rabbitMessageConverter);
        factory.setAutoStartup(autoStartup);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(rabbitListenerRetryAdvice);
        return factory;
    }
}