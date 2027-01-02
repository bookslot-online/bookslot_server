# Cash tendered amount & courier change float

**Date:** 2026-08-04  
**Status:** Approved (approach 1)  
**Depends on:** terminal-on-delivery payment (cash-only feature)

## Goal

When payment is **cash on delivery**, capture the bill denomination the customer will pay with, compute change, put it in the order/iiko comment, and show the cashier how much change float to give the courier from the till.

## Rules

- Applies only to `CASH_ON_DELIVERY` (not terminal, not card).
- Field required on customer cart and venue quick-create.
- `cashTenderedCents >= order.totalCents`; otherwise reject with a clear “less than order total” error.
- Persist `cashTenderedCents` on `ShopOrder`.
- `changeDueCents = cashTenderedCents - totalCents` (for display / float).
- Append a fixed cash-change line to iiko `comment` (alongside existing address note).
- Venue + courier UIs show tendered amount and “give courier from till: {change}”.

## Non-goals

- Terminal / card tendered amount
- Re-validating tendered when venue later adds lines (display still uses current total; change may shrink)
