# bookslot_server

Spring Boot API forked from **sushiboss_server** for **bookslot.online**. Reuses auth (`/api/auth/**`), MFA (`/api/v1/mfa/**`), sessions, and JWT. Bookslot domain data uses Mongo collections prefixed `bookslot_*`.

This repo is **bookslot_server** (not `beauty_server`). The Next.js app is **bookslot_ui** at `/Users/s4mdeveloper/git/bookslot_ui`.

## Run

- Java 17+, Maven via `./scripts/mvn.sh` (portable Apache Maven under `.tools/`) or IntelliJ: `/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn`
- MongoDB + Redis (same env vars as sushiboss)
- Default HTTP port **9999**
- Optional: `MONGODB_DATABASE=bookslot`

```bash
SPRING_PROFILES_ACTIVE=dev MONGODB_DATABASE=bookslot ./scripts/mvn.sh spring-boot:run -DskipTests
```

On startup, **BookslotSeedRunner** inserts demo workspace `velvetnails` (`ws_oksananails`) when missing, and rebrands an existing Oksana demo in place.

In **dev** profile, **BookslotStaffSeedRunner** creates `bookslot_owner` / `demo123` (override `bookslot.seed.*`) with `SALON_OWNER` and `workspaceId=ws_oksananails`. **Never use in prod.**

Prod: `SPRING_PROFILES_ACTIVE=prod`, `MONGODB_DATABASE=bookslot`, strong `JWT_SECRET`, CORS for `https://bookslot.online` and `https://*.bookslot.online`. Apex is the platform; salon sites are `{hostLabel}.bookslot.online`.

## Shop domain (dormant)

Legacy sushiboss e-commerce (`/api/v1/shop/**`, `shop_*` Mongo collections) remains in the codebase for reference. **bookslot.online does not use it.** Default `dev` startup seeds **bookslot** demo data only (`BookslotSeedRunner`, and `BookslotStaffSeedRunner` in `dev`). To auto-seed the shop catalog locally, add Spring profile **`shop`** (e.g. `SPRING_PROFILES_ACTIVE=dev,shop`).

## Bookslot API

| Scope | Method | Path |
|-------|--------|------|
| Public | `GET` | `/api/v1/bookslot/public/workspaces/by-host/{hostLabel}` (published only) |
| Public | `GET` | `/api/v1/bookslot/public/storefront?workspaceId=` |
| Public | `GET` | `/api/v1/bookslot/public/treatments?workspaceId=` |
| Public | `POST` | `/api/v1/bookslot/public/reservations:request` |
| Admin (JWT + salon roles) | | `.../admin/treatments`, `portfolio`, `patrons`, `workspaces/{id}`, `reservations` |

Staff JWT may include claim `workspaceId` from `user.parameters.workspaceId` (or `bookslotWorkspaceId`). After onboarding create, the API issues a **new access token** with that claim. Admin resolution does **not** fall back to `ws_oksananails`.

### Onboarding (JWT, authenticated)

| Method | Path | Notes |
|--------|------|--------|
| `GET` | `/api/v1/bookslot/public/host-labels/{label}/available` | Unauthenticated. `{ available, reason }` (`ok` / `invalid` / `reserved` / `taken`). |
| `POST` | `/api/v1/bookslot/onboarding/workspaces` | Body `{ hostLabel }`. Creates unpublished workspace, binds user `workspaceId`, returns workspace + `accessToken`. Second distinct label for the same user → `409 workspace_already_exists`. |
| `PUT` | `/api/v1/bookslot/onboarding/workspaces/{id}/treatments` | Replace treatment list. Unpublished until workspace publish. |
| `POST` | `/api/v1/bookslot/onboarding/workspaces/{id}:publish` | Requires ≥1 treatment. Makes `GET .../by-host/{hostLabel}` public. |

Brand, city, tagline, photos, hours: `PATCH /api/v1/bookslot/admin/workspaces/{id}` (salon JWT).

`hostLabel`: 3–32 chars, `^[a-z0-9]([a-z0-9-]*[a-z0-9])$`. Reserved: `www`, `api`, `admin`, `app`, `mail`, `static`, `assets`, `auth`, `onboarding`, `localhost`, `bookslot`.

## Tests

```bash
./scripts/mvn.sh -o test -Dtest=BookslotHostLabelServiceTest,BookslotOnboardingServiceTest,BookslotStorefrontServiceTest,BookslotReservationServiceTest
```

## Relation to bookslot_ui

Next.js app in `/Users/s4mdeveloper/git/bookslot_ui` — set `NEXT_PUBLIC_API_BASE_URL=http://localhost:9999`. Local platform: `http://localhost:3000`. Demo salon: `http://velvetnails.localhost:3000`. Production onboarding/DNS: `bookslot_ui/docs/PRODUCTION.md`. Step-by-step deploy (UA): `bookslot_ui/docs/DEPLOY-POKROKOVO-UA.md`.
