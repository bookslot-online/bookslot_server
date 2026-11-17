# beauty_server

Spring Boot API forked from **sushiboss_server** for **bookslot.online**. Reuses auth (`/api/auth/**`), MFA (`/api/v1/mfa/**`), sessions, and JWT. Bookslot domain data uses Mongo collections prefixed `bookslot_*` (see beautyWeb schema doc).

## Run

- Java 17+, Maven wrapper `./mvnw spring-boot:run`
- MongoDB + Redis (same env vars as sushiboss)
- Default HTTP port **9999**
- Optional: `MONGODB_DATABASE=beauty`

On startup, **BookslotSeedRunner** inserts demo workspace `oksananails` (`ws_oksananails`) when missing.

In **dev** profile, **BookslotStaffSeedRunner** creates `bookslot_owner` / `demo123` (override `bookslot.seed.*`) with `SALON_OWNER` and `workspaceId=ws_oksananails`. **Never use in prod.**

Prod: `SPRING_PROFILES_ACTIVE=prod`, `MONGODB_DATABASE=beauty`, strong `JWT_SECRET`, CORS for `https://bookslot.online` and wildcard subdomains.

## Shop domain (dormant)

Legacy sushiboss e-commerce (`/api/v1/shop/**`, `shop_*` Mongo collections) remains in the codebase for reference. **bookslot.online does not use it.** Default `dev` startup seeds **bookslot** demo data only (`BookslotSeedRunner`, and `BookslotStaffSeedRunner` in `dev`). To auto-seed the shop catalog locally, add Spring profile **`shop`** (e.g. `SPRING_PROFILES_ACTIVE=dev,shop`).

## Bookslot API

| Scope | Examples |
|-------|----------|
| Public | `GET /api/v1/bookslot/public/workspaces/by-host/{hostLabel}`, `storefront`, `treatments`, `POST .../reservations:request` |
| Admin (JWT + salon roles) | `.../admin/treatments`, `portfolio`, `patrons`, `workspaces/{id}`, `reservations` |

Staff JWT may include claim `workspaceId` from `user.parameters.workspaceId` (or `bookslotWorkspaceId`).

## Tests

```bash
./mvnw test -Dtest=BookslotStorefrontServiceTest,BookslotReservationServiceTest
```

## Relation to beautyWeb

Next.js app in `/Users/s4mdeveloper/git/beautyWeb` — set `NEXT_PUBLIC_API_BASE_URL=http://localhost:9999`.