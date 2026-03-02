# Caso de Uso Completo — Flujo End-to-End

**Escenario:** "El Barcelona juega hoy y quiero que me avisen por Telegram"

Este caso de uso toca los **10 componentes** de la arquitectura: Heroku Scheduler, Worker Dyno, FootyStats API, PostgreSQL, Redis, Apache Kafka (2 topics), AlertHandler, NotificationRouter, Telegram Bot API, Web Dyno y Papertrail.

---

## Paso 0 — Preparación (una sola vez)

El usuario abre el navegador y visita la app:

1. **`GET /track`** → `DashboardController` → renderiza `track.html`
2. Escribe "Barcelona" y hace clic en "Add" → **`POST /api/teams/track`**
   - `TeamController` → **Postgres** inserta en `tracked_team` (id=1, team_name="Barcelona")
3. Va a **`GET /alerts`** → renderiza `alerts.html`
4. Selecciona el equipo "Barcelona", canal "TELEGRAM", destino "123456789" (su chat ID) → **`POST /api/alerts/subscribe`**
   - `AlertController` → **Postgres** inserta en `alert_subscription` (team_id=1, channel_type=TELEGRAM, destination="123456789")

---

## Paso 1 — El Scheduler dispara el fetch

**Heroku Scheduler** ejecuta cada 30 minutos un one-off dyno:

```
heroku run worker  →  WorkerRunner  →  MatchFetchJob.run()
```

---

## Paso 2 — Worker obtiene los partidos

`MatchFetchJob` llama a `FootystatsClient`:

```
FootystatsClient → GET https://api.football-data-api.com/todays-matches?date=2026-02-28&key=API_KEY
```

La **FootyStats API** devuelve ~50 partidos del día, entre ellos:

```json
{ "id": 99887, "homeTeam": "Barcelona", "awayTeam": "Real Madrid", "status": "incomplete", "..." }
```

---

## Paso 3 — Upsert en Postgres

`MatchFetchJob` recorre cada partido y hace upsert (busca por `fs_match_id`, actualiza si existe, crea si no):

```
MatchService.upsertMatch() → MatchRepository.save()
        ↓
   PostgreSQL  →  tabla "match" (fs_match_id=99887, home_team="Barcelona", away_team="Real Madrid", ...)
```

---

## Paso 4 — Invalida la caché de Redis

Como se insertaron/actualizaron partidos, `MatchService` invalida la caché:

```
@CacheEvict("todaysMatches")  →  Redis  →  borra la key cacheada
```

Así, la próxima vez que alguien pida `GET /api/matches/today`, se consultará Postgres fresco en vez de datos viejos.

---

## Paso 5 — Publica evento en Kafka

Por cada partido nuevo o actualizado, `MatchFetchJob` publica un evento:

```
EventPublisher.publish("match.updated", payload)
        ↓
KafkaEventPublisher  →  KafkaTemplate.send("${KAFKA_PREFIX}match.updated", ...)
        ↓
   Apache Kafka  →  topic "match.updated"  (con SSL en Heroku, PLAINTEXT en local)
```

Payload:

```json
{
  "matchId": 99887,
  "homeTeam": "Barcelona",
  "awayTeam": "Real Madrid",
  "status": "incomplete",
  "kickoff": "2026-02-28T20:00:00Z"
}
```

---

## Paso 6 — AlertHandler consume el evento

```
Kafka topic "match.updated"
        ↓
KafkaAlertConsumer (@KafkaListener)  →  AlertHandler.handle(event)
```

`AlertHandler` ejecuta la lógica de negocio:

1. Consulta **Postgres** → `TrackedTeamRepository`: "¿'Barcelona' o 'Real Madrid' están en `tracked_team`?"
2. Encuentra "Barcelona" (id=1)
3. Consulta **Postgres** → `AlertSubscriptionRepository`: "¿Hay suscripciones activas para team_id=1?"
4. Encuentra la suscripción: `channel_type=TELEGRAM, destination="123456789"`
5. Publica un nuevo evento:

```
EventPublisher.publish("alert.trigger", alertPayload)
        ↓
KafkaEventPublisher  →  Kafka topic "alert.trigger"
```

Payload:

```json
{
  "channelType": "TELEGRAM",
  "destination": "123456789",
  "teamName": "Barcelona",
  "matchSummary": "Barcelona vs Real Madrid — 20:00 UTC"
}
```

---

## Paso 7 — NotificationHandler consume y envía

```
Kafka topic "alert.trigger"
        ↓
KafkaNotificationConsumer (@KafkaListener)  →  NotificationHandler.handle(alert)
        ↓
NotificationRouter.route(channelType=TELEGRAM, destination, message)
        ↓
Map<ChannelType, NotificationChannel>.get(TELEGRAM)
        ↓
TelegramChannel.send("123456789", "⚽ Barcelona vs Real Madrid — 20:00 UTC")
        ↓
HTTP POST → https://api.telegram.org/bot{TOKEN}/sendMessage
```

