package com.tracker.messaging.rabbit;

import com.tracker.messaging.EventPublisher;
import com.tracker.messaging.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "broker.type", havingValue = "rabbit")
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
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
        log.info("Publishing match.updated via RabbitMQ: {} vs {}", homeTeam, awayTeam);
        rabbitTemplate.convertAndSend(RabbitBrokerConfig.EXCHANGE, Topics.MATCH_UPDATED, payload);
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
        log.info("Publishing alert.trigger via RabbitMQ: channel={} team={} to={}", channelType, teamName, destination);
        rabbitTemplate.convertAndSend(RabbitBrokerConfig.EXCHANGE, Topics.ALERT_TRIGGER, payload);
    }
}
