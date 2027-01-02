/**
 * CREATE: Set Bombastický večer 2,1 kg
 * Source: https://praha.sushiboss.cz/set-bombasticky-vecer-2-1-kg-p2644c57c73/
 * Target: NEW shop_products._id = "set_bombastickyVecer21kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-bombasticky-vecer-21kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-bombasticky-vecer-21kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_bombastickyVecer21kg";
const legacyUrl = "https://praha.sushiboss.cz/set-bombasticky-vecer-2-1-kg-p2644c57c73/";
/** Slot 29 = right after Horký set (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 29;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Bombastický večer» 2,1 кг",
    cs: "Set Bombastický večer 2,1 kg",
    en: "Bombastic Evening Set 2.1 kg",
    de: "Set Bombastický večer 2,1 kg",
    fr: "Set Bombastický večer 2,1 kg",
    es: "Set Bombastický večer 2,1 kg",
    "pt-BR": "Set Bombastický večer 2,1 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 2086,
  priceCents: NumberLong("119900"),
  compareAtCents: NumberLong("201000"),
  imagePath: "/images/products/sets/set_bombasticky_vecer_21kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll v okurce se smaženým lososem a mangem",
        "roll dva sýry",
        "roll Okara",
        "Futomaki tamago",
        "roll Philadelphia",
        "roll Philadelphia classic s tuňákem",
        "roll Líný s tuňákem",
        "roll Královna",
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
        "рол в огірку зі смаженим лососем і манго",
        "рол «Два сири»",
        "рол Okara",
        "futomaki tamago",
        "рол Philadelphia",
        "рол Philadelphia classic з тунцем",
        "рол лінивий з тунцем",
        "рол «Královna»",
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
        "Roll in cucumber with fried salmon and mango",
        "Two Cheeses roll",
        "Okara roll",
        "Tamago futomaki",
        "Philadelphia roll",
        "Philadelphia classic roll with tuna",
        "Lazy roll with tuna",
        "Královna roll",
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
        "Rolle in Gurke mit gebackenem Lachs und Mango",
        "Rolle Dva sýry",
        "Rolle Okara",
        "Futomaki tamago",
        "Rolle Philadelphia",
        "Rolle Philadelphia classic mit Thunfisch",
        "Rolle Líný mit Thunfisch",
        "Rolle Královna",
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
        "Maki en concombre au saumon frit et mangue",
        "Maki Deux fromages",
        "Maki Okara",
        "Futomaki tamago",
        "Maki Philadelphia",
        "Maki Philadelphia classic au thon",
        "Maki Líný au thon",
        "Maki Královna",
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
        "Roll en pepino con salmón frito y mango",
        "Roll Dva sýry",
        "Roll Okara",
        "Futomaki tamago",
        "Roll Philadelphia",
        "Roll Philadelphia classic con atún",
        "Roll Líný con atún",
        "Roll Královna",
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
        "Roll em pepino com salmão frito e manga",
        "Roll Dva sýry",
        "Roll Okara",
        "Futomaki tamago",
        "Roll Philadelphia",
        "Roll Philadelphia classic com atum",
        "Roll Líný com atum",
        "Roll Královna",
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

print("DONE migrate-create-set-bombasticky-vecer-21kg");
