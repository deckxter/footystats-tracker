# FootyStats Match Tracker — Design Document

**Project:** Heroku Learning MVP
**Created:** 2026-02-23
**Status:** Design Phase

---

## Purpose

A small web application that tracks today's football matches using the FootyStats API. The primary goal is **learning Heroku** by exercising as many platform services as possible — dynos, managed Postgres, Redis, message queues, scheduled jobs, centralized logging, and transactional email.

The app itself is intentionally simple (~15 Java files). The complexity lives in the infrastructure.

---

## Heroku Services Covered

| # | Service | Add-on / Plan | ~Cost/mo | What You Learn |
|---|---------|---------------|----------|----------------|
| 1 | **Web Dyno** | Eco ($5 for 1000h shared) | $5 | Deploying Spring Boot, Procfile, buildpacks, PORT binding |
| 2 | **Worker Dyno** | Eco (shared hours) | (shared) | Multi-process architecture, background processing |
| 3 | **Heroku Postgres** | Mini ($5/mo) | $5 | Managed DB, `DATABASE_URL`, connection pooling, Flyway |
| 4 | **Heroku Key-Value Store (Redis)** | Mini ($3/mo) | $3 | Caching layer, TTL-based expiry, Spring Cache (**enabled by default**) |
| 5 | **Apache Kafka on Heroku** | Basic | ~$100 | Event streaming, pub/sub, broker strategy pattern (**default**; Kafka everywhere — local dev uses KRaft) |
| 6 | **Heroku Scheduler** | Free | $0 | Cron-like scheduled tasks, one-off dynos |
| 7 | **Papertrail** | Choklad (free) | $0 | Centralized logging, search, alerts |
| 8 | **Telegram Bot API** | Free | $0 | Notification delivery, HTTP API, strategy pattern |
| 9 | **Heroku CLI + Git Deploy** | — | — | `git push heroku main`, config vars, `heroku logs --tail` |
| 10 | **Review Apps** (optional) | — | — | PR-based ephemeral environments |

**Estimated total: ~$110/month** (Kafka is the main cost)

> **Why Kafka instead of CloudAMQP (RabbitMQ)?** Enterprise Heroku accounts enrolled in the Salesforce Partner Program can only use **first-party add-ons**. CloudAMQP is a third-party add-on and is blocked. Apache Kafka on Heroku is first-party and works. The app supports both brokers via a strategy pattern — toggle with `BROKER_TYPE=kafka` or `BROKER_TYPE=rabbit`.

> **Company Heroku account:** This project will be deployed to a company Heroku account with access to paid services. Budget is flexible for learning purposes.

---

## Architecture

```
                    Heroku Scheduler (every 30 min)
                           │
                           ▼
┌─────────────────────────────────────────────────────┐
│                  Worker Dyno                         │
│                                                     │
│  MatchFetchJob                                      │
│  ├── Calls FootyStats /todays-matches API           │
│  ├── Upserts matches in Postgres                    │
│  ├── Publishes "match.updated" via EventPublisher   │
│  └── Invalidates Redis cache (if enabled)           │
│                                                     │
│  AlertHandler (triggered by broker consumer)         │
│  ├── Checks if any tracked team is playing          │
│  └── Publishes alert.trigger via EventPublisher     │
│                                                     │
│  NotificationHandler (triggered by broker consumer)  │
│  └── Routes to NotificationChannel by ChannelType   │
│      └── TelegramChannel → Telegram Bot API         │
└─────────────────────────────────────────────────────┘
        │                    │                │
        ▼                    ▼                ▼
   PostgreSQL        Kafka or RabbitMQ     Telegram
   (matches,         (match.updated,       (bot API
    tracked_teams,    alert.trigger)        notifications)
    alert_subs)
        │
        ▼
┌─────────────────────────────────────────────────────┐
│                   Web Dyno                           │
│                                                     │
│  REST API (Spring Boot)                              │
│  ├── GET  /api/matches/today       ← cached if Redis │
│  ├── GET  /api/matches/{id}                         │
│  ├── GET  /api/teams/tracked                        │
│  ├── POST /api/teams/track         (add a team)     │
│  ├── POST /api/alerts/subscribe    (notifications)   │
│  └── GET  /health                                   │
│                                                     │
│  Simple Web UI (Thymeleaf — 3 pages)                │
│  ├── /                  Today's matches dashboard    │
│  ├── /track             Manage tracked teams         │
│  └── /alerts            Alert preferences            │
│                                                     │
│  Redis Cache (optional — Spring @Cacheable)           │
│  └── today's matches TTL=15min (no-op if disabled)  │
└─────────────────────────────────────────────────────┘
        │
        ▼
    Papertrail
    (all logs aggregated)
```

