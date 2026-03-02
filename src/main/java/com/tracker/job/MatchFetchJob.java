package com.tracker.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.tracker.domain.Match;
import com.tracker.messaging.EventPublisher;
import com.tracker.repository.AlertSubscriptionRepository;
import com.tracker.service.FootystatsClient;
import com.tracker.service.MatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Component
public class MatchFetchJob {

    private static final Logger log = LoggerFactory.getLogger(MatchFetchJob.class);

    private final FootystatsClient footystatsClient;
    private final MatchService matchService;
    private final EventPublisher eventPublisher;
    private final AlertSubscriptionRepository alertSubscriptionRepository;

    public MatchFetchJob(FootystatsClient footystatsClient,
                         MatchService matchService,
                         EventPublisher eventPublisher,
                         AlertSubscriptionRepository alertSubscriptionRepository) {
        this.footystatsClient = footystatsClient;
        this.matchService = matchService;
        this.eventPublisher = eventPublisher;
        this.alertSubscriptionRepository = alertSubscriptionRepository;
    }

    @Scheduled(cron = "${scheduler.fetch-cron:-}")
    public void execute() {
        log.info("Starting match fetch job");
        int maxLookAhead = alertSubscriptionRepository.findMaxLookAheadDaysForActiveSubscriptions();
        log.info("Max look-ahead days across active subscriptions: {}", maxLookAhead);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int totalCount = 0;
        for (int offset = 0; offset <= maxLookAhead; offset++) {
            totalCount += fetchForDate(today.plusDays(offset));
        }
        log.info("Match fetch job completed: {} total matches processed across {} days", totalCount, maxLookAhead + 1);
    }

    private int fetchForDate(LocalDate date) {
        try {
            JsonNode response = footystatsClient.fetchTodaysMatches(date);
            JsonNode data = response.path("data");

            if (!data.isArray()) {
                log.warn("No match data returned from API for date={}", date);
                return 0;
            }

            int count = 0;
            for (JsonNode matchNode : data) {
                Match match = mapToMatch(matchNode);
                Match saved = matchService.upsertMatch(match);
                count++;

                eventPublisher.publishMatchUpdated(
                        saved.getId(),
                        saved.getHomeTeam(),
                        saved.getAwayTeam(),
                        saved.getStatus(),
                        saved.getKickoffUtc().toString()
                );
            }

            log.info("Fetched {} matches for date={}", count, date);
            return count;
        } catch (Exception e) {
            log.error("Match fetch failed for date={}: {}", date, e.getMessage(), e);
            return 0;
        }
    }

    private Match mapToMatch(JsonNode node) {
        Match match = new Match();
        match.setFsMatchId(node.path("id").asLong());
        match.setHomeTeam(node.path("homeTeam").path("cleanName").asText(
                node.path("home_name").asText("Unknown")));
        match.setAwayTeam(node.path("awayTeam").path("cleanName").asText(
                node.path("away_name").asText("Unknown")));
        match.setStatus(node.path("status").asText("incomplete"));
        match.setLeagueName(node.path("competition").path("name").asText(
                node.path("competition_name").asText(null)));

        long dateUnix = node.path("date_unix").asLong(0);
        if (dateUnix > 0) {
            match.setKickoffUtc(Instant.ofEpochSecond(dateUnix));
        } else {
            match.setKickoffUtc(Instant.now());
        }

        // Score (may be null for incomplete matches)
        if (node.has("homeGoalCount")) {
            match.setHomeGoals(node.path("homeGoalCount").asInt());
            match.setAwayGoals(node.path("awayGoalCount").asInt());
        }

        match.setRawJson(node.toString());
        return match;
    }
}
