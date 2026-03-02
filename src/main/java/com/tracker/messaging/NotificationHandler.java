package com.tracker.messaging;

import com.tracker.domain.ChannelType;
import com.tracker.notification.NotificationRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class NotificationHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationHandler.class);

    private final NotificationRouter notificationRouter;

    public NotificationHandler(NotificationRouter notificationRouter) {
        this.notificationRouter = notificationRouter;
    }

    public void handleAlertTrigger(Map<String, Object> payload) {
        String channelType = (String) payload.get("channelType");
        String destination = (String) payload.get("destination");
        String teamName = (String) payload.get("teamName");
        String matchSummary = (String) payload.get("matchSummary");

        log.info("Handling alert.trigger: channel={} team={} to={}", channelType, teamName, destination);
        notificationRouter.send(ChannelType.valueOf(channelType), destination, teamName, matchSummary);
    }
}
