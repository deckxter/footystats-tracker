package com.tracker.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "alert_subscription")
@Schema(description = "A subscription that sends alerts when a tracked team plays")
public class AlertSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Subscription ID", example = "1")
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel_type", nullable = false, length = 20)
    @Schema(description = "Notification channel", example = "TELEGRAM")
    private ChannelType channelType = ChannelType.TELEGRAM;

    @Column(nullable = false, length = 255)
    @Schema(description = "Channel-specific destination (e.g. Telegram chat ID or email address)", example = "123456789")
    private String destination;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    @Schema(description = "The tracked team this subscription is for")
    private TrackedTeam team;

    @Column(nullable = false)
    @Schema(description = "Whether this subscription is currently active", example = "true")
    private Boolean active = true;

    @Column(name = "look_ahead_days", nullable = false)
    @Schema(description = "How many days ahead to send notifications (0 = match day only, up to 7)", example = "0")
    private Integer lookAheadDays = 0;

    @Column(name = "created_at")
    @Schema(description = "Timestamp when the subscription was created", example = "2025-03-10T12:00:00Z")
    private Instant createdAt;

    // Getters and setters

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public ChannelType getChannelType() { return channelType; }
    public void setChannelType(ChannelType channelType) { this.channelType = channelType; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public TrackedTeam getTeam() { return team; }
    public void setTeam(TrackedTeam team) { this.team = team; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public Integer getLookAheadDays() { return lookAheadDays; }
    public void setLookAheadDays(Integer lookAheadDays) { this.lookAheadDays = lookAheadDays; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
