/**
 * MIGRATE (existing seed): Set Philadelphia 50 / 50
 * Source: https://praha.sushiboss.cz/set-philadelphia-50-50-p742c57c71/
 * Target: shop_products._id = "set_philadelphia5050" (seed row — update + catalog slot)
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-50-50.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-50-50.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_philadelphia5050";
const legacyUrl = "https://praha.sushiboss.cz/set-philadelphia-50-50-p742c57c71/";
/** Slot 31 = right after Set Maki Paki (previous submission). Already at this slot — update in place. */
const SORT_SLOT = 31;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет «Philadelphia» 50/50",
    cs: "Set Philadelphia 50 / 50",
    en: "Philadelphia 50/50 Set",
    de: "Set Philadelphia 50 / 50",
    fr: "Set Philadelphia 50 / 50",
    es: "Set Philadelphia 50 / 50",
    "pt-BR": "Set Philadelphia 50 / 50",
  },
  weightGrams: 779,
  priceCents: NumberLong("49900"),
  imagePath: "/images/products/sets/set_philadelphia_50_50.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia 4 ks",
        "roll Philadelphia v avokádu s tuňákem 4 ks",
        "roll Philadelphia s tuňákem 4 ks",
        "roll Philadelphia v sezamu 4 ks",
        "roll Ryba v nori",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 1 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "24 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia 4 шт",
        "рол Philadelphia в авокадо з тунцем 4 шт",
        "рол Philadelphia з тунцем 4 шт",
        "рол Philadelphia в кунжуті 4 шт",
        "рол «Ryba v nori»",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 1 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "24 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll 4 pcs",
        "Philadelphia roll in avocado with tuna 4 pcs",
        "Philadelphia roll with tuna 4 pcs",
        "Philadelphia roll in sesame 4 pcs",
        "Fish in nori roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 1 pc, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia 4 Stk",
        "Rolle Philadelphia in Avocado mit Thunfisch 4 Stk",
        "Rolle Philadelphia mit Thunfisch 4 Stk",
        "Rolle Philadelphia im Sesam 4 Stk",
        "Rolle Ryba v nori",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 1 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "24 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia 4 pcs",
        "Maki Philadelphia à l'avocat au thon 4 pcs",
        "Maki Philadelphia au thon 4 pcs",
        "Maki Philadelphia au sésame 4 pcs",
        "Maki Ryba v nori",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 1 pc, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia 4 uds",
        "Roll Philadelphia en aguacate con atún 4 uds",
        "Roll Philadelphia con atún 4 uds",
        "Roll Philadelphia en sésamo 4 uds",
        "Roll Ryba v nori",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 1 ud, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "24 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia 4 un",
        "Roll Philadelphia em abacate com atum 4 un",
        "Roll Philadelphia com atum 4 un",
        "Roll Philadelphia em gergelim 4 un",
        "Roll Ryba v nori",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 1 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "24 un" },
      ],
    },
  },
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "→ target:", SORT_SLOT);
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Current compareAtCents:", current.compareAtCents, "→ (unset)");
print("Current image:", current.imagePath, "→", patch.imagePath);

printPreflightReport(productId, current, {
  setContentByLocale: patch.setContentByLocale,
  allowedExtraOptionProductIds: patch.allowedExtraOptionProductIds,
});

if (dryRun) {
  print("Would reposition", productId, "from", current.sortOrder, "to slot", SORT_SLOT);
  if (current.sortOrder > SORT_SLOT) {
    print("Would shift sets in [", SORT_SLOT, ",", current.sortOrder, ") +1 (excluding", productId + ")");
  } else if (current.sortOrder < SORT_SLOT) {
    print("Would shift sets in (", current.sortOrder, ",", SORT_SLOT, "] -1 (excluding", productId + ")");
  } else {
    print("Already at target slot — update in place, no catalog shift.");
  }
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const fromSlot = current.sortOrder;
  if (fromSlot > SORT_SLOT) {
    const shift = col.updateMany(
      {
        category: "sets",
        sortOrder: { $gte: SORT_SLOT, $lt: fromSlot },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: 1 } }
    );
    print(
      "Shifted sets sortOrder +1 in [",
      SORT_SLOT,
      ",",
      fromSlot,
      ") matched=",
      shift.matchedCount
    );
  } else if (fromSlot < SORT_SLOT) {
    const shift = col.updateMany(
      {
        category: "sets",
        sortOrder: { $gt: fromSlot, $lte: SORT_SLOT },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: -1 } }
    );
    print(
      "Shifted sets sortOrder -1 in (",
      fromSlot,
      ",",
      SORT_SLOT,
      "] matched=",
      shift.matchedCount
    );
  }

  const result = col.updateOne(
    { _id: productId },
    { $set: patch, $unset: { compareAtCents: "" } }
  );
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);

  const state = readMigrationOrder();
  state.migratedSets = state.migratedSets.filter((e) => e.id !== productId);
  state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-philadelphia-50-50");
