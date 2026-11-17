/**
 * MIGRATE (existing seed): Set Philadelphia 1,4 kg
 * Source: https://praha.sushiboss.cz/set-philadelphia-1-4-kg-p2318c57c73/
 * Target: shop_products._id = "set_philadelphia" (seed row — update + catalog slot)
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-14kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-14kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_philadelphia";
const legacyUrl = "https://praha.sushiboss.cz/set-philadelphia-1-4-kg-p2318c57c73/";
/** Slot 25 = right after Set My Queen (previous submission). Already at this slot — update in place. */
const SORT_SLOT = 25;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет «Philadelphia» 1,4 кг",
    cs: "Set Philadelphia 1,4 kg",
    en: "Philadelphia Set 1.4 kg",
    de: "Set Philadelphia 1,4 kg",
    fr: "Set Philadelphia 1,4 kg",
    es: "Set Philadelphia 1,4 kg",
    "pt-BR": "Set Philadelphia 1,4 kg",
  },
  weightGrams: 1368,
  priceCents: NumberLong("116900"),
  imagePath: "/images/products/sets/set_philadelphia_1_4_kg.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia 16 ks",
        "roll Philadelphia s úhořem",
        "roll Philadelphia s tuňákem",
        "roll Alaska s krevetou",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia 16 шт",
        "рол Philadelphia з вугрем",
        "рол Philadelphia з тунцем",
        "рол Alaska з креветкою",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll 16 pcs",
        "Philadelphia roll with eel",
        "Philadelphia roll with tuna",
        "Alaska roll with shrimp",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia 16 Stk",
        "Rolle Philadelphia mit Aal",
        "Rolle Philadelphia mit Thunfisch",
        "Rolle Alaska mit Garnele",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia 16 pcs",
        "Maki Philadelphia à l'anguille",
        "Maki Philadelphia au thon",
        "Maki Alaska aux crevettes",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia 16 uds",
        "Roll Philadelphia con anguila",
        "Roll Philadelphia con atún",
        "Roll Alaska con gambas",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia 16 un",
        "Roll Philadelphia com enguia",
        "Roll Philadelphia com atum",
        "Roll Alaska com camarão",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "40 un" },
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

print("DONE migrate-create-set-philadelphia-14kg");
