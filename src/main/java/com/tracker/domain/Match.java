package com.tracker.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "match")
@Schema(description = "A football match with live or final score data")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Internal match ID", example = "42")
    private Integer id;

    @Column(name = "fs_match_id", unique = true, nullable = false)
    @Schema(description = "FootyStats external match ID", example = "123456")
    private Long fsMatchId;

    @Column(name = "home_team", nullable = false, length = 100)
    @Schema(description = "Home team name", example = "Arsenal")
    private String homeTeam;

    @Column(name = "away_team", nullable = false, length = 100)
    @Schema(description = "Away team name", example = "Chelsea")
    private String awayTeam;

    @Column(name = "home_goals")
    @Schema(description = "Goals scored by the home team", example = "2")
    private Integer homeGoals;

    @Column(name = "away_goals")
    @Schema(description = "Goals scored by the away team", example = "1")
    private Integer awayGoals;

    @Column(nullable = false, length = 20)
    @Schema(description = "Match status", example = "complete")
    private String status;

    @Column(name = "kickoff_utc", nullable = false)
    @Schema(description = "Kickoff time in UTC", example = "2025-03-15T15:00:00Z")
    private Instant kickoffUtc;

    @Column(name = "league_name", length = 100)
    @Schema(description = "League or competition name", example = "Premier League")
    private String leagueName;

    @Column(name = "raw_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    @Schema(description = "Raw JSON response from FootyStats API", hidden = true)
    private String rawJson;

    @Column(name = "fetched_at")
    @Schema(description = "Timestamp when this match data was fetched", example = "2025-03-15T16:30:00Z")
    private Instant fetchedAt;

    @Column(name = "updated_at")
    @Schema(description = "Timestamp of the last update", example = "2025-03-15T17:00:00Z")
    private Instant updatedAt;

    // Getters and setters

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Long getFsMatchId() { return fsMatchId; }
    public void setFsMatchId(Long fsMatchId) { this.fsMatchId = fsMatchId; }

    public String getHomeTeam() { return homeTeam; }
    public void setHomeTeam(String homeTeam) { this.homeTeam = homeTeam; }

    public String getAwayTeam() { return awayTeam; }
    public void setAwayTeam(String awayTeam) { this.awayTeam = awayTeam; }

    public Integer getHomeGoals() { return homeGoals; }
    public void setHomeGoals(Integer homeGoals) { this.homeGoals = homeGoals; }

    public Integer getAwayGoals() { return awayGoals; }
    public void setAwayGoals(Integer awayGoals) { this.awayGoals = awayGoals; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getKickoffUtc() { return kickoffUtc; }
    public void setKickoffUtc(Instant kickoffUtc) { this.kickoffUtc = kickoffUtc; }

    public String getLeagueName() { return leagueName; }
    public void setLeagueName(String leagueName) { this.leagueName = leagueName; }

    public String getRawJson() { return rawJson; }
    public void setRawJson(String rawJson) { this.rawJson = rawJson; }

    public Instant getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Instant fetchedAt) { this.fetchedAt = fetchedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
