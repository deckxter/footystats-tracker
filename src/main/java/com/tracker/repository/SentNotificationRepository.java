package com.tracker.repository;

import com.tracker.domain.SentNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface SentNotificationRepository extends JpaRepository<SentNotification, Integer> {

    boolean existsByMatchIdAndSubscriptionId(Integer matchId, Integer subscriptionId);

    boolean existsByMatchIdAndSubscriptionIdAndSentDate(Integer matchId, Integer subscriptionId, LocalDate sentDate);
}
