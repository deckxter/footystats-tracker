package com.tracker.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
public class WorkerRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(WorkerRunner.class);

    private final MatchFetchJob matchFetchJob;

    public WorkerRunner(MatchFetchJob matchFetchJob) {
        this.matchFetchJob = matchFetchJob;
    }

    @Override
    public void run(String... args) {
        log.info("Worker dyno started — running initial match fetch");
        matchFetchJob.execute();
        log.info("Initial fetch complete. RabbitMQ listeners active. Worker running.");
        // Worker stays alive via RabbitMQ listener threads (AlertConsumer, EmailConsumer)
    }
}
