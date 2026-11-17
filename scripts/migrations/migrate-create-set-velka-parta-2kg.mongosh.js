/**
 * MIGRATE (existing): Set Velká párta 2 kg
 * Source: https://praha.sushiboss.cz/set-velka-parta-2-kg-p2671c89/
 * Target: shop_products._id = "set_velkaParta2kg"
 *
 * NOT the same as set_sushi2kgHappiness (set-sushi-2-kg-happiness-p2587c57c73).
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-velka-parta-2kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-velka-parta-2kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_velkaParta2kg";
const legacyUrl = "https://praha.sushiboss.cz/set-velka-parta-2-kg-p2671c89/";
/** Slot 18 = right after Sushi Sigma (previous submission). */
const SORT_SLOT = 18;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет «Велика компанія» 2 кг",
    cs: "Set Velká párta 2 kg",
    en: "Big Party Set 2 kg",
    de: "Set Große Party 2 kg",
    fr: "Set Grande fête 2 kg",
    es: "Set Gran fiesta 2 kg",
    "pt-BR": "Set Grande festa 2 kg",
  },
  weightGrams: 1957,
  priceCents: NumberLong("109900"),
  compareAtCents: NumberLong("122000"),
  imagePath: "/images/products/sets/set_velka_parta_2kg.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia",
        "roll California s tuňákem",
        "roll California fitness",
        "roll California v masagu",
        "Futomaki tamago",
        "roll se zázvorovou krevetou",
        "roll California v tempuře 16 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 4 ks, wasabi - 4 ks",
        },
        { kind: "ROLLS", detail: "64 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Філадельфія",
        "рол California з тунцем",
        "рол California fitness",
        "рол California в масаго",
        "Futomaki tamago",
        "рол з імбирною креветкою",
        "рол California в темпурі 16 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 4 шт, васабі — 4 шт",
        },
        { kind: "ROLLS", detail: "64 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll",
        "California roll with tuna",
        "California fitness roll",
        "California roll with masago",
        "Futomaki tamago",
        "Roll with ginger shrimp",
        "California tempura roll 16 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle",
        "California-Rolle mit Thunfisch",
        "California-Fitness-Rolle",
        "California-Rolle mit Masago",
        "Futomaki tamago",
        "Rolle mit Ingwer-Garnele",
        "California-Tempura-Rolle 16 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 4 Stk, Wasabi - 4 Stk",
        },
        { kind: "ROLLS", detail: "64 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia",
        "Maki California au thon",
        "Maki California fitness",
        "Maki California au masago",
        "Futomaki tamago",
        "Maki aux crevettes au gingembre",
        "Maki California tempura 16 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia",
        "Roll California con atún",
        "Roll California fitness",
        "Roll California con masago",
        "Futomaki tamago",
        "Roll con gambas al jengibre",
        "Roll California tempura 16 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 4 uds, wasabi - 4 uds",
        },
        { kind: "ROLLS", detail: "64 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia",
        "Roll California com atum",
        "Roll California fitness",
        "Roll California com masago",
        "Futomaki tamago",
        "Roll com camarão ao gengibre",
        "Roll California tempura 16 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 4 un, wasabi - 4 un",
        },
        { kind: "ROLLS", detail: "64 un" },
      ],
    },
  },
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "→ target:", SORT_SLOT);
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Current compareAtCents:", current.compareAtCents, "→", patch.compareAtCents);
print("Current image:", current.imagePath, "→", patch.imagePath);
print("newProduct: false (no Novinka badge)");

printPreflightReport(productId, current, {
  names: patch.names,
  setContentByLocale: patch.setContentByLocale,
  allowedExtraOptionProductIds: patch.allowedExtraOptionProductIds,
});

if (dryRun) {
  if (current.sortOrder !== SORT_SLOT) {
    print("Would reposition", productId, "from", current.sortOrder, "to slot", SORT_SLOT);
  } else {
    print("sortOrder already at slot", SORT_SLOT, "— no shift needed");
  }
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const fromSlot = current.sortOrder;
  if (fromSlot > SORT_SLOT) {
    col.updateMany(
      {
        category: "sets",
        sortOrder: { $gte: SORT_SLOT, $lt: fromSlot },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: 1 } }
    );
  } else if (fromSlot < SORT_SLOT) {
    col.updateMany(
      {
        category: "sets",
        sortOrder: { $gt: fromSlot, $lte: SORT_SLOT },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: -1 } }
    );
  }

  const result = col.updateOne({ _id: productId }, { $set: patch });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);

  const state = readMigrationOrder();
  const entry = state.migratedSets.find((e) => e.id === productId);
  if (entry) {
    entry.sortOrder = SORT_SLOT;
    entry.legacyUrl = legacyUrl;
  } else {
    state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  }
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-velka-parta-2kg");