---

## Database Schema (3 tables — 2 Flyway migrations)

```sql
-- V1__create_tables.sql

-- Matches fetched from FootyStats
CREATE TABLE match (
    id            SERIAL PRIMARY KEY,
    fs_match_id   BIGINT UNIQUE NOT NULL,
    home_team     VARCHAR(100) NOT NULL,
    away_team     VARCHAR(100) NOT NULL,
    home_goals    INT,
    away_goals    INT,
    status        VARCHAR(20) NOT NULL,    -- incomplete, complete
    kickoff_utc   TIMESTAMPTZ NOT NULL,
    league_name   VARCHAR(100),
    raw_json      JSONB,
    fetched_at    TIMESTAMPTZ DEFAULT NOW(),
    updated_at    TIMESTAMPTZ DEFAULT NOW()
);

-- Teams the user wants to track
CREATE TABLE tracked_team (
    id            SERIAL PRIMARY KEY,
    team_name     VARCHAR(100) NOT NULL,
    fs_team_id    BIGINT,
    created_at    TIMESTAMPTZ DEFAULT NOW()
);

-- Alert subscriptions
CREATE TABLE alert_subscription (
    id            SERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    team_id       INT REFERENCES tracked_team(id) ON DELETE CASCADE,
    active        BOOLEAN DEFAULT TRUE,
    created_at    TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_match_fs_id ON match (fs_match_id);
CREATE INDEX idx_match_status_kickoff ON match (status, kickoff_utc);
CREATE INDEX idx_tracked_team_name ON tracked_team (team_name);
CREATE INDEX idx_alert_sub_team ON alert_subscription (team_id) WHERE active = TRUE;
```

```sql
-- V2__add_channel_type.sql

ALTER TABLE alert_subscription ADD COLUMN channel_type VARCHAR(20) NOT NULL DEFAULT 'TELEGRAM';
ALTER TABLE alert_subscription RENAME COLUMN email TO destination;

DROP INDEX idx_alert_sub_team;
CREATE INDEX idx_alert_sub_team ON alert_subscription (team_id) WHERE active = TRUE;
```

After V2, `alert_subscription` has columns: `id`, `channel_type`, `destination`, `team_id`, `active`, `created_at`.

---

## REST API

| Method | Path | Description | Cache |
|--------|------|-------------|-------|
| `GET` | `/api/matches/today` | Today's matches (all leagues) | Redis 15min (if enabled) |
| `GET` | `/api/matches/{id}` | Single match by ID | — |
| `GET` | `/api/teams/tracked` | List tracked teams | — |
| `POST` | `/api/teams/track` | Add a team to track | — |
| `DELETE` | `/api/teams/track/{id}` | Remove a tracked team | — |
| `POST` | `/api/alerts/subscribe` | Subscribe to alerts for a team | — |
| `DELETE` | `/api/alerts/{id}` | Unsubscribe | — |
| `GET` | `/health` | Health check (DB + active services) | — |

---

## Web UI (Thymeleaf — 3 pages)

### `/` — Dashboard
- Table of today's matches: kickoff time, home vs away, score, status, league
- Auto-highlights tracked teams
- Shows "last fetched" timestamp

### `/track` — Team Tracker
- List of currently tracked teams with delete button
- Form to add a new team by name

