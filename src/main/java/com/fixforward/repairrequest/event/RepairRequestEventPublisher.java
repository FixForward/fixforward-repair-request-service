package com.fixforward.repairrequest.event;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.fixforward.repairrequest.config.RabbitMqConfiguration;
import com.fixforward.repairrequest.dto.response.RepairRequestResponse;

@Component
public class RepairRequestEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public RepairRequestEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishSubmitted(RepairRequestResponse request) {
        rabbitTemplate.convertAndSend(
                RabbitMqConfiguration.EVENTS_EXCHANGE,
                RepairRequestSubmittedEvent.ROUTING_KEY,
                RepairRequestSubmittedEvent.from(request)
        );
    }
}
