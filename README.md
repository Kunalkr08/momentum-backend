# Momentum Backend

Spring Boot REST API for Momentum's Android app. The service uses Java 21, Spring MVC, Spring Security/JWT, PostgreSQL, JPA, and Flyway. The Android app remains the owner of sensor and Health Connect collection; this backend stores summaries uploaded by an authenticated client.

## Run locally

Requirements: Java 21, Docker with Compose, and OpenSSL.

```sh
cp .env.example .env
```

Set `DB_PASSWORD` in `.env`, then generate a fresh JWT signing secret:

```sh
openssl rand -base64 32
```

Put the generated value in `JWT_SECRET_BASE64` in `.env`. Do not commit `.env` or use the development database password in production.

Start PostgreSQL and the API:

```sh
docker compose up --build
```

The API listens on `http://localhost:8080`. Flyway applies migrations on startup. Health is available at `/actuator/health`, Swagger UI at `/swagger-ui.html`, and the OpenAPI document at `/v3/api-docs`.

To run without building the API image, start only PostgreSQL with `docker compose up postgres`, then run:

```sh
./mvnw spring-boot:run
```

The local Maven process reads `.env` only if those variables are exported by the shell or your IDE; Spring does not automatically load `.env`.

## Tests and package

```sh
./mvnw test
./mvnw package
```

Unit tests do not require Docker. The PostgreSQL context test uses Testcontainers and is skipped when no Docker daemon is available. Run with Docker available to verify Flyway migrations and JPA schema validation against PostgreSQL.

## API outline

All data endpoints require `Authorization: Bearer <accessToken>`. User ownership is derived from the verified JWT subject; clients cannot choose another user's owner ID.

| Area | Routes |
| --- | --- |
| Auth | `/api/v1/auth/register`, `/login`, `/refresh`, `/logout`, `/me` |
| Habits | `/api/v1/categories`, `/api/v1/habits`, `/api/v1/habit-logs`, `/api/v1/habits/{habitId}/reminders` |
| Activity | `/api/v1/activity`, `/api/v1/activity/{yyyy-MM-dd}`, `/settings`, `/stats` |
| Finance | `/api/v1/finance/categories`, `/api/v1/transactions`, `/api/v1/budgets` |
| Goals | `/api/v1/goals` |
| Journal | `/api/v1/journal`, `/api/v1/journal/{yyyy-MM-dd}` |
| Analytics | `/api/v1/analytics/overview` |
| Sync | `POST /api/v1/sync` |
| Home feed (no sign-in) | `GET /api/v1/brief?lat=&lon=`, `GET /api/v1/news?topic=for_you\|tech\|cricket\|football\|f1`, `GET /api/v1/scores/live` |

Use Swagger UI for request/response schemas and query parameter details. Finance amounts cross the API in minor INR units (`amountMinor` / `limitMinor`); persistence uses `BigDecimal`. Activity distance and calorie values are estimates where derived from step counts.

## Home screen feed

The app's Home and News screens get weather, headlines and live scores from this server, so no provider key is ever on the phone. Every provider call is cached in memory and capped per day.

| Route | Provider | Key | Caching |
| --- | --- | --- | --- |
| `/api/v1/brief` | [Open-Meteo](https://open-meteo.com) forecast and air-quality APIs | none | 30 min per location rounded to 0.1° (`BRIEF_TTL`) |
| `/api/v1/news` | [GNews](https://gnews.io) per topic, plus [Hacker News](https://github.com/HackerNews/API) for tech | `GNEWS_API_KEY` | 90 min per topic, fetched only when asked (`NEWS_TTL`); at most 80 GNews requests a day (`GNEWS_DAILY_LIMIT`) |
| `/api/v1/scores/live` | [CricketData / CricAPI](https://cricketdata.org) `currentMatches` | `CRICAPI_KEY` | 5 min while a followed team is playing (`LIVE_SCORE_TTL`), else a check every 30 min (`IDLE_SCORE_TTL`); at most 90 requests a day (`CRICAPI_DAILY_LIMIT`) |

`FOLLOWED_TEAMS` (default `India`) lists the teams whose live matches are shown, comma separated and spelled as the provider names them (`India` does not include `India Women`). Football live scores answer in the same shape and are always empty for now. News keeps only each story's title, source, link, picture link and time; the app opens the story on the publisher's site.

Without `GNEWS_API_KEY` only the tech topic has stories (from Hacker News); without `CRICAPI_KEY` there are never live scores. When a provider fails, the last good answer is served.

## Configuration

See `.env.example` and `src/main/resources/application.yml`. Production deployments must provide a strong, private JWT key, managed PostgreSQL credentials, TLS termination, restricted CORS origins where relevant, and operational backups/monitoring. Do not expose actuator endpoints beyond health probes without an explicit security policy.

Android sync contract and Room migration prerequisites are documented in [docs/ANDROID_INTEGRATION.md](docs/ANDROID_INTEGRATION.md).