### `/alerts` — Alert Preferences
- List of active alert subscriptions (shows channel type, destination, team)
- Form: pick a tracked team + select channel (Telegram/Email) + enter destination
- Destination placeholder updates dynamically based on channel selection

---

## Event Flow (Kafka or RabbitMQ)

### Topics / Routing Keys

| Topic | Producer | Consumer | Payload |
|-------|----------|----------|---------|
| `match.updated` | MatchFetchJob | AlertHandler | `{ matchId, homeTeam, awayTeam, status, kickoff }` |
| `alert.trigger` | AlertHandler | NotificationHandler | `{ channelType, destination, teamName, matchSummary }` |

> On Heroku Kafka, topics are prefixed with `KAFKA_PREFIX` (e.g. `myapp-1234.match.updated`).
> On RabbitMQ, these map to routing keys on a `footystats.events` topic exchange with `.queue` suffixed queue names.

### Flow:
1. Scheduler triggers `MatchFetchJob` every 30 minutes
2. Job fetches `/todays-matches` from FootyStats API, upserts into Postgres
3. For each new/updated match, publishes `match.updated` via `EventPublisher`
4. Broker-specific consumer receives event, delegates to `AlertHandler`
5. If tracked and has subscribers, publishes `alert.trigger` with `channelType` + `destination`
6. Broker-specific consumer picks up `alert.trigger`, delegates to `NotificationHandler` → `NotificationRouter`

### Notification Strategy Pattern

```
NotificationConsumer → NotificationRouter → Map<ChannelType, NotificationChannel>
                                                ├── TELEGRAM → TelegramChannel (Bot API)
                                                └── EMAIL    → (future implementation)
```

To add a new channel: add an enum value to `ChannelType` + create a `@Component implements NotificationChannel`. No wiring changes needed.

---

## Tech Stack

| Component | Technology |
|-----------|-----------|
| Language | Java 21 |
| Framework | Spring Boot 3.3.x |
| Web UI | Thymeleaf |
| Database | Spring Data JPA + Flyway |
| Cache | Spring Cache + Redis (enabled by default — disable with `CACHE_TYPE=none`) |
| Messaging | Kafka (default, local + Heroku) or RabbitMQ (alternative) — toggle via `BROKER_TYPE` env var |
| Notifications | Strategy pattern — Telegram Bot API (pluggable channels) |
| HTTP Client | Spring RestClient (for FootyStats API) |
| Build | Gradle (Kotlin DSL) |
| Deploy | Git push to Heroku |

---

## Redis Caching

Redis caching is **enabled by default**. Both Heroku (Key-Value Store add-on) and docker-compose provide Redis, so caching works everywhere out of the box.

**To disable Redis caching:**

```bash
# On Heroku
heroku config:set CACHE_TYPE=none

# Locally
CACHE_TYPE=none ./gradlew bootRun --args='--spring.profiles.active=local'
```

**How it works:**
- `spring.cache.type` defaults to `redis` via `${CACHE_TYPE:redis}` in `application.yml`
- `RedisConfig` is annotated with `@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")` — it only creates Redis beans when caching is enabled
- Redis, RabbitMQ, and Kafka auto-configurations are all excluded in `TrackerApplication` — each service is manually configured by its own conditional `@Configuration` class
- `RedisConfig` manually creates a `LettuceConnectionFactory` from `REDIS_URL` and configures a 15-minute TTL cache
- **TLS support:** Heroku Key-Value Store uses `rediss://` URLs (TLS with self-signed certs). `RedisConfig` detects the `rediss` scheme and enables SSL with peer verification disabled — required because Heroku uses self-signed certificates that would fail standard certificate chain validation

---

## Message Broker (Pluggable — Kafka or RabbitMQ)

The messaging layer uses a **strategy pattern** to support multiple brokers. Kafka is the default everywhere — both on Heroku and locally via docker-compose (KRaft mode, no Zookeeper). RabbitMQ remains as an alternative behind `@ConditionalOnProperty`.

