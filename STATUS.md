# FootyStats Tracker — Status

**Last updated:** 2026-03-01

---

## Current State

All application code is written and **compiles cleanly** (`./gradlew clean build -x test` passes). **Not yet deployed to Heroku.** Not yet tested locally (needs `docker compose up -d` then `bootRun`). No git commits yet — initial commit is the next step.

All three Heroku first-party add-ons are now fully supported:
- **Apache Kafka on Heroku** — `KAFKA_URL` auto-parsed, SSL auto-detected, consumer group IDs prefixed
- **Heroku Postgres** — `JDBC_DATABASE_URL` with Flyway migrations
- **Heroku Key-Value Store (Redis)** — `rediss://` TLS handled, caching enabled by default

Local dev mirrors production: docker-compose runs Kafka (KRaft), Postgres, and Redis.

**Stack:** Spring Boot 3.3.5 / Java 21 / Gradle 8.10 / PostgreSQL 16 / Flyway V4 / Apache Kafka 3.7 (KRaft) / Redis 7

---

## Build Order Progress

| Day | Task | Heroku Services | Status |
|-----|------|-----------------|--------|
| 1 | Create Spring Boot project, deploy to Heroku, add Postgres, run Flyway | Dyno, Postgres, CLI, Git deploy | **IN PROGRESS** — code done, not deployed |
| 2 | Build MatchFetchJob + REST API, add Redis caching | Worker dyno, Redis, Scheduler | **CODE DONE** — written during scaffold |
| 3 | Add event-driven messaging (Kafka + RabbitMQ strategy) | Apache Kafka on Heroku, Spring Kafka/AMQP | **CODE DONE** — refactored to broker strategy pattern |
| 4 | Add Thymeleaf UI (3 pages), notification alerts (Telegram) | Telegram Bot API | **CODE DONE** — refactored from email to strategy pattern |
| 5 | Add Papertrail, polish, test full loop end-to-end | Papertrail, Review Apps | NOT STARTED |

> All application code was scaffolded in one session. Notification system uses a strategy pattern (Telegram first). Messaging layer uses Kafka everywhere (Heroku + local dev via KRaft). RabbitMQ remains as an alternative behind `@ConditionalOnProperty`.

---

## What Exists

### Java Files (27)

| Package | File | Purpose |
|---------|------|---------|
| `com.tracker` | `TrackerApplication.java` | Main entry point (excludes Redis/Rabbit/Kafka auto-config) |
| `config` | `FootystatsProperties.java` | API key + base URL config binding |
| `config` | `RedisConfig.java` | Redis cache config (default on) — handles `rediss://` TLS for Heroku Key-Value Store |
| `domain` | `Match.java` | JPA entity — matches from FootyStats |
| `domain` | `TrackedTeam.java` | JPA entity — user-tracked teams |
| `domain` | `AlertSubscription.java` | JPA entity — alert subscriptions (channelType + destination + lookAheadDays) |
| `domain` | `ChannelType.java` | Enum: TELEGRAM, EMAIL |
| `domain` | `SentNotification.java` | JPA entity — daily dedup tracking for sent alerts (per match+subscription+date) |
| `repository` | `MatchRepository.java` | Match queries (by date, status, fs_match_id) |
| `repository` | `TrackedTeamRepository.java` | Tracked team queries |
| `repository` | `AlertSubscriptionRepository.java` | Alert subscription queries |
| `repository` | `SentNotificationRepository.java` | Dedup check: `existsByMatchIdAndSubscriptionIdAndSentDate()` (daily) |
| `service` | `FootystatsClient.java` | HTTP client for `/todays-matches` API |
| `service` | `MatchService.java` | Business logic + `@Cacheable` (Redis when enabled, no-op otherwise) |
| `notification` | `NotificationChannel.java` | Strategy interface: `getType()`, `send()` |
| `notification` | `TelegramChannel.java` | Telegram Bot API implementation |
| `notification` | `NotificationRouter.java` | Dispatches by ChannelType to correct channel |
| `messaging` | `EventPublisher.java` | Publisher **interface** (implemented per broker) |
| `messaging` | `Topics.java` | Topic name constants (`match.updated`, `alert.trigger`) |
| `messaging` | `AlertHandler.java` | Shared logic: match.updated → skip terminal/past → per-sub lookAheadDays window → daily dedup → timing text → publish alerts |
| `messaging` | `NotificationHandler.java` | Shared logic: alert.trigger → NotificationRouter |
| `messaging.kafka` | `KafkaBrokerConfig.java` | Kafka setup — auto-parses KAFKA_URL, auto-detects SSL, prefixes group IDs |
| `messaging.kafka` | `KafkaEventPublisher.java` | Publishes via KafkaTemplate (with topic prefix) |
| `messaging.kafka` | `KafkaAlertConsumer.java` | @KafkaListener → AlertHandler |
| `messaging.kafka` | `KafkaNotificationConsumer.java` | @KafkaListener → NotificationHandler |
| `messaging.rabbit` | `RabbitBrokerConfig.java` | RabbitMQ setup (exchange, queues, bindings) |
| `messaging.rabbit` | `RabbitEventPublisher.java` | Publishes via RabbitTemplate |
| `messaging.rabbit` | `RabbitAlertConsumer.java` | @RabbitListener → AlertHandler |
| `messaging.rabbit` | `RabbitNotificationConsumer.java` | @RabbitListener → NotificationHandler |
| `job` | `MatchFetchJob.java` | Fetches matches for today + up to N look-ahead days, upserts, publishes events |
| `job` | `WorkerRunner.java` | Worker dyno entry point (`@Profile("worker")`) |
| `api` | `MatchController.java` | REST: `/api/matches/today`, `/api/matches/{id}` |
| `api` | `TeamController.java` | REST: `/api/teams/tracked`, track/untrack |
| `api` | `AlertController.java` | REST: `/api/alerts`, subscribe/unsubscribe |
| `web` | `DashboardController.java` | Thymeleaf: `/`, `/track`, `/alerts` |

