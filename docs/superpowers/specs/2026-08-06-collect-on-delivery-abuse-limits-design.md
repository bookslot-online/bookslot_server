# Collect-on-delivery abuse limits

**Date:** 2026-08-06
**Status:** Draft (pending approval)
**Depends on:** terminal-on-delivery payment (`ShopPaymentMethods`, collect-on-delivery predicate)
**Repos:** `sushiboss_server`, `sushiboss_ui`

## Goal

Stop a single customer from stacking many unpaid cash/terminal-on-delivery orders and refusing them at the door, by (a) capping simultaneous active unpaid collect-on-delivery orders per identity, scaled by the customer's good-faith history, and (b) escalating repeat offenders to card-only for progressively longer windows, with a clear customer-facing message and a staff override for trusted regulars.

## Non-goals

- No change to Stripe / online `CARD` checkout (banned customers can still pay by card online).
- No deposit / card pre-auth to unlock collect-on-delivery.
- No IP / device fingerprinting as a primary signal.
- No per-address limits (address is gameable and is not the risk carrier — the person at the door is).
- No retroactive changes to existing orders; new rules apply to new order creation only.

## Approach

Two independent layers, both keyed on **identity = normalized phone OR customer login**, evaluated by one service on both creation channels (customer cart + venue quick order):

1. **Outstanding cap** — at most `capForCustomer` active unpaid collect-on-delivery orders at once; cap grows with delivered+paid history.
2. **Unpaid-delivery ban** — each delivered-unpaid collect-on-delivery order escalates a card-only ban: 1 → 30 days, 2 → 180 days, 3+ → 365 days, counted from the most recent delivered-unpaid order.

Both reuse the existing `VenueCustomerOrderEligibilityService` + `VenueCustomerOrderBlockReason` + `UserVenueOrderEligibility.hasOverride` escape hatch.

---

## 1. Domain model

### `VenueCustomerOrderBlockReason` (extend)

```text
PAYMENT_ISSUE                     // existing
DELIVERED_UNPAID                  // existing — kept for legacy lookup display
OUTSTANDING_COLLECT_ON_DELIVERY   // new — too many active unpaid COD
UNPAID_DELIVERY_BAN               // new — in an active card-only ban window
```

The eligibility service now reports `UNPAID_DELIVERY_BAN` (with `banDaysLeft`) instead of the bare `DELIVERED_UNPAID` flag, so the UI can show the remaining days.

### New checkout block info on `ShopCheckoutOptionsDTO`

```text
cashOnDeliveryEnabled: boolean              // existing — now also false when banned / cap reached
cashOnDeliveryBlockReason: enum | null     // new: NONE | NO_PRIOR_DELIVERY | UNPAID_DELIVERY_BAN | OUTSTANDING_LIMIT
cashOnDeliveryBanDaysLeft: int | null      // new: days remaining when reason = UNPAID_DELIVERY_BAN
```

### Ban computation (stateless, from order history)

No new table. Derived from delivered-unpaid collect-on-delivery orders:

- `deliveredUnpaidCount(phone, login)` = orders where collect-on-delivery AND `paymentStatus = UNPAID` AND `fulfillmentStatus = DELIVERED`.
- `latestDeliveredUnpaidAt(phone, login)` = max `updatedAt` among those.
- `banDurationDays(count)` = `1 → 30`, `2 → 180`, `>=3 → 365` (configurable).
- `banUntil = latestDeliveredUnpaidAt + banDurationDays(count)`.
- `currentlyBanned = deliveredUnpaidCount > 0 AND now < banUntil`.

The window always restarts from the **most recent** delivered-unpaid order, so a repeat offense during a ban both escalates the tier and resets the clock.

### Outstanding cap computation (stateless)

