package com.tracker.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tracked_team")
@Schema(description = "A team being tracked for match alerts")
public class TrackedTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Internal team ID", example = "1")
    private Integer id;

    @Column(name = "team_name", nullable = false, length = 100)
    @Schema(description = "Team display name", example = "Arsenal")
    private String teamName;

    @Column(name = "fs_team_id")
    @Schema(description = "FootyStats external team ID", example = "9002")
    private Long fsTeamId;

    @Column(name = "created_at")
    @Schema(description = "Timestamp when tracking was enabled", example = "2025-03-10T12:00:00Z")
    private Instant createdAt;

    // Getters and setters

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getTeamName() { return teamName; }
    public void setTeamName(String teamName) { this.teamName = teamName; }

    public Long getFsTeamId() { return fsTeamId; }
    public void setFsTeamId(Long fsTeamId) { this.fsTeamId = fsTeamId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