El usuario recibe un mensaje en Telegram.

---

## Paso 8 — El usuario consulta la web

Minutos después, el usuario abre el navegador:

```
GET /  →  DashboardController  →  MatchService.getTodaysMatches()
                                        ↓
                                  @Cacheable("todaysMatches")
                                        ↓
                                  ¿Existe en Redis?
                                   ├── SÍ → devuelve desde Redis (TTL 15min)
                                   └── NO → consulta Postgres → guarda en Redis → devuelve
                                        ↓
                                  Renderiza dashboard.html
                                  (Barcelona vs Real Madrid aparece resaltado porque es tracked)
```

---

## Paso 9 — Todo queda en los logs

Cada componente (web dyno, worker dyno, Kafka consumers) escribe a `stdout`. **Papertrail** agrega todos los logs en un solo lugar:

```
2026-02-28T20:00:05 app[worker.1]:  Fetched 48 matches from FootyStats
2026-02-28T20:00:05 app[worker.1]:  Published match.updated for fs_match_id=99887
2026-02-28T20:00:06 app[worker.1]:  AlertHandler: Barcelona is tracked, triggering alert
2026-02-28T20:00:06 app[worker.1]:  Telegram notification sent to 123456789
2026-02-28T20:00:15 app[web.1]:     GET / 200 — served from Redis cache
```

---

## Resumen visual

```
Heroku Scheduler (cron cada 30min)
    │
    ▼
Worker Dyno → FootyStats API (HTTP GET)
    │
    ├──→ PostgreSQL (upsert partidos)
    ├──→ Redis (invalida caché)
    └──→ Kafka topic "match.updated"
              │
              ▼
         AlertHandler (consulta Postgres: ¿equipo trackeado?)
              │
              └──→ Kafka topic "alert.trigger"
                        │
                        ▼
                   NotificationHandler → NotificationRouter
                        │
                        └──→ TelegramChannel → Telegram Bot API → 📱 Usuario

Usuario abre navegador:
    │
    ▼
Web Dyno → Redis (caché hit?) → Postgres (si miss) → Thymeleaf → HTML

Papertrail ← stdout de todos los dynos
```

---

## Componentes involucrados

| # | Componente | Rol en este flujo |
|---|------------|-------------------|
| 1 | **Heroku Scheduler** | Dispara `MatchFetchJob` cada 30 min |
| 2 | **Worker Dyno** | Ejecuta el fetch, upsert, y publicación de eventos |
| 3 | **FootyStats API** | Fuente externa de datos de partidos |
| 4 | **PostgreSQL** | Persiste partidos, equipos trackeados y suscripciones |
| 5 | **Redis** | Caché de partidos del día (TTL 15min), invalidada tras cada fetch |
| 6 | **Apache Kafka** | Transporta `match.updated` y `alert.trigger` entre componentes |
| 7 | **AlertHandler** | Lógica de negocio: ¿el equipo está trackeado? → genera alerta |
| 8 | **NotificationRouter** | Despacha la alerta al canal correcto (strategy pattern) |
| 9 | **Telegram Bot API** | Entrega la notificación al usuario |
| 10 | **Web Dyno** | Sirve el dashboard con datos cacheados/frescos |
| 11 | **Papertrail** | Agrega logs de todos los dynos en un solo lugar |

---

---

# Caso de Uso 2 — Radar Diario de un Equipo

**Escenario:** "Quiero que me avisen de todos los próximos partidos del Real Madrid"

Este caso de uso muestra cómo el sistema funciona como un **radar diario automático** tras una configuración única. Intervienen los mismos 11 componentes, pero el flujo se repite día tras día sin intervención del usuario.

---

## Configuración (una sola vez)

El usuario realiza dos acciones desde la web o la API:

### 1. Trackear al equipo

```
POST /api/teams/track  →  { "teamName": "Real Madrid" }
```

- `TeamController` → **Postgres** inserta en `tracked_team` (id=1, team_name="Real Madrid")

### 2. Suscribirse a alertas

```
POST /api/alerts/subscribe  →  { "teamId": 1, "channelType": "TELEGRAM", "destination": "987654321" }
```

- `AlertController` → **Postgres** inserta en `alert_subscription` (team_id=1, channel_type=TELEGRAM, destination="987654321")

A partir de aquí, el usuario no hace nada más. El sistema trabaja solo.

---

## Ciclo diario automático

Cada 30 minutos, todos los días, el **Heroku Scheduler** dispara el ciclo:

