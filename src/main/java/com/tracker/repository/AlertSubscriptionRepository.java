package com.tracker.repository;

import com.tracker.domain.AlertSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AlertSubscriptionRepository extends JpaRepository<AlertSubscription, Integer> {

    List<AlertSubscription> findByTeamIdAndActiveTrue(Integer teamId);

    List<AlertSubscription> findByActiveTrue();

    @Query("SELECT COALESCE(MAX(a.lookAheadDays), 0) FROM AlertSubscription a WHERE a.active = true")
    int findMaxLookAheadDaysForActiveSubscriptions();
}
