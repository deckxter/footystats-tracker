package com.tracker.api;

import com.tracker.domain.AlertSubscription;
import com.tracker.domain.ChannelType;
import com.tracker.repository.AlertSubscriptionRepository;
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
@RequestMapping("/api/alerts")
@Tag(name = "Alerts", description = "Alert subscriptions")
public class AlertController {

    private final AlertSubscriptionRepository alertSubscriptionRepository;
    private final TrackedTeamRepository trackedTeamRepository;

    public AlertController(AlertSubscriptionRepository alertSubscriptionRepository,
                           TrackedTeamRepository trackedTeamRepository) {
        this.alertSubscriptionRepository = alertSubscriptionRepository;
        this.trackedTeamRepository = trackedTeamRepository;
    }

    @GetMapping
    @Operation(
            summary = "List active subscriptions",
            description = "Returns all alert subscriptions that are currently active.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "List of active subscriptions (may be empty)")
            }
    )
    public List<AlertSubscription> getSubscriptions() {
        return alertSubscriptionRepository.findByActiveTrue();
    }

    @PostMapping("/subscribe")
    @Operation(
            summary = "Subscribe to alerts",
            description = "Create a new alert subscription for a tracked team. "
                    + "You will receive notifications on the specified channel when the team has an upcoming match.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Subscription created successfully"),
                    @ApiResponse(responseCode = "400", description = "Invalid channel type"),
                    @ApiResponse(responseCode = "404", description = "Tracked team not found")
            }
    )
    public ResponseEntity<?> subscribe(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Subscription details",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "Telegram subscription",
                                            value = "{\"teamId\": 1, \"channelType\": \"TELEGRAM\", \"destination\": \"123456789\", \"lookAheadDays\": 0}"
                                    ),
                                    @ExampleObject(
                                            name = "Email subscription with look-ahead",
                                            value = "{\"teamId\": 1, \"channelType\": \"EMAIL\", \"destination\": \"fan@example.com\", \"lookAheadDays\": 3}"
                                    )
                            }
                    )
            )
            @RequestBody Map<String, Object> body) {
        Integer teamId = (Integer) body.get("teamId");
        String channelTypeStr = (String) body.getOrDefault("channelType", "TELEGRAM");
        String destination = (String) body.get("destination");

        ChannelType channelType;
        try {
            channelType = ChannelType.valueOf(channelTypeStr);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("Invalid channelType: " + channelTypeStr);
        }

        int lookAheadDays = 0;
        Object lookAheadRaw = body.get("lookAheadDays");
        if (lookAheadRaw instanceof Number) {
            lookAheadDays = ((Number) lookAheadRaw).intValue();
        }
        if (lookAheadDays < 0 || lookAheadDays > 7) {
            return ResponseEntity.badRequest().body("lookAheadDays must be between 0 and 7");
        }

        final int finalLookAheadDays = lookAheadDays;
        return trackedTeamRepository.findById(teamId)
                .map(team -> {
                    AlertSubscription sub = new AlertSubscription();
                    sub.setChannelType(channelType);
                    sub.setDestination(destination);
                    sub.setTeam(team);
                    sub.setActive(true);
                    sub.setLookAheadDays(finalLookAheadDays);
                    sub.setCreatedAt(Instant.now());
                    return ResponseEntity.ok(alertSubscriptionRepository.save(sub));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Unsubscribe from alerts",
            description = "Delete an alert subscription by its ID.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Subscription deleted successfully"),
                    @ApiResponse(responseCode = "404", description = "Subscription not found")
            }
    )
    public ResponseEntity<Void> unsubscribe(
            @Parameter(description = "Subscription ID", example = "1")
            @PathVariable Integer id) {
        if (!alertSubscriptionRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        alertSubscriptionRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