### Configuration Files

| File | Purpose |
|------|---------|
| `build.gradle.kts` | Dependencies (web, JPA, Redis, AMQP, Kafka, actuator, springdoc) |
| `settings.gradle.kts` | Project name |
| `Procfile` | Heroku web + worker dyno commands |
| `system.properties` | Java 21 for Heroku |
| `docker-compose.yml` | Local dev: Postgres (5433), Redis (6380), Kafka KRaft (9092) |
| `.gitignore` | Gradle, IDE, OS, env files |
| `application.yml` | Main config (DB, Kafka via KAFKA_URL, Redis enabled by default, Telegram, actuator, springdoc) |
| `application-local.yml` | Local dev overrides (debug logging, Kafka at WARN) |
| `application-worker.yml` | Worker profile (web-application-type: none) |

### Database

| Migration | Tables | Changes |
|-----------|--------|---------|
| `V1__create_tables.sql` | `match`, `tracked_team`, `alert_subscription` | 4 indexes |
| `V2__add_channel_type.sql` | — | Adds `channel_type`, renames `email` to `destination` |
| `V3__create_sent_notification.sql` | `sent_notification` | Dedup table — original permanent dedup |
| `V4__add_look_ahead_and_daily_dedup.sql` | — | Adds `look_ahead_days` to subscriptions, `sent_date` to dedup table, changes constraint to `UNIQUE(match_id, subscription_id, sent_date)` for daily dedup |

### Messaging Architecture (Broker Strategy Pattern)

```
EventPublisher (interface)
├── KafkaEventPublisher   ← BROKER_TYPE=kafka (default — Heroku + local)
└── RabbitEventPublisher  ← BROKER_TYPE=rabbit (alternative)

AlertHandler / NotificationHandler (shared business logic)
├── Kafka*Consumer   ← @KafkaListener
└── Rabbit*Consumer  ← @RabbitListener
```

Kafka is used everywhere (Heroku + local dev via docker-compose KRaft). `KAFKA_URL` is auto-parsed — no manual `KAFKA_BOOTSTRAP_SERVERS` needed. Consumer group IDs are prefixed with `KAFKA_PREFIX` for Heroku multi-tenant compliance.

To add a new broker: add a `broker.type` value + implement `EventPublisher` + add listener classes.

### Notification Architecture (Channel Strategy Pattern)

```
NotificationHandler → NotificationRouter → Map<ChannelType, NotificationChannel>
                                               ├── TELEGRAM → TelegramChannel
                                               └── EMAIL    → (future)
```

To add a new channel: add an enum value to `ChannelType` + create a `@Component implements NotificationChannel`.

### Thymeleaf Templates

| Template | Route | Description |
|----------|-------|-------------|
| `dashboard.html` | `/` | Today's matches table, highlights tracked teams |
| `track.html` | `/track` | Add/remove tracked teams |
| `alerts.html` | `/alerts` | Manage alert subscriptions (channel type + destination) |

### API Documentation

| Feature | Details |
|---------|---------|
| Library | springdoc-openapi 2.6.0 |
| Swagger UI | `/swagger-ui.html` |
| OpenAPI spec | `/v3/api-docs` |
| Annotations | `@Tag` on 3 controllers, `@Operation` + `@ApiResponse` on 8 endpoints, `@Schema` on all domain entities |
| Request examples | `@RequestBody` + `@ExampleObject` on POST endpoints (Map-based bodies) |
| Postman collection | `docs/postman/FootyStats_Tracker.postman_collection.json` — 8 requests, 3 folders, full Markdown docs |
| Postman environment | `docs/postman/FootyStats_Tracker.postman_environment.json` — `baseUrl`, `teamId`, `matchId`, `subscriptionId` |

