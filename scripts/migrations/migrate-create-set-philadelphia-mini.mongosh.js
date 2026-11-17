/**
 * CREATE: Set Philadelphia Mini
 * Source: https://praha.sushiboss.cz/set-philadelphia-mini-p2324c57c71/
 * Target: NEW shop_products._id = "set_philadelphiaMini"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-mini.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-philadelphia-mini.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_philadelphiaMini";
const legacyUrl = "https://praha.sushiboss.cz/set-philadelphia-mini-p2324c57c71/";
/** Slot 35 = right after Slavnostní set 2 kg (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 35;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Philadelphia Mini»",
    cs: "Set Philadelphia Mini",
    en: "Philadelphia Mini Set",
    de: "Set Philadelphia Mini",
    fr: "Set Philadelphia Mini",
    es: "Set Philadelphia Mini",
    "pt-BR": "Set Philadelphia Mini",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 721,
  priceCents: NumberLong("52900"),
  imagePath: "/images/products/sets/set_philadelphia_mini.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia tuňák tamago 4 ks",
        "roll Fila surimi 4 ks",
        "roll Philadelphia v sezamu",
        "roll Alaska s krevetou 4 ks",
        "roll Dva sýry 4 ks",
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
        "рол Philadelphia tuňák tamago 4 шт",
        "рол Fila surimi 4 шт",
        "рол Philadelphia в кунжуті",
        "рол Alaska з креветкою 4 шт",
        "рол «Dva sýry» 4 шт",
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
        "Philadelphia tuna tamago roll 4 pcs",
        "Fila surimi roll 4 pcs",
        "Philadelphia roll in sesame",
        "Alaska roll with shrimp 4 pcs",
        "Two Cheeses roll 4 pcs",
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
        "Rolle Philadelphia Thunfisch tamago 4 Stk",
        "Rolle Fila surimi 4 Stk",
        "Rolle Philadelphia im Sesam",
        "Rolle Alaska mit Garnelen 4 Stk",
        "Rolle Zwei Käse 4 Stk",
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
        "Maki Philadelphia thon tamago 4 pcs",
        "Maki Fila surimi 4 pcs",
        "Maki Philadelphia au sésame",
        "Maki Alaska aux crevettes 4 pcs",
        "Maki Deux fromages 4 pcs",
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
        "Roll Philadelphia atún tamago 4 uds",
        "Roll Fila surimi 4 uds",
        "Roll Philadelphia en sésamo",
        "Roll Alaska con gambas 4 uds",
        "Roll Dos quesos 4 uds",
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
        "Roll Philadelphia atum tamago 4 un",
        "Roll Fila surimi 4 un",
        "Roll Philadelphia em gergelim",
        "Roll Alaska com camarão 4 un",
        "Roll Dois queijos 4 un",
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

print("DONE migrate-create-set-philadelphia-mini");
