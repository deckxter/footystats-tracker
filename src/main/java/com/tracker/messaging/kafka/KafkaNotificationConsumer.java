package com.tracker.messaging.kafka;

import com.tracker.messaging.NotificationHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "kafka", matchIfMissing = true)
public class KafkaNotificationConsumer {

    private final NotificationHandler notificationHandler;

    public KafkaNotificationConsumer(NotificationHandler notificationHandler) {
        this.notificationHandler = notificationHandler;
    }

    @KafkaListener(
            topics = "${broker.kafka.topic-prefix:}alert.trigger",
            groupId = "${broker.kafka.group-id:footystats-tracker}")
    public void onAlertTrigger(Map<String, Object> payload) {
        notificationHandler.handleAlertTrigger(payload);
    }
}