---

## Heroku Config Vars

| Variable | Purpose |
|----------|---------|
| `TELEGRAM_BOT_TOKEN` | Manual — from @BotFather |
| `FOOTYSTATS_API_KEY` | Manual — FootyStats API key |
| `JDBC_DATABASE_URL` | Auto — Heroku Postgres |
| `KAFKA_URL` | Auto — Apache Kafka on Heroku (auto-parsed, no manual transformation) |
| `KAFKA_PREFIX` | Auto — Apache Kafka on Heroku (prefixes topics + consumer group IDs) |
| `KAFKA_TRUSTED_CERT` | Auto — Apache Kafka on Heroku |
| `KAFKA_CLIENT_CERT` | Auto — Apache Kafka on Heroku |
| `KAFKA_CLIENT_CERT_KEY` | Auto — Apache Kafka on Heroku |
| `REDIS_URL` | Auto — Heroku Key-Value Store (supports `rediss://` TLS) |
| `BROKER_TYPE` | Optional — `kafka` (default) or `rabbit` |
| `CACHE_TYPE` | Optional — `redis` (default) or `none` to disable |
| `CLOUDAMQP_URL` | **(rabbit only)** Auto — CloudAMQP |

**Zero manual Kafka config vars needed.** All Kafka env vars (`KAFKA_URL`, `KAFKA_PREFIX`, certs) are auto-set by the add-on. The app parses `KAFKA_URL` at startup to extract bootstrap servers and detect SSL.

---

## Docs Structure

```
docs/
├── DESIGN.md                          # Full MVP design document
├── USE-CASE-FLOW.md                   # End-to-end use cases with full component flow
├── heroku-architect/
│   └── LEARNING-TRACKER.md            # Exam prep: 6 domains, 60+ topics, resources
└── postman/
    ├── FootyStats_Tracker.postman_collection.json    # Import into Postman
    └── FootyStats_Tracker.postman_environment.json   # "FootyStats Tracker - Local" env
```

---

## What's Next

1. **Local test** — `docker compose up -d` → `./gradlew bootRun --args='--spring.profiles.active=local'` → verify health, Swagger UI, Flyway migration, Kafka connectivity, Redis caching
2. **Initial git commit** — everything compiles (`./gradlew clean build -x test` passes), ready to commit
3. **Heroku setup** — create app, add Postgres + Apache Kafka on Heroku + Heroku Key-Value Store (Redis)
4. **Create Kafka topics on Heroku** — `heroku kafka:topics:create match.updated --partitions 8` + `alert.trigger`
5. **First deploy** — `git push heroku main`, verify on Heroku
6. **Add Papertrail** — centralized logging
7. **End-to-end test** — worker fetches matches → Kafka → alerts → Telegram notification
8. **Review Apps** (optional) — PR-based ephemeral environments

---

## How to Run (Local)

