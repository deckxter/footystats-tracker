package com.tracker.messaging;

import com.tracker.domain.AlertSubscription;
import com.tracker.domain.SentNotification;
import com.tracker.domain.TrackedTeam;
import com.tracker.repository.AlertSubscriptionRepository;
import com.tracker.repository.SentNotificationRepository;
import com.tracker.repository.TrackedTeamRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class AlertHandler {

    private static final Logger log = LoggerFactory.getLogger(AlertHandler.class);
    private static final Set<String> TERMINAL_STATUSES = Set.of("complete", "canceled");

    private final TrackedTeamRepository trackedTeamRepository;
    private final AlertSubscriptionRepository alertSubscriptionRepository;
    private final SentNotificationRepository sentNotificationRepository;
    private final EventPublisher eventPublisher;

    public AlertHandler(TrackedTeamRepository trackedTeamRepository,
                        AlertSubscriptionRepository alertSubscriptionRepository,
                        SentNotificationRepository sentNotificationRepository,
                        EventPublisher eventPublisher) {
        this.trackedTeamRepository = trackedTeamRepository;
        this.alertSubscriptionRepository = alertSubscriptionRepository;
        this.sentNotificationRepository = sentNotificationRepository;
        this.eventPublisher = eventPublisher;
    }

    public void handleMatchUpdated(Map<String, Object> payload) {
        Integer matchId = (Integer) payload.get("matchId");
        String homeTeam = (String) payload.get("homeTeam");
        String awayTeam = (String) payload.get("awayTeam");
        String status = (String) payload.get("status");
        String kickoff = (String) payload.get("kickoff");

        log.info("Handling match.updated: {} vs {} [{}]", homeTeam, awayTeam, status);

        if (TERMINAL_STATUSES.contains(status)) {
            log.debug("Skipping notification for {} vs {} — match status is '{}'", homeTeam, awayTeam, status);
            return;
        }

        LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);
        long daysUntilMatch = computeDaysUntilMatch(kickoff, todayUtc);

        if (daysUntilMatch < 0) {
            log.debug("Skipping notification for {} vs {} — match is in the past", homeTeam, awayTeam);
            return;
        }

        String timing = formatTiming(daysUntilMatch);

        List<TrackedTeam> allTracked = trackedTeamRepository.findAll();
        for (TrackedTeam tracked : allTracked) {
            String name = tracked.getTeamName().toLowerCase();
            if (homeTeam.toLowerCase().contains(name) || awayTeam.toLowerCase().contains(name)) {
                String summary = String.format("%s vs %s — %s %s (kickoff: %s)",
                        homeTeam, awayTeam, status, timing, kickoff);
                List<AlertSubscription> subs = alertSubscriptionRepository.findByTeamIdAndActiveTrue(tracked.getId());
                for (AlertSubscription sub : subs) {
                    if (daysUntilMatch > sub.getLookAheadDays()) {
                        log.debug("Match {} is {} days away, beyond subscription {} look-ahead of {} — skipping",
                                matchId, daysUntilMatch, sub.getId(), sub.getLookAheadDays());
                        continue;
                    }
                    if (sentNotificationRepository.existsByMatchIdAndSubscriptionIdAndSentDate(
                            matchId, sub.getId(), todayUtc)) {
                        log.debug("Already notified subscription {} for match {} today — skipping",
                                sub.getId(), matchId);
                        continue;
                    }
                    eventPublisher.publishAlertTrigger(
                            sub.getChannelType().name(), sub.getDestination(),
                            tracked.getTeamName(), summary);
                    try {
                        sentNotificationRepository.save(new SentNotification(matchId, sub.getId()));
                    } catch (DataIntegrityViolationException e) {
                        log.debug("Concurrent dedup for match {} / subscription {} — already sent", matchId, sub.getId());
                    }
                }
            }
        }
    }

    private long computeDaysUntilMatch(String kickoff, LocalDate todayUtc) {
        try {
            Instant kickoffInstant = Instant.parse(kickoff);
            LocalDate kickoffDate = kickoffInstant.atZone(ZoneOffset.UTC).toLocalDate();
            return ChronoUnit.DAYS.between(todayUtc, kickoffDate);
        } catch (Exception e) {
            log.warn("Could not parse kickoff '{}', treating as today", kickoff);
            return 0;
        }
    }

    private String formatTiming(long daysUntilMatch) {
        if (daysUntilMatch == 0) return "today";
        if (daysUntilMatch == 1) return "tomorrow";
        return "in " + daysUntilMatch + " days";
    }
}
