# Android API and Sync Integration

This document describes the backend contract and the work required before enabling remote sync in the Android app. Android now has a Retrofit-backed account registration/login flow and stores refresh tokens encrypted with Android Keystore. Local habit, activity, finance, goal, and journal data is still Room-only: the app does not yet have a durable server outbox, UUID mapping, or server revision metadata. Do not enable background uploads until those client changes are implemented and migrated.

## Base URL and authentication

Use `https://<host>/api/v1` in production. The debug build defaults to `http://10.0.2.2:8080/` for the Android Emulator. For a physical device, pass `-PmomentumBackendUrl=http://<development-machine-LAN-IP>:8080/` when building, and allow the device through the host firewall. For a deployed backend, configure an HTTPS URL with the same Gradle property. Debug-only Android manifest configuration permits local cleartext HTTP; release does not.

1. Register with `POST /auth/register` or log in with `POST /auth/login`, sending `email`, `password`, and (for registration) `displayName`.
2. Keep the returned access token in memory where practical and attach `Authorization: Bearer <accessToken>` to protected requests.
3. When the access token expires, call `POST /auth/refresh` with the current `refreshToken`. The endpoint rotates it; persist the newly returned refresh token atomically and discard the old one.
4. Call `POST /auth/logout` with the refresh token to revoke it. `GET /auth/me` returns the authenticated profile.

Protect refresh tokens using Android Keystore-backed encrypted storage. Never log credentials, access tokens, or refresh tokens.

The account screen is available from **Profile → Account**. Registration, login,
refresh-on-account-screen entry, and logout are connected. Account authentication
does not upload local records; the rest of the app continues to work offline.

## API areas

All paths below are relative to `/api/v1`:

| Data | Routes |
| --- | --- |
| Habit categories | `GET/POST /categories`, `PUT/DELETE /categories/{id}` |
| Habits | `GET/POST /habits`, `GET/PUT/DELETE /habits/{id}` |
| Habit logs | `GET/POST /habit-logs`, `DELETE /habit-logs/{id}` |
| Reminders | `GET/POST /habits/{habitId}/reminders`, `PUT/DELETE /habits/{habitId}/reminders/{reminderId}` |
| Activity | `GET/PUT/DELETE /activity/{dateKey}`, `GET /activity?from=YYYY-MM-DD&to=YYYY-MM-DD`, `GET/PUT /activity/settings`, `GET /activity/stats?from=...&to=...` |
| Finance | `/finance/categories`, `/transactions`, `/budgets` |
| Goals | `/goals` |
| Journal | `GET /journal?from=...&to=...`, `GET/PUT/DELETE /journal/{dateKey}` |
| Analytics | `GET /analytics/overview?from=...&to=...` |

Full schemas are published at `/v3/api-docs` and `/swagger-ui.html`.

## Activity tracking

The Android client owns `SensorManager` and Health Connect permissions and collection. The backend does not access device sensors or Health Connect and cannot provide real-time background device readings. Upload one reconciled daily summary using `PUT /activity/{dateKey}`. `dateKey` is the user's local calendar date (`yyyy-MM-dd`); include `dataSource` (`HEALTH_CONNECT` or `PHONE_SENSOR`), summary values, optional hourly buckets, and `lastSyncedAt`.

A date has one daily summary. Replacing it with another source replaces the previous totals; never sum Health Connect and sensor values together. The returned summary includes a server UUID, timestamps, version, and hourly data. Use `/activity/stats` for historical aggregate statistics. Treat distance and calorie values as estimates.

## Sync protocol

`POST /sync` accepts at most 100 mutations and returns upload results plus a page from the server change feed. `pageSize` defaults to 100 and is capped at 200. A request has this shape:

```json
{
  "cursor": 0,
  "pageSize": 100,
  "changes": [
    {
      "mutationId": "c576f954-6c47-4e42-9ba9-661ea38575da",
      "entityType": "HABIT",
      "entityId": "f17488ea-3914-45ee-a93c-184e92c96835",
      "operation": "UPSERT",
      "baseVersion": null,
      "payload": {
        "name": "Read",
        "description": "",
        "iconName": "book",
        "colorHex": "#A8F0BC",
        "trackingType": "BOOLEAN",
        "targetValue": 1,
        "targetUnit": "check",
        "frequency": "DAILY",
        "scheduleDaysMask": 0,
        "targetCountPerWeek": 7,
        "restDaysMask": 0,
        "status": "ACTIVE",
        "timeZoneId": "Asia/Kolkata"
      }
    }
  ]
}
```

Supported `entityType` values: `HABIT_CATEGORY`, `HABIT`, `HABIT_LOG`, `HABIT_REMINDER`, `ACTIVITY_SUMMARY`, `ACTIVITY_SETTINGS`, `FINANCE_CATEGORY`, `TRANSACTION`, `BUDGET`, `GOAL`, and `JOURNAL`. Operations are `UPSERT` and `DELETE`.

For a new server record, send `baseVersion: null`; after acceptance, retain the returned `serverVersion`. For later edits or deletes, send that version as `baseVersion`. Every queued mutation must have a stable, newly generated `mutationId`; retry the exact same mutation with the same ID after network failure. Reusing an ID with a changed request is rejected. Do not treat `REJECTED` or `CONFLICT` as success; retain the local change and surface/reconcile the reason.

The response contains:

- `uploads`: per-mutation status (`ACCEPTED`, `CONFLICT`, `REJECTED`), server version and error details.
- `changes`: server updates with cursor, entity type/ID, operation, version, update timestamp and payload. `DELETE` entries are tombstones.
- `nextCursor` and `hasMore`: save the cursor only after applying all returned changes transactionally. If `hasMore` is true, fetch another page using `nextCursor` and an empty `changes` list.

Cursors are account-scoped in use; never reuse one across signed-in users. The server uses opaque increasing sequence values, so clients should store and return them without interpretation.

## Required Android persistence work before sync

The existing Room model is not yet a safe remote-sync schema:

- Some built-in habit/category IDs are string identifiers; the backend contract requires UUID entity IDs.
- Habit logs and journal entries use natural/composite local keys, while remote records need stable UUID mapping.
- Activity uses a local generated numeric ID and is naturally addressed by date on the server.
- Local entities do not yet have an outbox mutation ID, server `version`, or durable conflict state.

Before enabling sync, add a Room migration that preserves local primary keys and data while adding remote UUID mappings (or a mapping table), server revision, deletion metadata, and a durable outbox. Define stable identities for date-keyed journal/activity records and `(habitId, dateKey)` logs. Queue immutable payload snapshots in the same Room transaction as each local edit. Do not replace existing primary keys or discard unsynced rows.

Process each sync cycle with these steps:

1. Read a bounded batch of pending outbox mutations.
2. Upload them with stable mutation IDs and each record's base version.
3. Mark only `ACCEPTED` mutations as acknowledged; keep conflicts/rejections for explicit resolution.
4. Apply the server change page and save its cursor atomically with the local upserts/tombstones.
5. Continue paging while `hasMore` is true.

Run sync on app foreground and via constrained WorkManager work; network/background timing is controlled by Android and is not real-time. Keep all existing features usable offline.

## Error handling and privacy

Validation and domain errors use a consistent JSON error response with a stable `code`. A `401` requires re-authentication/refresh; a `409` indicates a version or uniqueness conflict; a `400` indicates invalid input. Do not silently drop local changes after any error. All API records are scoped to the authenticated user; do not send a user ID as an ownership authority.
