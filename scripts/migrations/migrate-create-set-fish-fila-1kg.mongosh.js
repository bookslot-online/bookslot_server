/**
 * CREATE: Set Fish Fila 1 kg
 * Source: https://praha.sushiboss.cz/set-fish-fila-1-kg-p2499c57c72/
 * Target: NEW shop_products._id = "set_fishFila1kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-fish-fila-1kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-fish-fila-1kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_fishFila1kg";
const legacyUrl = "https://praha.sushiboss.cz/set-fish-fila-1-kg-p2499c57c72/";
/** Slot 23 = right after Set sushi Praha (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 23;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Fish Fila» 1 кг",
    cs: "Set Fish Fila 1 kg",
    en: "Fish Fila Set 1 kg",
    de: "Set Fish Fila 1 kg",
    fr: "Set Fish Fila 1 kg",
    es: "Set Fish Fila 1 kg",
    "pt-BR": "Set Fish Fila 1 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1006,
  priceCents: NumberLong("64900"),
  compareAtCents: NumberLong("130000"),
  imagePath: "/images/products/sets/set_fish_fila_1kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia",
        "roll Philadelphia s tuňákem 4 ks",
        "roll Alaska s krevetou 4 ks",
        "roll Sýrový",
        "roll Philadelphia v černém sezamu",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia",
        "рол Philadelphia з тунцем 4 шт",
        "рол Alaska з креветкою 4 шт",
        "рол «Sýrový»",
        "рол Philadelphia в чорному кунжуті",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll",
        "Philadelphia roll with tuna 4 pcs",
        "Alaska roll with shrimp 4 pcs",
        "Cheese roll",
        "Philadelphia roll in black sesame",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia",
        "Rolle Philadelphia mit Thunfisch 4 Stk",
        "Rolle Alaska mit Garnele 4 Stk",
        "Rolle Sýrový",
        "Rolle Philadelphia in schwarzem Sesam",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia",
        "Maki Philadelphia au thon 4 pcs",
        "Maki Alaska aux crevettes 4 pcs",
        "Maki Sýrový",
        "Maki Philadelphia au sésame noir",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia",
        "Roll Philadelphia con atún 4 uds",
        "Roll Alaska con gambas 4 uds",
        "Roll Sýrový",
        "Roll Philadelphia en sésamo negro",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia",
        "Roll Philadelphia com atum 4 un",
        "Roll Alaska com camarão 4 un",
        "Roll Sýrový",
        "Roll Philadelphia em gergelim preto",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "32 un" },
      ],
    },
  },
};

if (!dryRun) {
  const shift = col.updateMany(
    { category: "sets", sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sets sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

const result = applyProductCreate(col, productId, doc, dryRun);

if (!dryRun && result.ok) {
  const state = readMigrationOrder();
  state.migratedSets = state.migratedSets.filter((e) => e.id !== productId);
  state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-fish-fila-1kg");