- `activeUnpaidCount(phone, login)` = orders where collect-on-delivery AND `paymentStatus = UNPAID` AND `fulfillmentStatus NOT IN {DELIVERED, CANCELLED}` AND `createdAt > now − outstandingWindowHours` (default 72h; safety so a stuck order ops forgot to cancel can't block forever — cancellation is still the primary clearing mechanism).
- `deliveredPaidCount(phone, login)` = orders where collect-on-delivery AND `paymentStatus = PAID` AND `fulfillmentStatus = DELIVERED`.

`capForCustomer`:

| deliveredUnpaidCount | deliveredPaidCount | cap |
|---|---|---|
| 0 | 0–2 | 1 |
| 0 | 3–10 | 2 |
| 0 | 11+ | 3 |
| > 0 (ban expired, leash) | any | 1 |
| > 0 (ban active) | any | 0 (COD blocked) |

---

## 2. Backend behaviour

### `VenueCustomerOrderEligibilityService.check(phone, login)`

Order of checks (first match wins); `hasOverride(user)` short-circuits to eligible:

1. blank phone → eligible (unchanged).
2. `currentlyBanned` → `blocked(UNPAID_DELIVERY_BAN)` with `banDaysLeft`.
3. `activeUnpaidCount >= capForCustomer` → `blocked(OUTSTANDING_COLLECT_ON_DELIVERY)`.
4. existing `PAYMENT_ISSUE` cancellation check → `blocked(PAYMENT_ISSUE)` (unchanged).
5. else eligible.

`VenueCustomerOrderEligibility` gains an optional `banDaysLeft` (Integer) carried only with `UNPAID_DELIVERY_BAN`.

### `ShopOrderService.checkoutOptions(customerLogin)`

`cashOnDeliveryEnabled` becomes:

```text
hasDeliveredOrder(login)
  AND NOT currentlyBanned(login)
  AND activeUnpaidCount(login) < capForCustomer(login)
```

Populate `cashOnDeliveryBlockReason` / `cashOnDeliveryBanDaysLeft` from whichever condition failed (precedence: `UNPAID_DELIVERY_BAN` > `NO_PRIOR_DELIVERY` > `OUTSTANDING_LIMIT`).

### `ShopOrderService.createOrder` (customer cart)

Before creating a collect-on-delivery order, call `venueCustomerOrderEligibilityService.assertEligible(user.getPhone(), login)` (same as venue path). On `UNPAID_DELIVERY_BAN` throw with a message that includes `banDaysLeft` so the cart can surface it. The existing "available after first delivered order" message stays for the `NO_PRIOR_DELIVERY` case.

### `ShopOrderService.createVenueOrder` (venue quick order)

Already calls `assertEligible`. No structural change — richer block info flows through the existing lookup response (`VenueCustomerLookupApi` gains `banDaysLeft`).

### Staff override

`UserVenueOrderEligibility.hasOverride(user)` bypasses both the ban and the outstanding cap (unchanged), so a trusted regular with a stuck order can still be served by staff. Override does **not** bypass `PAYMENT_ISSUE` (unchanged).

### Courier mark-paid / delivered

Unchanged. A delivered-unpaid order is the trigger event for the ban; no extra write is needed because the ban is derived from order state.

---

## 3. Frontend behaviour

### Cart (`shop/cart/page.tsx`)

- `cashOnDeliveryEnabled` still drives the lock state of cash + terminal radios (existing).
- New: when `cashOnDeliveryBlockReason` is present, show a tailored message above the payment radios:
  - `NO_PRIOR_DELIVERY` → existing `cartPayCashLockedTooltip` copy.
  - `UNPAID_DELIVERY_BAN` → new `cartPayCashBannedTooltip` with `{days}` interpolation (`cashOnDeliveryBanDaysLeft`).
  - `OUTSTANDING_LIMIT` → new `cartPayCashOutstandingTooltip`.
- On submit rejection with a ban message, surface the same message in the existing error slot.
- Reset payment to `CARD` whenever `cashOnDeliveryEnabled` is false (existing behaviour already does this).

### Venue create dialog (`VenueCreateOrderDialog`)

- Lookup result already renders `blockReason`. Add:
  - `UNPAID_DELIVERY_BAN` → red badge with `venue.createOrderBlockedBan` + `{days}`.
  - `OUTSTANDING_COLLECT_ON_DELIVERY` → red badge with `venue.createOrderBlockedOutstanding`.
- Keep existing `PAYMENT_ISSUE` / `DELIVERED_UNPAID` rendering.

### i18n keys (all locales that have cash equivalents)

| Key | Purpose |
|-----|--------|
| `shop.cartPayCashBannedTooltip` | Cart: banned message with `{days}` |
| `shop.cartPayCashOutstandingTooltip` | Cart: outstanding-limit message |
| `venue.createOrderBlockedBan` | Venue dialog: banned badge with `{days}` |
| `venue.createOrderBlockedOutstanding` | Venue dialog: outstanding badge |

---

## 4. Error handling & edge cases

| Case | Expected |
|------|----------|
| New customer, 0 delivered, tries COD | `NO_PRIOR_DELIVERY` — existing message, CARD only |
| Customer with 1 delivered-unpaid, within 30d | `UNPAID_DELIVERY_BAN`, COD locked, CARD available, message shows days left |
| Ban expired, delivered-unpaid count still > 0 | Not banned; cap = 1 (leash) |
| 2nd delivered-unpaid during a 30d ban | Escalates to 180d, clock restarts from new event |
| Active unpaid order stuck in NEW > 72h | Falls out of `activeUnpaidCount` (window); ops should cancel it |
| Customer at cap, tries another COD | `OUTSTANDING_COLLECT_ON_DELIVERY` rejected |
| Staff override on banned customer | Eligible; COD allowed (ban + cap bypassed) |
| Override on PAYMENT_ISSUE | Not bypassed (unchanged) |
| Guest (no login), phone-only | All checks key on normalized phone |
| Customer logs in after guest COD orders | Phone + login both queried; counts merge via OR |
| Existing open COD orders at deploy time | Unaffected; rules apply to next creation |

**Parity rule:** both layers apply equally to cash and terminal-on-delivery.

---

## 5. Testing

### Server

- `VenueCustomerOrderEligibilityServiceTest`:
  - 0 delivered-unpaid, 0 active → eligible
  - 1 delivered-unpaid within 30d → `UNPAID_DELIVERY_BAN` + correct `banDaysLeft`
  - 1 delivered-unpaid, 40d later → eligible, cap = 1
  - 2 delivered-unpaid, latest within 180d → banned, 180d tier
  - 3 delivered-unpaid → 365d tier
  - active unpaid == cap → `OUTSTANDING_COLLECT_ON_DELIVERY`
  - override → eligible for ban and cap; not for `PAYMENT_ISSUE`
  - cap tiers: 0/2/3-10/11+ delivered-paid → caps 1/1/2/3
- `ShopOrderService` (focused integration):
  - customer `createOrder` COD while banned → throws with days
  - customer `createOrder` COD at cap → throws
  - `checkoutOptions` returns correct `cashOnDeliveryBlockReason` + `banDaysLeft`
  - venue `createVenueOrder` while banned → throws (unless override)
- New repo query tests: counts and latest-timestamp by phone and by login.

### UI

- Cart renders the three block-reason messages; resets to CARD when locked.
- Venue dialog renders `UNPAID_DELIVERY_BAN` and `OUTSTANDING_COLLECT_ON_DELIVERY` badges with days.
- Manual smoke: banned customer sees COD locked + message; can still pay by CARD.

---

## 6. Config / ops

| Property | Env | Default |
|----------|-----|---------|
| `shop.venue.collect-on-delivery.ban-durations-days` | `SHOP_COD_BAN_DURATIONS_DAYS` | `30,180,365` |
| `shop.venue.collect-on-delivery.outstanding-window-hours` | `SHOP_COD_OUTSTANDING_WINDOW_HOURS` | `72` |
| `shop.venue.collect-on-delivery.cap-tiers-paid` | `SHOP_COD_CAP_TIERS_PAID` | `3,11` (thresholds for cap 2 and 3) |

Ops runbook: a stuck order must be moved to `CANCELLED` to clear an outstanding cap; a ban can only be lifted early via staff override on the user (no global config bypass).

---

## 7. Implementation order (suggested)

1. Server: extend enum + `VenueCustomerOrderEligibility` (`banDaysLeft`); new repo queries; `VenueCustomerOrderEligibilityService` rules + tests.
2. `ShopCheckoutOptionsDTO` fields; `checkoutOptions` + `createOrder` wiring + tests.
3. `VenueCustomerLookupApi` `banDaysLeft`; venue dialog UI badges.
4. Cart block-reason messages + i18n keys (all locales).
5. Config + ops runbook.
6. Smoke both apps end-to-end: banned customer, cap-reached customer, override.

---

## 8. Success criteria

- A customer cannot stack more than their cap of active unpaid cash/terminal orders.
- A customer who refuses a delivered COD order is card-only for 30/180/365 days and sees the remaining days in the cart.
- Banned / capped customers can still order online by card.
- Staff override unblocks trusted regulars for the ban and the cap.
- No regression to online CARD, existing cash/terminal orders, or the `PAYMENT_ISSUE` path.
