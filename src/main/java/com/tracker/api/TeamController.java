package com.tracker.api;

import com.tracker.domain.TrackedTeam;
import com.tracker.repository.TrackedTeamRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teams")
@Tag(name = "Teams", description = "Tracked teams management")
public class TeamController {

    private final TrackedTeamRepository trackedTeamRepository;

    public TeamController(TrackedTeamRepository trackedTeamRepository) {
        this.trackedTeamRepository = trackedTeamRepository;
    }

    @GetMapping("/tracked")
    @Operation(
            summary = "List tracked teams",
            description = "Returns all teams currently being tracked for match alerts.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "List of tracked teams (may be empty)")
            }
    )
    public List<TrackedTeam> getTrackedTeams() {
        return trackedTeamRepository.findAll();
    }

    @PostMapping("/track")
    @Operation(
            summary = "Track a team",
            description = "Add a team to the tracking list. The team name should match FootyStats naming.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Team successfully tracked")
            }
    )
    public TrackedTeam trackTeam(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Team to track",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Track Arsenal",
                                    value = "{\"teamName\": \"Arsenal\"}"
                            )
                    )
            )
            @RequestBody Map<String, String> body) {
        TrackedTeam team = new TrackedTeam();
        team.setTeamName(body.get("teamName"));
        team.setCreatedAt(Instant.now());
        return trackedTeamRepository.save(team);
    }

    @DeleteMapping("/track/{id}")
    @Operation(
            summary = "Untrack a team",
            description = "Remove a team from the tracking list by its ID.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Team successfully untracked"),
                    @ApiResponse(responseCode = "404", description = "Tracked team not found")
            }
    )
    public ResponseEntity<Void> untrackTeam(
            @Parameter(description = "Tracked team ID", example = "1")
            @PathVariable Integer id) {
        if (!trackedTeamRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        trackedTeamRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
