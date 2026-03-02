package com.tracker.repository;

import com.tracker.domain.Match;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Integer> {

    Optional<Match> findByFsMatchId(Long fsMatchId);

    List<Match> findByKickoffUtcBetweenOrderByKickoffUtcAsc(Instant start, Instant end);

    List<Match> findByStatusAndKickoffUtcBetween(String status, Instant start, Instant end);
}
