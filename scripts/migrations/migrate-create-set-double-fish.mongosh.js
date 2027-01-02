/**
 * MIGRATE (existing seed): Set Double Fish
 * Source: https://praha.sushiboss.cz/set-double-fish-p2270c57c72/
 * Target: shop_products._id = "set_doubleFish" (seed row — update + catalog slot)
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-double-fish.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-double-fish.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_doubleFish";
const legacyUrl = "https://praha.sushiboss.cz/set-double-fish-p2270c57c72/";
/** Slot 16 = right after Boss Party (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 16;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет суші «Double Fish»",
    cs: "Set Double Fish",
    en: "Set Double Fish",
    de: "Set Double Fish",
    fr: "Set Double Fish",
    es: "Set Double Fish",
    "pt-BR": "Set Double Fish",
  },
  weightGrams: 966,
  priceCents: NumberLong("69900"),
  imagePath: "/images/products/sets/set_double_fish.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia 4 ks",
        "roll Fila masago teriyaki",
        "roll Alaska s krevetou 4 ks",
        "roll Philadelphia v sezamu",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Філадельфія 4 шт",
        "рол Fila masago teriyaki",
        "рол Alaska з креветкою 4 шт",
        "рол Філадельфія в кунжуті",
        "рол California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll 4 pcs",
        "Fila masago teriyaki roll",
        "Alaska roll with shrimp 4 pcs",
        "Philadelphia roll in sesame",
        "California tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle 4 Stk",
        "Fila masago teriyaki Rolle",
        "Alaska-Rolle mit Garnele 4 Stk",
        "Philadelphia-Rolle im Sesam",
        "California-Tempura-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia 4 pcs",
        "Maki Fila masago teriyaki",
        "Maki Alaska aux crevettes 4 pcs",
        "Maki Philadelphia au sésame",
        "Maki California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia 4 uds",
        "Roll Fila masago teriyaki",
        "Roll Alaska con gambas 4 uds",
        "Roll Philadelphia en sésamo",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia 4 un",
        "Roll Fila masago teriyaki",
        "Roll Alaska com camarão 4 un",
        "Roll Philadelphia no gergelim",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "32 un" },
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

const contentReport = printPreflightReport(productId, current, {
  setContentByLocale: patch.setContentByLocale,
  allowedExtraOptionProductIds: patch.allowedExtraOptionProductIds,
});

if (dryRun) {
  print("Would reposition", productId, "from", current.sortOrder, "to slot", SORT_SLOT);
  if (current.sortOrder > SORT_SLOT) {
    print("Would shift sets in [", SORT_SLOT, ",", current.sortOrder, ") +1 (excluding", productId + ")");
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
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-double-fish");
