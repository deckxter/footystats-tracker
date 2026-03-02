package com.tracker.notification;

import com.tracker.domain.ChannelType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class NotificationRouter {

    private static final Logger log = LoggerFactory.getLogger(NotificationRouter.class);

    private final Map<ChannelType, NotificationChannel> channels;

    public NotificationRouter(List<NotificationChannel> channelList) {
        this.channels = channelList.stream()
                .collect(Collectors.toMap(NotificationChannel::getType, Function.identity()));
        log.info("Registered notification channels: {}", channels.keySet());
    }

    public void send(ChannelType type, String destination, String teamName, String matchSummary) {
        NotificationChannel channel = channels.get(type);
        if (channel == null) {
            log.error("No notification channel registered for type={}", type);
            return;
        }
        channel.send(destination, teamName, matchSummary);
    }
}
