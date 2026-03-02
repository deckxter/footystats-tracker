package com.tracker.web;

import com.tracker.domain.TrackedTeam;
import com.tracker.repository.AlertSubscriptionRepository;
import com.tracker.repository.TrackedTeamRepository;
import com.tracker.service.MatchService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private final MatchService matchService;
    private final TrackedTeamRepository trackedTeamRepository;
    private final AlertSubscriptionRepository alertSubscriptionRepository;

    public DashboardController(MatchService matchService,
                               TrackedTeamRepository trackedTeamRepository,
                               AlertSubscriptionRepository alertSubscriptionRepository) {
        this.matchService = matchService;
        this.trackedTeamRepository = trackedTeamRepository;
        this.alertSubscriptionRepository = alertSubscriptionRepository;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        Set<String> trackedNames = trackedTeamRepository.findAll().stream()
                .map(t -> t.getTeamName().toLowerCase())
                .collect(Collectors.toSet());

        model.addAttribute("matches", matchService.getTodaysMatches());
        model.addAttribute("trackedNames", trackedNames);
        return "dashboard";
    }

    @GetMapping("/track")
    public String trackPage(Model model) {
        model.addAttribute("teams", trackedTeamRepository.findAll());
        return "track";
    }

    @GetMapping("/alerts")
    public String alertsPage(Model model) {
        model.addAttribute("subscriptions", alertSubscriptionRepository.findByActiveTrue());
        model.addAttribute("teams", trackedTeamRepository.findAll());
        return "alerts";
    }
}