> **Why Kafka everywhere?** Local dev should mirror production as closely as possible. Running Kafka locally (KRaft single-node via docker-compose) ensures the same broker, same topic semantics, and same consumer group behavior you'll see on Heroku. This eliminates a class of "works on my machine" bugs where message ordering, offset management, or partition assignment behaves differently between RabbitMQ and Kafka.

> **Why KRaft, not Zookeeper?** Apache Kafka 3.3+ supports KRaft mode (Kafka Raft consensus) which eliminates the Zookeeper dependency. For local dev, this means one container instead of two, simpler configuration, and faster startup. KRaft is production-ready since Kafka 3.6 and is the future of Kafka — Zookeeper support is being removed.

**Architecture:**

```
EventPublisher (interface)
├── KafkaEventPublisher   ← active when BROKER_TYPE=kafka (default)
└── RabbitEventPublisher  ← active when BROKER_TYPE=rabbit

AlertHandler / NotificationHandler (shared business logic)
├── KafkaAlertConsumer + KafkaNotificationConsumer     ← @KafkaListener
└── RabbitAlertConsumer + RabbitNotificationConsumer    ← @RabbitListener
```

**To switch brokers:**

```bash
# Heroku (Kafka — default, no action needed)
# BROKER_TYPE defaults to "kafka" — KAFKA_URL is auto-set by the add-on

# Local dev (Kafka — default, docker-compose provides it)
./gradlew bootRun --args='--spring.profiles.active=local'

# RabbitMQ alternative (if needed)
heroku config:set BROKER_TYPE=rabbit
```

**Heroku Kafka setup:**

No manual config vars needed. The app auto-parses `KAFKA_URL` at startup:

```bash
# These are ALL auto-set by the Apache Kafka on Heroku add-on:
# KAFKA_URL=kafka+ssl://host1:9096,kafka+ssl://host2:9096
# KAFKA_PREFIX=myapp-1234.
# KAFKA_TRUSTED_CERT=<PEM>
# KAFKA_CLIENT_CERT=<PEM>
# KAFKA_CLIENT_CERT_KEY=<PEM>

# Topics must be created manually (auto-creation disabled on Heroku multi-tenant plans):
heroku kafka:topics:create match.updated --partitions 8
heroku kafka:topics:create alert.trigger --partitions 8

# Verify
heroku kafka:topics
heroku kafka:info
```

**How KAFKA_URL auto-parsing works:**
- `KafkaBrokerConfig` reads `KAFKA_URL` and strips the `kafka+ssl://` protocol prefix → `host1:9096,host2:9096`
- If the URL contains `kafka+ssl://`, SSL is auto-enabled (PEM-based truststore/keystore via KIP-651)
- If `KAFKA_URL` is empty (local dev), defaults to `localhost:9092` with `PLAINTEXT` — no SSL configuration needed
- This eliminates the need for manual `KAFKA_BOOTSTRAP_SERVERS` and `KAFKA_SECURITY_PROTOCOL` config vars

**Consumer group prefix (multi-tenant Kafka):**
- Heroku multi-tenant Kafka requires `KAFKA_PREFIX` on both topic names AND consumer group IDs
- `application.yml` sets `broker.kafka.group-id: ${KAFKA_PREFIX:}footystats-tracker`
- On Heroku: group ID becomes e.g. `myapp-1234.footystats-tracker`
- Locally: no prefix, group ID is just `footystats-tracker`

**How it works:**
- `broker.type` defaults to `kafka` via `${BROKER_TYPE:kafka}` in `application.yml`
- All broker beans use `@ConditionalOnProperty(name = "broker.type")` — only the active broker's beans are created
- Rabbit and Kafka auto-configurations are excluded in `TrackerApplication` to prevent startup failures
- `KafkaBrokerConfig` handles Heroku's SSL certificates via PEM-based truststore/keystore (Kafka 2.7+ / KIP-651)
- `KAFKA_PREFIX` is prepended to both topic names and consumer group IDs to comply with Heroku's multi-tenant Kafka

