/**
 * CREATE: Set My Queen 1,6 kg
 * Source: https://praha.sushiboss.cz/set-my-queen-1-6-kg-p2443c57c73/
 * Target: NEW shop_products._id = "set_myQueen16kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-my-queen-16kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-my-queen-16kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_myQueen16kg";
const legacyUrl = "https://praha.sushiboss.cz/set-my-queen-1-6-kg-p2443c57c73/";
/** Slot 24 = right after Set Fish Fila (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 24;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «My Queen» 1,6 кг",
    cs: "Set My Queen 1,6 kg",
    en: "My Queen Set 1.6 kg",
    de: "Set My Queen 1,6 kg",
    fr: "Set My Queen 1,6 kg",
    es: "Set My Queen 1,6 kg",
    "pt-BR": "Set My Queen 1,6 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1607,
  priceCents: NumberLong("95900"),
  imagePath: "/images/products/sets/set_my_queen_16kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia classic 4 ks",
        "roll klasická Philadelphia v sezamu 4 ks",
        "roll mix kuře",
        "roll válet líný mix",
        "roll královna",
        "roll Kalifornská v masagu",
        "roll sopka bílá",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 3 ks, wasabi - 3 ks",
        },
        { kind: "ROLLS", detail: "48 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia classic 4 шт",
        "рол класична Philadelphia в кунжуті 4 шт",
        "рол mix kuře",
        "рол «Válet líný mix»",
        "рол «Královna»",
        "рол Kalifornská в масаго",
        "рол «sopka bílá»",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 3 шт, васабі — 3 шт",
        },
        { kind: "ROLLS", detail: "48 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia classic roll 4 pcs",
        "Classic Philadelphia roll in sesame 4 pcs",
        "Chicken mix roll",
        "Lazy mix roll",
        "Královna roll",
        "California roll with masago",
        "White volcano roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "48 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia classic 4 Stk",
        "Rolle klassische Philadelphia im Sesam 4 Stk",
        "Rolle Mix Hähnchen",
        "Rolle Válet líný mix",
        "Rolle Královna",
        "Rolle Kalifornská mit Masago",
        "Rolle sopka bílá",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 3 Stk, Wasabi - 3 Stk",
        },
        { kind: "ROLLS", detail: "48 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia classic 4 pcs",
        "Maki Philadelphia classique au sésame 4 pcs",
        "Maki mix poulet",
        "Maki Válet líný mix",
        "Maki Královna",
        "Maki Kalifornská au masago",
        "Maki sopka bílá",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "48 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia classic 4 uds",
        "Roll Philadelphia clásica en sésamo 4 uds",
        "Roll mix pollo",
        "Roll Válet líný mix",
        "Roll Královna",
        "Roll Kalifornská con masago",
        "Roll sopka bílá",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 3 uds, wasabi - 3 uds",
        },
        { kind: "ROLLS", detail: "48 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia classic 4 un",
        "Roll Philadelphia clássica em gergelim 4 un",
        "Roll mix frango",
        "Roll Válet líný mix",
        "Roll Královna",
        "Roll Kalifornská com masago",
        "Roll sopka bílá",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 3 un, wasabi - 3 un",
        },
        { kind: "ROLLS", detail: "48 un" },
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

print("DONE migrate-create-set-my-queen-16kg");
