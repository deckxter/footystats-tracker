package com.tracker.service;

import com.tracker.domain.Match;
import com.tracker.repository.MatchRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Service
public class MatchService {

    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @Cacheable(value = "todaysMatches")
    public List<Match> getTodaysMatches() {
        Instant startOfDay = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endOfDay = startOfDay.plusSeconds(86400);
        return matchRepository.findByKickoffUtcBetweenOrderByKickoffUtcAsc(startOfDay, endOfDay);
    }

    public Optional<Match> getMatchById(Integer id) {
        return matchRepository.findById(id);
    }

    @CacheEvict(value = "todaysMatches", allEntries = true)
    public Match upsertMatch(Match match) {
        Optional<Match> existing = matchRepository.findByFsMatchId(match.getFsMatchId());
        if (existing.isPresent()) {
            Match e = existing.get();
            e.setHomeTeam(match.getHomeTeam());
            e.setAwayTeam(match.getAwayTeam());
            e.setHomeGoals(match.getHomeGoals());
            e.setAwayGoals(match.getAwayGoals());
            e.setStatus(match.getStatus());
            e.setKickoffUtc(match.getKickoffUtc());
            e.setLeagueName(match.getLeagueName());
            e.setRawJson(match.getRawJson());
            e.setUpdatedAt(Instant.now());
            return matchRepository.save(e);
        }
        match.setFetchedAt(Instant.now());
        match.setUpdatedAt(Instant.now());
        return matchRepository.save(match);
    }

    @CacheEvict(value = "todaysMatches", allEntries = true)
    public void evictCache() {
        // triggered by annotation
    }
}
