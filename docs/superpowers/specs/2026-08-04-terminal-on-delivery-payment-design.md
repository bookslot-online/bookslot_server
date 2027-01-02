# Terminal-on-delivery payment

**Date:** 2026-08-04  
**Status:** Approved direction (approach 1)  
**Repos:** `sushiboss_server`, `sushiboss_ui`

## Goal

Add **payment by courier card terminal** as a first-class shop payment method that behaves like **cash on delivery** everywhere: same unlock gate, unpaid until courier confirms collection, same delivery confirmation rules — while remaining distinct in UI labels and iiko export.

## Non-goals

- No change to Stripe / online `CARD` checkout flow
- No separate unlock flag for terminal vs cash
- No real POS / terminal hardware integration (courier only confirms payment was taken)
- No analytics revenue split by terminal vs cash in this change (labels only where payment method is already shown)

## Approach

New enum value `TERMINAL_ON_DELIVERY` plus a shared **collect-on-delivery** predicate used by all cash-like rules. Avoid duplicating parallel flows; avoid burying terminal as a subtype of cash.

---

## 1. Domain model

### `ShopPaymentMethod`

```text
CARD
CASH_ON_DELIVERY
TERMINAL_ON_DELIVERY   // new
```

### Shared helper

Introduce a small package-visible (or public) utility used by services and tests, e.g. `ShopPaymentMethods`:

| Method | Meaning |
|--------|---------|
| `isCollectOnDelivery(method)` | `CASH_ON_DELIVERY` \|\| `TERMINAL_ON_DELIVERY` |
| `isVenueCreatable(method)` | same as collect-on-delivery (venue cannot create online CARD orders) |

All former `== CASH_ON_DELIVERY` checks that encode **collection rules** must use `isCollectOnDelivery`. Checks that are cash-**label**-specific stay cash-only (there should be almost none in business logic).

### Order lifecycle (collect-on-delivery)

1. Create → `paymentStatus = UNPAID`, `draft = false`, no Stripe session
2. Sync to iiko immediately (same as cash today)
3. Fulfillment advances as today
4. Courier marks `DELIVERED` and may set `markPaid=true` → `paymentStatus = PAID`
5. Courier cannot complete delivery in UI without confirming payment was collected while still `UNPAID`

---

## 2. Backend behaviour

### Unlock gate (customer cart)

- Keep API field name `cashOnDeliveryEnabled` on `ShopCheckoutOptionsDTO` for backward compatibility.
- Semantics: **collect-on-delivery methods unlocked** (cash **and** terminal) after the customer has at least one non-draft `DELIVERED` order — existing `isCashOnDeliveryAllowed` logic, reused as-is.
- Customer `createOrder`:
  - If method is collect-on-delivery and gate is false → `400` with message:
    `"Cash or terminal on delivery is available after your first successfully delivered order"`.
  - If method is `TERMINAL_ON_DELIVERY` and gate is true → create like cash, with `paymentMethod = TERMINAL_ON_DELIVERY`.
  - After the CARD branch, require `isCollectOnDelivery(request.getPaymentMethod())`; persist that method. Never rewrite terminal → cash.

### Venue create / quick group order

- Add required `paymentMethod` to `CreateVenueShopOrderRequestDTO`.
- Allowed values: only collect-on-delivery (`CASH_ON_DELIVERY`, `TERMINAL_ON_DELIVERY`).
- Reject `CARD` (and null) with a clear `400`.
- Default is **not** applied silently on the server if the client omits the field — client always sends it; UI default is cash.
- Persist chosen method; stop hardcoding `CASH_ON_DELIVERY` in `createVenueOrder`.

### Courier mark paid

- Rename `assertCourierMarkPaidCash` → `assertCourierMarkPaidCollectOnDelivery`.
- Allow when `isCollectOnDelivery(method)` and `paymentStatus == UNPAID`.
- Error strings mention cash or terminal collection (not cash-only).
- `CourierPatchShopOrderDTO` comment: mark paid for collect-on-delivery methods.
- Existing rule remains: fulfillment must already be `DELIVERED` before `markPaid` (same as today). Courier UI sends `DELIVERED` + `markPaid` together when confirming.

### iiko

- New config: `shop.iiko.terminal-payment-type-id` / `ShopIikoProperties.terminalPaymentTypeId` / env `SHOP_IIKO_TERMINAL_PAYMENT_TYPE_ID`.
- `buildPayment`:
  - `CARD` → existing card id, kind `Card`
  - `CASH_ON_DELIVERY` → cash id, kind `Cash`
  - `TERMINAL_ON_DELIVERY` → **terminal** id, kind **`Card`**
- Fail fast with require() if terminal id missing when exporting a terminal order (same pattern as cash/card).

### Stripe / surcharge

- Stripe webhooks continue to ignore non-`CARD` orders.
- `surchargeDueAtDelivery` remains CARD-only (unchanged).
- Collect-on-delivery orders stay fully due at delivery (`UNPAID` until courier confirms).

---

## 3. Frontend behaviour

### Shared types / labels

- Payment union where used: `"CARD" | "CASH_ON_DELIVERY" | "TERMINAL_ON_DELIVERY"`.
- Helper `isCollectOnDeliveryPayment(method)` in UI (mirror server) for courier + any shared checks.
- `shopPaymentMethodLabel`: map `TERMINAL_ON_DELIVERY` → new `ordersPayTerminal` profile string.

