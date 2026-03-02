package com.tracker.repository;

import com.tracker.domain.TrackedTeam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrackedTeamRepository extends JpaRepository<TrackedTeam, Integer> {

    List<TrackedTeam> findByTeamNameContainingIgnoreCase(String teamName);
}
