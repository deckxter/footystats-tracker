package com.tracker.messaging;

public interface EventPublisher {

    void publishMatchUpdated(Integer matchId, String homeTeam, String awayTeam,
                             String status, String kickoff);

    void publishAlertTrigger(String channelType, String destination,
                             String teamName, String matchSummary);
}
