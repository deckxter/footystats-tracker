package com.tracker.api;

import com.tracker.domain.Match;
import com.tracker.service.MatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
@Tag(name = "Matches", description = "Today's football matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @GetMapping("/today")
    @Operation(
            summary = "Get today's matches",
            description = "Returns all matches scheduled for today. Results are cached for 15 minutes.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "List of today's matches (may be empty)")
            }
    )
    public List<Match> getTodaysMatches() {
        return matchService.getTodaysMatches();
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get match by ID",
            description = "Returns a single match by its internal database ID.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Match found"),
                    @ApiResponse(responseCode = "404", description = "Match not found")
            }
    )
    public ResponseEntity<Match> getMatch(
            @Parameter(description = "Internal match ID", example = "42")
            @PathVariable Integer id) {
        return matchService.getMatchById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
