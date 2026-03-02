package com.tracker.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Entity
@Table(name = "sent_notification",
       uniqueConstraints = @UniqueConstraint(
               name = "uq_sent_notification_daily",
               columnNames = {"match_id", "subscription_id", "sent_date"}))
public class SentNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "match_id", nullable = false)
    private Integer matchId;

    @Column(name = "subscription_id", nullable = false)
    private Integer subscriptionId;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "sent_date", nullable = false)
    private LocalDate sentDate;

    public SentNotification() {}

    public SentNotification(Integer matchId, Integer subscriptionId) {
        this.matchId = matchId;
        this.subscriptionId = subscriptionId;
        this.sentAt = Instant.now();
        this.sentDate = LocalDate.now(ZoneOffset.UTC);
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getMatchId() { return matchId; }
    public void setMatchId(Integer matchId) { this.matchId = matchId; }

    public Integer getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(Integer subscriptionId) { this.subscriptionId = subscriptionId; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }

    public LocalDate getSentDate() { return sentDate; }
    public void setSentDate(LocalDate sentDate) { this.sentDate = sentDate; }
}
