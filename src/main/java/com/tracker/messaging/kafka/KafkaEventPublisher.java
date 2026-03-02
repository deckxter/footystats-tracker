package com.tracker.messaging.kafka;

import com.tracker.messaging.EventPublisher;
import com.tracker.messaging.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "kafka", matchIfMissing = true)
public class KafkaEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topicPrefix;

    public KafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                KafkaBrokerConfig kafkaBrokerConfig) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicPrefix = kafkaBrokerConfig.getTopicPrefix();
    }

    @Override
    public void publishMatchUpdated(Integer matchId, String homeTeam, String awayTeam,
                                     String status, String kickoff) {
        Map<String, Object> payload = Map.of(
                "matchId", matchId,
                "homeTeam", homeTeam,
                "awayTeam", awayTeam,
                "status", status,
                "kickoff", kickoff
        );
        log.info("Publishing match.updated via Kafka: {} vs {}", homeTeam, awayTeam);
        kafkaTemplate.send(topicPrefix + Topics.MATCH_UPDATED, payload);
    }

    @Override
    public void publishAlertTrigger(String channelType, String destination,
                                     String teamName, String matchSummary) {
        Map<String, Object> payload = Map.of(
                "channelType", channelType,
                "destination", destination,
                "teamName", teamName,
                "matchSummary", matchSummary
        );
        log.info("Publishing alert.trigger via Kafka: channel={} team={} to={}", channelType, teamName, destination);
        kafkaTemplate.send(topicPrefix + Topics.ALERT_TRIGGER, payload);
    }
}
