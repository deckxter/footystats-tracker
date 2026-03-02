package com.tracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.tracker.config.FootystatsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
public class FootystatsClient {

    private static final Logger log = LoggerFactory.getLogger(FootystatsClient.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final RestClient restClient;
    private final FootystatsProperties properties;

    public FootystatsClient(FootystatsProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .build();
    }

    public JsonNode fetchTodaysMatches() {
        return fetchTodaysMatches(LocalDate.now());
    }

    public JsonNode fetchTodaysMatches(LocalDate date) {
        String dateStr = date.format(DATE_FMT);
        log.info("Fetching matches for date={}", dateStr);

        return restClient.get()
                .uri("/todays-matches?key={key}&date={date}", properties.getApiKey(), dateStr)
                .retrieve()
                .body(JsonNode.class);
    }
}