```
Scheduler → WorkerRunner → MatchFetchJob.run()
    │
    ▼
FootystatsClient → GET /todays-matches?date={HOY}
    │
    ▼
¿Algún partido tiene "Real Madrid" como home_team o away_team?
    │
    ├── NO → upsert en Postgres, invalida Redis, publica match.updated
    │         pero AlertHandler no encuentra "Real Madrid" en tracked_team
    │         → flujo se detiene aquí, sin notificación
    │
    └── SÍ → upsert en Postgres, invalida Redis, publica match.updated
              → AlertHandler encuentra "Real Madrid" en tracked_team
              → consulta alert_subscription: hay suscripción activa
              → publica alert.trigger en Kafka
              → NotificationHandler → NotificationRouter → TelegramChannel
              → 📱 Usuario recibe: "⚽ Real Madrid vs Atlético — 21:00 UTC"
```

---

## Ejemplo semana típica

| Día | FootyStats devuelve | ¿Real Madrid juega? | ¿Notificación? |
|-----|---------------------|---------------------|-----------------|
| Lunes | 35 partidos (ligas menores) | No | No |
| Martes | 42 partidos (Champions League) | No | No |
| Miércoles | 48 partidos (Champions League) | Sí — Real Madrid vs PSG | Sí — Telegram |
| Jueves | 30 partidos (Europa League) | No | No |
| Viernes | 20 partidos (ligas menores) | No | No |
| Sábado | 55 partidos (ligas principales) | Sí — Real Madrid vs Atlético | Sí — Telegram |
| Domingo | 50 partidos (ligas principales) | No | No |

El usuario recibe exactamente **2 notificaciones** esa semana, sin haber abierto la app.

---

## Flujo detallado (día que SÍ juega)

```
08:00  Scheduler → MatchFetchJob
           │
           ├──→ FootyStats API: 55 partidos, incluye Real Madrid vs Atlético (21:00)
           ├──→ PostgreSQL: upsert 55 partidos
           ├──→ Redis: @CacheEvict("todaysMatches")
           └──→ Kafka "match.updated" × 55 eventos
                    │
                    ▼
               AlertHandler (por cada evento):
                    ├── "Liverpool vs Arsenal" → ¿trackeado? NO → descarta
                    ├── "Barcelona vs Sevilla" → ¿trackeado? NO → descarta
                    ├── "Real Madrid vs Atlético" → ¿trackeado? SÍ
                    │       │
                    │       ├── Postgres: busca suscripciones activas para team_id=1
                    │       └── Encuentra: TELEGRAM / 987654321
                    │               │
                    │               └──→ Kafka "alert.trigger"
                    │                         │
                    │                         ▼
                    │                    NotificationHandler
                    │                         │
                    │                         ▼
                    │                    NotificationRouter.route(TELEGRAM, ...)
                    │                         │
                    │                         ▼
                    │                    TelegramChannel.send("987654321", mensaje)
                    │                         │
                    │                         ▼
                    │                    HTTP POST → api.telegram.org
                    │                         │
                    │                         ▼
                    │                    📱 "⚽ Real Madrid vs Atlético — 21:00 UTC"
                    │
                    ├── "Juventus vs Milan" → ¿trackeado? NO → descarta
                    └── ... (52 partidos más descartados)
```

---

## Limitación actual

El sistema funciona como un **radar del día actual**. Solo consulta `/todays-matches`, por lo que:

- **Sí sabe:** "Real Madrid juega HOY a las 21:00" → te notifica
- **No sabe:** "Real Madrid juega el MIÉRCOLES" → no puede avisarte con anticipación

Para notificaciones anticipadas (ej. "Real Madrid juega en 3 días"), se necesitaría un endpoint de FootyStats que devuelva el calendario futuro del equipo. Esto está fuera del alcance del MVP pero sería una extensión natural del sistema — el flujo de Kafka + AlertHandler + NotificationRouter ya está preparado, solo cambiaría la fuente de datos.

---

## Componentes involucrados

Los mismos 11 del caso de uso 1, con la diferencia de que el flujo se ejecuta **automáticamente cada día** sin intervención del usuario:

| # | Componente | Rol |
|---|------------|-----|
| 1 | **Heroku Scheduler** | Dispara el ciclo cada 30 min, todos los días |
| 2 | **Worker Dyno** | Ejecuta MatchFetchJob |
| 3 | **FootyStats API** | Devuelve los partidos del día |
| 4 | **PostgreSQL** | Persiste partidos + almacena tracked_team y alert_subscription |
| 5 | **Redis** | Caché invalidada tras cada fetch |
| 6 | **Apache Kafka** | Transporta match.updated (×N partidos) y alert.trigger (solo si hay match) |
| 7 | **AlertHandler** | Filtra: de 55 partidos, solo 1 es de Real Madrid → genera alerta |
| 8 | **NotificationRouter** | Despacha al canal correcto (TELEGRAM) |
| 9 | **Telegram Bot API** | Entrega el mensaje al usuario |
| 10 | **Web Dyno** | Disponible si el usuario quiere ver el dashboard (opcional) |
| 11 | **Papertrail** | Registra todo el ciclo en logs centralizados |
