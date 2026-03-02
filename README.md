# FootyStats Tracker

A football match tracker that fetches today's matches from the [FootyStats API](https://footystats.org/api), stores them in PostgreSQL, and sends Telegram notifications when tracked teams are playing. Built with Spring Boot and designed to run on Heroku, exercising 10+ platform services.

## Architecture

```
Scheduler (cron / Heroku Scheduler)
    |
    v
MatchFetchJob --> FootyStats API (HTTP GET /todays-matches)
    |
    |---> PostgreSQL (upsert matches)
    |---> Redis (invalidate cache)
    |---> Kafka topic "match.updated"
              |
              v
         AlertHandler (is the team tracked?)
              |
              |---> Kafka topic "alert.trigger"
                        |
                        v
                   NotificationHandler --> TelegramChannel --> Telegram Bot API

Web Dyno:
    GET /            --> Dashboard (Thymeleaf)
    GET /track       --> Manage tracked teams
    GET /alerts      --> Manage alert subscriptions
    /api/matches/**  --> REST API (cached via Redis, TTL 15min)
    /swagger-ui.html --> API documentation
```

## Tech Stack

| Component      | Technology                                      |
|----------------|-------------------------------------------------|
| Language       | Java 21                                         |
| Framework      | Spring Boot 3.3.5                               |
| Database       | PostgreSQL 16 + Flyway migrations               |
| Cache          | Redis 7 (Spring Cache, TTL 15min)               |
| Messaging      | Apache Kafka 3.7 (KRaft mode, no Zookeeper)     |
| Notifications  | Telegram Bot API (strategy pattern, pluggable)   |
| Web UI         | Thymeleaf (3 pages)                             |
| API Docs       | springdoc-openapi 2.6.0 + Swagger UI            |
| Build          | Gradle (Kotlin DSL)                             |

---

## Prerequisites