### Cart / summary (`shop/cart/page.tsx`)

- Third radio beside cash: terminal.
- Lock both cash and terminal radios when `!cashOnDeliveryEnabled`.
- Update `cartPayCashLockedTooltip` copy so it covers cash **and** terminal (one shared tooltip for both locked radios).
- Reset payment to `CARD` if gate turns off while either collect method is selected.
- Submit `paymentMethod` as selected (including `TERMINAL_ON_DELIVERY`).
- Summary / order-complete surfaces that show method use `shopPaymentMethodLabel` so terminal appears once labels exist.

### Venue create dialog (`VenueCreateOrderDialog`)

- Payment section: **Cash** | **Terminal** radios (default cash).
- Include `paymentMethod` in `CreateVenuePhoneOrderPayload` / POST body.
- No online CARD option here.

### Venue console

- Existing payment method display via labels — no special logic beyond label support.
- No courier-style collection checkbox on venue (collection stays courier responsibility).

### Courier (`courier/page.tsx`)

- Rename `orderNeedsCashConfirm` → `orderNeedsPaymentConfirm` = collect-on-delivery && `UNPAID`.
- Rename local state `cashCollectedById` → `paymentCollectedById`.
- Checkbox label:
  - cash → `courierCashCollected`
  - terminal → `courierTerminalCollected`
- Error when confirming without checkbox: `courierPaymentConfirmationRequired` (covers both methods; retire cash-only required string from call sites).
- `markPaid` when collect-on-delivery + unpaid + checkbox checked (same as cash today).

### i18n

Add keys (all shop/profile locales that already have cash equivalents):

| Key | Purpose |
|-----|---------|
| `shop.cartPayTerminal` | Cart radio |
| `shop.cartPayCashLockedTooltip` | Update copy to cover cash **or** terminal if it currently mentions only cash |
| `profile.ordersPayTerminal` | Lists / detail |
| `profile.courierTerminalCollected` | Courier checkbox |
| `profile.courierPaymentConfirmationRequired` | Shared error when delivery confirm without payment checkbox |
| `venue.createOrderPayCash` / `venue.createOrderPayTerminal` | Payment radios in create / quick group dialog |

Static `/payment` page already describes courier terminal — leave as-is unless wording contradicts the new cart label; no requirement to change in this work.

---

## 4. Error handling & edge cases

| Case | Expected |
|------|----------|
| Customer picks terminal without gate | Server rejects; UI disables option |
| Venue sends `CARD` | `400` |
| Venue omits `paymentMethod` | `400` (validation `@NotNull`) |
| Courier `markPaid` on CARD order | Rejected by state assert |
| Courier delivers terminal order without checkbox | UI blocks; if API called with markPaid false while UNPAID, order can become DELIVERED still unpaid — **same as cash today**; do not tighten API beyond cash parity unless fixing both |
| Missing iiko terminal payment type id | Export fails with clear config key name when strict mode requires it |
| Unknown payment method string from old clients | Jackson enum fails request; UI never sends unknown values |
| Existing open cash orders | Unaffected |
| Booking / CARD-only booking path | Unchanged (`BookingService` stays CARD-only) |

**Parity rule:** any behaviour change to collect-on-delivery must apply equally to cash and terminal unless explicitly label/iiko mapping.

---

## 5. Testing

### Server

- `ShopPaymentMethods` / state service: markPaid ok for cash + terminal + UNPAID; fail for CARD; fail if already PAID.
- `ShopOrderService` (unit or focused integration):
  - terminal create rejected without prior delivery; accepted after
  - venue create accepts terminal; rejects CARD
  - create persists `TERMINAL_ON_DELIVERY` (not rewritten to cash)
- iiko `buildPayment` (extract or package-private test): terminal → Card kind + terminal payment type id; cash unchanged; card unchanged.
- Existing cash tests updated to still pass; add terminal twin cases where cash was the only collect method.

### UI

- Label helper maps `TERMINAL_ON_DELIVERY` → `ordersPayTerminal`.
- Extract `isCollectOnDeliveryPayment` and unit-test it (true for cash + terminal, false for CARD / unknown).
- Manual smoke: cart radios lock/unlock; venue create sends method; courier checkbox for a terminal order.

---

## 6. Config / ops

| Property | Env |
|----------|-----|
| `shop.iiko.terminal-payment-type-id` | `SHOP_IIKO_TERMINAL_PAYMENT_TYPE_ID` |

Must be set in environments where iiko sync is enabled and terminal orders will be created; otherwise export fails the same way missing cash/card ids do today.

---

## 7. Implementation order (suggested)

1. Server domain helper + enum + state service + iiko config/mapping + create/venue/courier paths + tests  
2. UI labels + cart radios + venue payload/dialog + courier confirm  
3. Wire config in prod/local examples  
4. Smoke both apps end-to-end with a terminal order

---

## 8. Success criteria

- Customer can choose terminal next to cash when unlock gate is open; cannot when closed.
- Venue / quick group order can choose cash or terminal; order stores the chosen method.
- Courier must confirm payment collection for unpaid terminal orders before UI allows delivery complete; `markPaid` works like cash.
- iiko receives terminal orders with kind `Card` and dedicated payment type id.
- No regression to online CARD or existing cash orders.
