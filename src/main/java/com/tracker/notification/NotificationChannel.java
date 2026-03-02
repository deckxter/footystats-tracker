package com.tracker.notification;

import com.tracker.domain.ChannelType;

public interface NotificationChannel {

    ChannelType getType();

    void send(String destination, String teamName, String matchSummary);
}
