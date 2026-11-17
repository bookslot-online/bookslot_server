/**
 * CREATE: Pečená trojka set
 * Source: https://praha.sushiboss.cz/pecena-trojka-set-p2590c57c74/
 * Target: NEW shop_products._id = "set_pecenaTrojka"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-pecena-trojka.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-pecena-trojka.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_pecenaTrojka";
const legacyUrl = "https://praha.sushiboss.cz/pecena-trojka-set-p2590c57c74/";
/** Slot 20 = right after Relax set (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 20;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Запечена трійка»",
    cs: "Pečená trojka set",
    en: "Baked Trio Set",
    de: "Gebackenes Trio-Set",
    fr: "Set trio gratiné",
    es: "Set trío horneado",
    "pt-BR": "Set trio assado",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 788,
  priceCents: NumberLong("59900"),
  imagePath: "/images/products/sets/set_pecena_trojka.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Horká ayashi",
        "roll vypálená sopka",
        "roll pečené brambory z philadelphie s krevetami",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "24 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Horká ayashi",
        "рол vypálená sopka",
        "рол запечена картопля з Philadelphia з креветками",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "24 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Hot ayashi roll",
        "Burnt volcano roll",
        "Baked potato Philadelphia roll with shrimp",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Horká ayashi Rolle",
        "Vypálená sopka Rolle",
        "Gebackene Kartoffel-Philadelphia-Rolle mit Garnele",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "24 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Horká ayashi",
        "Maki vypálená sopka",
        "Maki pommes de terre gratinées Philadelphia aux crevettes",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Horká ayashi",
        "Roll vypálená sopka",
        "Roll patata horneada Philadelphia con gambas",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "24 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Horká ayashi",
        "Roll vypálená sopka",
        "Roll batata assada Philadelphia com camarão",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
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
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka && velka.sortOrder >= SORT_SLOT) {
    velka.sortOrder = SORT_SLOT + 1;
  }
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-pecena-trojka");