- **Java 21** — install via [SDKMAN](https://sdkman.io/): `sdk install java 21.0.8-tem`
- **Docker & Docker Compose** — for local Postgres, Redis, and Kafka
- **FootyStats API key** — sign up at [footystats.org/api](https://footystats.org/api)
- **Telegram Bot** — create one via [@BotFather](https://t.me/BotFather) on Telegram

---

## Local Development

### 1. Start infrastructure

```bash
docker compose up -d
```

This starts:

| Service    | Container Port | Host Port | Notes                     |
|------------|---------------|-----------|---------------------------|
| PostgreSQL | 5432          | 5433      | DB: `footystats_tracker`, user/pass: `tracker` |
| Redis      | 6379          | 6380      |                           |
| Kafka      | 9092          | 9092      | KRaft mode (no Zookeeper) |

### 2. Set environment variables

Export your API keys before running the app:

```bash
export FOOTYSTATS_API_KEY=your_footystats_api_key
export TELEGRAM_BOT_TOKEN=your_telegram_bot_token
```

Or set them in your IDE run configuration (see step 3).

### 3. Run the application

**Option A — Command line:**

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

**Option B — IntelliJ IDEA:**

1. Open Run/Debug Configurations
2. Set **Active profiles:** `local`
3. Add environment variables: `FOOTYSTATS_API_KEY=xxx;TELEGRAM_BOT_TOKEN=xxx`
4. Run `TrackerApplication`

### 4. Verify

```bash
# Health check (Postgres + Redis status)
curl http://localhost:8080/actuator/health

# Dashboard
open http://localhost:8080/

# Swagger UI
open http://localhost:8080/swagger-ui.html
```

### 5. Set up Telegram notifications

To receive notifications, you need your Telegram chat ID:

1. Open Telegram and find the bot you created with @BotFather
2. Send it `/start` (this authorizes the bot to message you)
3. Get your chat ID by opening this URL in your browser:
   ```
   https://api.telegram.org/bot<YOUR_BOT_TOKEN>/getUpdates
   ```
4. Find `"chat":{"id": XXXXXXX}` in the response — that number is your chat ID
5. In the app, go to `/track` to add a team, then `/alerts` to subscribe with your chat ID

### 6. Verify the full flow

The scheduler runs every 10 minutes locally (configurable in `application-local.yml`). To check:

- **Logs:** look for `Starting match fetch job` and `Publishing match.updated via Kafka`
- **Kafka messages:** `docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic match.updated --from-beginning --timeout-ms 5000`
- **Database:** `docker compose exec postgres psql -U tracker -d footystats_tracker -c "SELECT home_team, away_team, status FROM match LIMIT 10;"`
- **Telegram:** you should receive a message when a tracked team is playing today

### Local configuration

| File                    | What it does                                           |
|-------------------------|--------------------------------------------------------|
| `application.yml`       | Main config (DB, Kafka, Redis, API keys)               |
| `application-local.yml` | Local overrides: debug logging, scheduler every 10 min |
| `docker-compose.yml`    | Infrastructure: Postgres, Redis, Kafka                 |

### Scheduler interval

The fetch job runs every 10 minutes locally. Change in `application-local.yml`:

```yaml
scheduler:
  fetch-cron: "0 */10 * * * *"   # every 10 min (local)
```

On Heroku, this defaults to disabled (`"-"`) — the Heroku Scheduler add-on handles it instead.

---

## Heroku Deployment

### 1. Create app and add-ons

```bash
# Create the app
heroku create your-app-name

# Add PostgreSQL
heroku addons:create heroku-postgresql:mini

# Add Redis (Key-Value Store)
heroku addons:create heroku-redis:mini

# Add Apache Kafka
heroku addons:create heroku-kafka:basic-0

# Add Papertrail (logging)
heroku addons:create papertrail:choklad

# Add Heroku Scheduler
heroku addons:create scheduler:standard
```

### 2. Set config vars

Only two manual config vars are needed — everything else is auto-set by add-ons:

```bash
heroku config:set FOOTYSTATS_API_KEY=your_footystats_api_key
heroku config:set TELEGRAM_BOT_TOKEN=your_telegram_bot_token
```

**Auto-set by add-ons (do NOT set manually):**

| Variable                | Source                       |
|-------------------------|------------------------------|
| `JDBC_DATABASE_URL`     | Heroku Postgres              |
| `REDIS_URL`             | Heroku Key-Value Store       |
| `KAFKA_URL`             | Apache Kafka on Heroku       |
| `KAFKA_PREFIX`          | Apache Kafka on Heroku       |
| `KAFKA_TRUSTED_CERT`    | Apache Kafka on Heroku       |
| `KAFKA_CLIENT_CERT`     | Apache Kafka on Heroku       |
| `KAFKA_CLIENT_CERT_KEY` | Apache Kafka on Heroku       |

### 3. Create Kafka topics

Heroku's multi-tenant Kafka does not auto-create topics:

```bash
heroku kafka:topics:create match.updated --partitions 8
heroku kafka:topics:create alert.trigger --partitions 8

# Verify
heroku kafka:topics
```

### 4. Configure the Scheduler

```bash
heroku addons:open scheduler
```

Add a job that runs every 30 minutes:
```
java -jar build/libs/footystats-tracker.jar --spring.profiles.active=worker
```

### 5. Deploy

```bash
git push heroku main
```

### 6. Scale the worker dyno

```bash
heroku ps:scale web=1 worker=1
```

### 7. Verify

```bash
# Check logs
heroku logs --tail

# Health check
heroku open /actuator/health

# Dashboard
heroku open
```

### Heroku architecture

The `Procfile` defines two process types running the **same JAR** with different configurations:

```
web:    java -jar build/libs/footystats-tracker.jar --server.port=$PORT
worker: java -jar build/libs/footystats-tracker.jar --spring.profiles.active=worker
```

- **web dyno** — serves HTTP (REST API, Thymeleaf dashboard, Swagger UI)
- **worker dyno** — no web server, runs initial fetch on startup, consumes Kafka events

Both dynos receive the same slug (same code). The Spring profile determines which beans activate.

### Optional config vars

| Variable      | Default  | Description                              |
|---------------|----------|------------------------------------------|
| `BROKER_TYPE` | `kafka`  | `kafka` or `rabbit`                      |
| `CACHE_TYPE`  | `redis`  | `redis` or `none` to disable caching     |

---

## AWS Deployment

> **TODO** — This section will be completed when the AWS migration begins.

Planned approach: containerize the application with Docker and deploy to AWS using ECS/Fargate or EKS, replacing Heroku-managed services with AWS equivalents:

| Heroku Service          | AWS Equivalent                     |
|-------------------------|------------------------------------|
| Web Dyno                | ECS Fargate / EKS                  |
| Worker Dyno             | ECS Fargate (separate task)        |
| Heroku Postgres         | Amazon RDS (PostgreSQL)            |
| Heroku Key-Value Store  | Amazon ElastiCache (Redis)         |
| Apache Kafka on Heroku  | Amazon MSK                         |
| Heroku Scheduler        | Amazon EventBridge / CloudWatch    |
| Papertrail              | CloudWatch Logs                    |
| Config vars             | AWS Systems Manager Parameter Store / Secrets Manager |

---

## Project Structure

```
footystats-tracker/
├── build.gradle.kts
├── settings.gradle.kts
├── Procfile                         # Heroku process types (web + worker)
├── system.properties                # Java 21 for Heroku
├── docker-compose.yml               # Local: Postgres + Redis + Kafka
├── README.md                        # This file
│
├── src/main/java/com/tracker/
│   ├── TrackerApplication.java      # Entry point
│   ├── config/                      # Redis, FootyStats config
│   ├── domain/                      # JPA entities (Match, TrackedTeam, AlertSubscription)
│   ├── repository/                  # Spring Data JPA repositories
│   ├── service/                     # Business logic + FootyStats HTTP client
│   ├── notification/                # Strategy pattern (Telegram, future: Email, Discord)
│   ├── messaging/                   # Kafka/RabbitMQ producers + consumers
│   ├── job/                         # MatchFetchJob + WorkerRunner
│   ├── api/                         # REST controllers (matches, teams, alerts)
│   └── web/                         # Thymeleaf controller (dashboard, track, alerts)
│
├── src/main/resources/
│   ├── application.yml              # Main config
│   ├── application-local.yml        # Local dev overrides
│   ├── application-worker.yml       # Worker dyno (no web server)
│   ├── db/migration/                # Flyway SQL migrations
│   └── templates/                   # Thymeleaf HTML templates
│
└── docs/
    ├── DESIGN.md                    # Full MVP design document
    ├── USE-CASE-FLOW.md             # End-to-end use cases
    └── postman/                     # Postman collection + environment
```

---

## API Endpoints

| Method   | Path                     | Description                 |
|----------|--------------------------|-----------------------------|
| `GET`    | `/api/matches/today`     | Today's matches (cached)    |
| `GET`    | `/api/matches/{id}`      | Single match by ID          |
| `GET`    | `/api/teams/tracked`     | List tracked teams          |
| `POST`   | `/api/teams/track`       | Add a team to track         |
| `DELETE` | `/api/teams/track/{id}`  | Remove a tracked team       |
| `POST`   | `/api/alerts/subscribe`  | Subscribe to alerts         |
| `DELETE` | `/api/alerts/{id}`       | Unsubscribe                 |
| `GET`    | `/actuator/health`       | Health check                |

Full API documentation available at `/swagger-ui.html` when the app is running.
