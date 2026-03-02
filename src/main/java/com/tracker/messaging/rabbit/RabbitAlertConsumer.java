package com.tracker.messaging.rabbit;

import com.tracker.messaging.AlertHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "rabbit")
public class RabbitAlertConsumer {

    private final AlertHandler alertHandler;

    public RabbitAlertConsumer(AlertHandler alertHandler) {
        this.alertHandler = alertHandler;
    }

    @RabbitListener(queues = RabbitBrokerConfig.MATCH_UPDATED_QUEUE)
    public void onMatchUpdated(Map<String, Object> payload) {
        alertHandler.handleMatchUpdated(payload);
    }
}
