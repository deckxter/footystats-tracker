package com.tracker.messaging.rabbit;

import com.tracker.messaging.NotificationHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "rabbit")
public class RabbitNotificationConsumer {

    private final NotificationHandler notificationHandler;

    public RabbitNotificationConsumer(NotificationHandler notificationHandler) {
        this.notificationHandler = notificationHandler;
    }

    @RabbitListener(queues = RabbitBrokerConfig.ALERT_TRIGGER_QUEUE)
    public void onAlertTrigger(Map<String, Object> payload) {
        notificationHandler.handleAlertTrigger(payload);
    }
}
