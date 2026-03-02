package com.tracker.messaging.kafka;

import com.tracker.messaging.AlertHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "kafka", matchIfMissing = true)
public class KafkaAlertConsumer {

    private final AlertHandler alertHandler;

    public KafkaAlertConsumer(AlertHandler alertHandler) {
        this.alertHandler = alertHandler;
    }

    @KafkaListener(
            topics = "${broker.kafka.topic-prefix:}match.updated",
            groupId = "${broker.kafka.group-id:footystats-tracker}")
    public void onMatchUpdated(Map<String, Object> payload) {
        alertHandler.handleMatchUpdated(payload);
    }
}