```bash
# 1. Start dependencies (Postgres + Kafka + Redis)
docker compose up -d

# 2. Run web dyno (uses Kafka + Redis from docker-compose)
./gradlew bootRun --args='--spring.profiles.active=local'

# 2b. Without Redis caching
CACHE_TYPE=none ./gradlew bootRun --args='--spring.profiles.active=local'

# 3. Run worker (separate terminal)
./gradlew bootRun --args='--spring.profiles.active=local,worker'

# 4. Verify
curl http://localhost:8080/actuator/health
open http://localhost:8080/swagger-ui.html
open http://localhost:8080/

# 5. Check Kafka topics (auto-created locally)
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

> **Note:** Local dev uses the same Kafka broker as Heroku (KRaft mode, single node). `KAFKA_URL` is empty locally so `KafkaBrokerConfig` defaults to `localhost:9092` with PLAINTEXT. Redis caching is enabled by default — both docker-compose and Heroku provide Redis.

---

## Session Log

| Date | What was done |
|------|---------------|
| 2026-02-23 | Designed MVP (DESIGN.md), created project directory |
| 2026-02-24 | Full scaffold: 15 Java files, 3 configs, Flyway V1, docker-compose, Procfile, Thymeleaf templates, OpenAPI/Swagger, Heroku Architect learning tracker |
| 2026-02-24 | Refactored notifications: replaced SendGrid email with strategy pattern (Telegram first). Added ChannelType enum, NotificationChannel interface, TelegramChannel, NotificationRouter, NotificationConsumer. Removed EmailService, EmailConsumer, spring-boot-starter-mail. Added Flyway V2 migration. |
| 2026-02-24 | Made Redis caching optional: disabled by default (`CACHE_TYPE=none`), enable with `CACHE_TYPE=redis`. Excluded Redis auto-config from main app class, made RedisConfig conditional. App works without Redis — `@Cacheable` becomes no-op. |
| 2026-02-24 | Refactored messaging to broker strategy pattern: Kafka (default for Heroku) + RabbitMQ (local dev). EventPublisher is now an interface. Business logic extracted to AlertHandler/NotificationHandler. Broker-specific publishers and consumers in `messaging/kafka/` and `messaging/rabbit/` subpackages. Toggle via `BROKER_TYPE` env var. Heroku Kafka SSL supported via PEM-based stores. |
| 2026-02-24 | **Kafka-everywhere + Heroku service compatibility.** (1) Replaced RabbitMQ with Kafka KRaft in docker-compose — local dev now mirrors production. (2) `KafkaBrokerConfig` auto-parses `KAFKA_URL` (strips `kafka+ssl://`, auto-detects SSL) — no manual `KAFKA_BOOTSTRAP_SERVERS` needed. (3) `RedisConfig` handles `rediss://` TLS URLs with disabled peer verification for Heroku's self-signed certs. (4) Redis caching enabled by default (`CACHE_TYPE=redis`). (5) Removed `broker.type: rabbit` from `application-local.yml`. (6) Consumer group IDs prefixed with `KAFKA_PREFIX` for Heroku multi-tenant compliance. (7) `RabbitBrokerConfig` reads `CLOUDAMQP_URL` directly instead of `spring.rabbitmq.addresses`. |
| 2026-02-25 | **Swagger/OpenAPI documentation improvements.** (1) Added `@Schema` with descriptions + examples on all domain entity fields (`Match`, `TrackedTeam`, `AlertSubscription`, `ChannelType`). `rawJson` hidden from docs. (2) Enhanced all 8 controller endpoints with `@Operation(description)`, `@ApiResponse` per status code, `@Parameter` on path variables. (3) Added `@io.swagger.v3.oas.annotations.parameters.RequestBody` with `@ExampleObject` on both POST endpoints (Map-based bodies). (4) Created Postman collection (`docs/postman/`) with 8 requests in 3 folders, full Markdown docs per endpoint (params, request/response examples, status codes), and test scripts that auto-chain IDs. Created companion environment file with `baseUrl`, `teamId`, `matchId`, `subscriptionId` variables. |
| 2026-02-28 | **Use case documentation.** Created `docs/USE-CASE-FLOW.md` with two end-to-end use cases: (1) "Barcelona juega hoy" — full flow touching all 11 components (Scheduler → Worker → FootyStats API → Postgres → Redis → Kafka × 2 topics → AlertHandler → NotificationRouter → Telegram → Web Dyno → Papertrail). (2) "Radar diario de Real Madrid" — shows the system as an automated daily monitor: one-time setup, then automatic notifications every day the team plays. Includes weekly example, detailed flow for match-day, and current limitation (today-only, no future calendar). |
| 2026-03-01 | **Notification dedup & status filtering.** Fixed AlertHandler sending ~612 duplicate notifications/hour. (1) Added status filter: `complete`/`canceled` matches skip notification entirely — early return with debug log. (2) Added `sent_notification` dedup table (Flyway V3) with `UNIQUE(match_id, subscription_id)` — each match triggers only one alert per subscription. (3) New JPA entity `SentNotification` + repository with `existsByMatchIdAndSubscriptionId()`. (4) AlertHandler now checks dedup table before publishing `alert.trigger`, saves record after. Old records left in table intentionally (tiny, self-deduping by match ID, no cleanup needed). |
| 2026-03-01 | **Upcoming matches look-ahead (up to 7 days).** (1) Added per-subscription `lookAheadDays` setting (0-7, default 0) to `AlertSubscription`. (2) Changed dedup from permanent to daily — `sent_date DATE` column added to `sent_notification`, constraint changed to `UNIQUE(match_id, subscription_id, sent_date)` so the same match can re-notify daily. (3) `MatchFetchJob` now queries `MAX(lookAheadDays)` across active subscriptions and fetches matches for today + N future days, with per-date error isolation. (4) `AlertHandler` computes `daysUntilMatch`, skips past matches, respects per-subscription look-ahead window, adds timing text ("today"/"tomorrow"/"in N days"), wraps dedup save in `DataIntegrityViolationException` catch for concurrent consumers. (5) `AlertController` validates `lookAheadDays` (0-7) on subscribe. (6) `alerts.html` shows "Look Ahead" column and dropdown in subscribe form. (7) Flyway V4 migration handles schema changes with backfill. Backward compatible — `lookAheadDays=0` behaves identically to before. |