**To add a new broker** (e.g., Amazon SQS): add a `broker.type` value + implement `EventPublisher` + add consumer classes with the appropriate listener annotations.

---

## Project Structure (target)

```
footystats-tracker/
├── build.gradle.kts
├── settings.gradle.kts
├── Procfile
├── system.properties                    # Java 21
├── DESIGN.md                            # This file
│
├── src/main/java/com/tracker/
│   ├── TrackerApplication.java
│   │
│   ├── config/
│   │   ├── RedisConfig.java             # Conditional: only active when CACHE_TYPE=redis
│   │   └── FootystatsProperties.java    # API key config
│   │
│   ├── domain/
│   │   ├── Match.java                   # JPA entity
│   │   ├── TrackedTeam.java             # JPA entity
│   │   ├── AlertSubscription.java       # JPA entity (channelType + destination)
│   │   └── ChannelType.java             # Enum: TELEGRAM, EMAIL
│   │
│   ├── repository/
│   │   ├── MatchRepository.java
│   │   ├── TrackedTeamRepository.java
│   │   └── AlertSubscriptionRepository.java
│   │
│   ├── service/
│   │   ├── MatchService.java            # Business logic + cache
│   │   └── FootystatsClient.java        # HTTP client for FootyStats API
│   │
│   ├── notification/
│   │   ├── NotificationChannel.java     # Strategy interface
│   │   ├── TelegramChannel.java         # Telegram Bot API impl
│   │   └── NotificationRouter.java      # Dispatches by ChannelType
│   │
│   ├── job/
│   │   ├── MatchFetchJob.java           # Fetches today's matches
│   │   └── WorkerRunner.java            # Entry point for worker dyno
│   │
│   ├── messaging/
│   │   ├── EventPublisher.java          # Publisher interface
│   │   ├── Topics.java                  # Topic name constants
│   │   ├── AlertHandler.java            # Shared: match.updated → check teams → publish alerts
│   │   ├── NotificationHandler.java     # Shared: alert.trigger → NotificationRouter
│   │   ├── kafka/
│   │   │   ├── KafkaBrokerConfig.java   # Kafka setup + Heroku SSL
│   │   │   ├── KafkaEventPublisher.java # Publishes via KafkaTemplate
│   │   │   ├── KafkaAlertConsumer.java  # @KafkaListener → AlertHandler
│   │   │   └── KafkaNotificationConsumer.java
│   │   └── rabbit/
│   │       ├── RabbitBrokerConfig.java  # RabbitMQ setup (exchange, queues, bindings)
│   │       ├── RabbitEventPublisher.java # Publishes via RabbitTemplate
│   │       ├── RabbitAlertConsumer.java  # @RabbitListener → AlertHandler
│   │       └── RabbitNotificationConsumer.java
│   │
│   ├── api/
│   │   ├── MatchController.java         # REST endpoints
│   │   ├── TeamController.java          # REST endpoints
│   │   └── AlertController.java         # REST endpoints
│   │
│   └── web/
│       └── DashboardController.java     # Thymeleaf pages
│
├── src/main/resources/
│   ├── application.yml
│   ├── application-local.yml            # Local dev overrides
│   ├── db/migration/
│   │   ├── V1__create_tables.sql
│   │   └── V2__add_channel_type.sql
│   └── templates/
│       ├── dashboard.html
│       ├── track.html
│       └── alerts.html
│
└── docker-compose.yml                   # Local dev: Postgres + Redis + Kafka (KRaft, no Zookeeper)
```

~25 Java files total.

---

## Environment Variables (Heroku Config Vars)

