/**
 * CREATE: Set sushi Rybí liga
 * Source: https://praha.sushiboss.cz/set-sushi-rybi-liga-p2680c57c72/
 * Target: NEW shop_products._id = "set_sushiRybiLiga"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-rybi-liga.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-rybi-liga.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiRybiLiga";
const legacyUrl = "https://praha.sushiboss.cz/set-sushi-rybi-liga-p2680c57c72/";
/** Slot 5 = right after Beach Box (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 5;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Рибна ліга»",
    cs: "Set sushi Rybí liga",
    en: 'Sushi set "Fish League"',
    de: "Sushi-Set „Fisch-Liga“",
    fr: "Set sushi « Ligue du poisson »",
    es: "Set sushi « Liga de pescado »",
    "pt-BR": "Set sushi « Liga do peixe »",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1121,
  priceCents: NumberLong("57900"),
  compareAtCents: NumberLong("80900"),
  imagePath: "/images/products/sets/set_sushi_rybi_liga.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia s tuňákem 4 ks",
        "Roll Philadelphia 4 ks",
        "Roll Kreveta Crunch Mix",
        "Roll Lazy Chicken",
        "Roll Bonito Classic",
        "Mini Roll Letní",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "38 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол Philadelphia з тунцем 4 шт",
        "Рол Philadelphia 4 шт",
        "Рол Kreveta Crunch Mix",
        "Рол Lazy Chicken",
        "Рол Bonito Classic",
        "Mini Roll Letní",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "38 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll with tuna 4 pcs",
        "Philadelphia roll 4 pcs",
        "Shrimp Crunch Mix roll",
        "Lazy Chicken roll",
        "Bonito Classic roll",
        "Mini Summer roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "38 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle mit Thunfisch 4 Stk",
        "Philadelphia-Rolle 4 Stk",
        "Garnele Crunch Mix Rolle",
        "Lazy Chicken Rolle",
        "Bonito Classic Rolle",
        "Mini Sommer-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "38 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia au thon 4 pcs",
        "Maki Philadelphia 4 pcs",
        "Maki Kreveta Crunch Mix",
        "Maki Lazy Chicken",
        "Maki Bonito Classic",
        "Mini maki Letní",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "38 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia con atún 4 uds",
        "Roll Philadelphia 4 uds",
        "Roll Kreveta Crunch Mix",
        "Roll Lazy Chicken",
        "Roll Bonito Classic",
        "Mini roll Letní",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "38 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia com atum 4 un",
        "Roll Philadelphia 4 un",
        "Roll Kreveta Crunch Mix",
        "Roll Lazy Chicken",
        "Roll Bonito Classic",
        "Mini roll Letní",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "38 un" },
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
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-sushi-rybi-liga");