| Variable | Source | Description |
|----------|--------|-------------|
| `DATABASE_URL` | Heroku Postgres add-on (auto) | JDBC connection string |
| `TELEGRAM_BOT_TOKEN` | Manual config var | Telegram Bot API token from @BotFather |
| `FOOTYSTATS_API_KEY` | Manual config var | FootyStats API key |
| **Broker (Kafka — default)** | | |
| `BROKER_TYPE` | Manual (optional) | `kafka` (default) or `rabbit` |
| `KAFKA_URL` | Apache Kafka add-on (auto) | Auto-parsed at startup — no manual transformation needed |
| `KAFKA_PREFIX` | Apache Kafka add-on (auto) | Prefix for topics AND consumer group IDs (multi-tenant) |
| `KAFKA_TRUSTED_CERT` | Apache Kafka add-on (auto) | CA certificate (PEM) |
| `KAFKA_CLIENT_CERT` | Apache Kafka add-on (auto) | Client certificate (PEM) |
| `KAFKA_CLIENT_CERT_KEY` | Apache Kafka add-on (auto) | Client private key (PEM) |
| **Broker (RabbitMQ — alternative)** | | |
| `CLOUDAMQP_URL` | CloudAMQP add-on (auto) | AMQP connection string — only when `BROKER_TYPE=rabbit` |
| **Cache** | | |
| `CACHE_TYPE` | Manual (optional) | `redis` (default) or `none` to disable |
| `REDIS_URL` | Heroku Key-Value Store add-on (auto) | Redis connection string (supports `rediss://` TLS) |

---

## Heroku Configuration Files

### Procfile
```
web: java -jar build/libs/footystats-tracker.jar --server.port=$PORT
worker: java -jar build/libs/footystats-tracker.jar --spring.profiles.active=worker
```

### system.properties
```
java.runtime.version=21
```

---

## Local Development

```bash
# 1. Start dependencies (Postgres + Kafka + Redis)
docker compose up -d

# 2. Run web dyno (uses Kafka + Redis from docker-compose)
./gradlew bootRun --args='--spring.profiles.active=local'

# 2b. Without Redis caching
CACHE_TYPE=none ./gradlew bootRun --args='--spring.profiles.active=local'

# 3. Run worker (separate terminal)
./gradlew bootRun --args='--spring.profiles.active=local,worker'

# 4. Verify Kafka topics (auto-created locally)
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

> Local dev uses the same Kafka broker as production (KRaft mode, single-node). No `broker.type` override needed — `application.yml` defaults to `kafka` and `KafkaBrokerConfig` defaults to `localhost:9092` when `KAFKA_URL` is empty. Redis caching is enabled by default.

---

## Build Order

| Day | Task | Heroku Services Exercised |
|-----|------|--------------------------|
| 1 | Create Spring Boot project, deploy "hello world" to Heroku, add Postgres, run Flyway | Dyno, Postgres, CLI, Git deploy |
| 2 | Build MatchFetchJob + REST API, add Redis caching | Worker dyno, Redis, Scheduler |
| 3 | Add event-driven messaging (Kafka + RabbitMQ strategy) | Apache Kafka on Heroku, Spring Kafka/AMQP |
| 4 | Add Thymeleaf UI (3 pages), Telegram notification alerts | Telegram Bot API |
| 5 | Add Papertrail, polish, test the full loop end-to-end | Papertrail, Review Apps |

---

## FootyStats API Usage

This MVP only uses **one** FootyStats endpoint:

```
GET https://api.football-data-api.com/todays-matches?date={YYYY-MM-DD}&key={API_KEY}
```

- Called every 30 minutes by the worker
- Returns all matches for the day across all subscribed leagues
- ~1-2 API calls per fetch (pagination if >200 matches)
- At 48 calls/day, well within Hobby plan (1,800/hour)

See `footystats-client/docs/api/footystats-today-matches-documentation.md` for full field reference.

---

## Future Enhancements (out of scope for MVP)

- Additional notification channels (Discord, Slack, Email) — just add enum value + `@Component implements NotificationChannel`
- WebSocket for live score updates on the dashboard
- More FootyStats endpoints (league tables, team stats)
- User authentication (Heroku OAuth or simple session)
- Heroku CI/CD pipeline
- Additional message brokers (Amazon SQS, Google Pub/Sub) via the broker strategy pattern
- Mobile-friendly CSS / HTMX for dynamic updates
