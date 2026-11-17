/**
 * CREATE: Sushi set Mořská dobrodružství
 * Source: https://praha.sushiboss.cz/sushi-set-morska-dobrodruzstvi-p2635c57c72/
 * Target: NEW shop_products._id = "set_morskaDobrodruzstvi"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-morska-dobrodruzstvi.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-morska-dobrodruzstvi.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_morskaDobrodruzstvi";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-morska-dobrodruzstvi-p2635c57c72/";
/** Slot 13 = right after Teplá Večeře (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 13;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Морські пригоди»",
    cs: "Sushi set Mořská dobrodružství",
    en: "Sushi set Sea Adventures",
    de: "Sushi-Set Meeresabenteuer",
    fr: "Sushi set Aventures marines",
    es: "Sushi set Aventuras marinas",
    "pt-BR": "Sushi set Aventuras marítimas",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1292,
  priceCents: NumberLong("89900"),
  compareAtCents: NumberLong("104900"),
  imagePath: "/images/products/sets/set_morska_dobrodruzstvi.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia s citronem",
        "roll Philadelphia s tuňákem",
        "roll Klasická Philadelphia",
        "roll Tamago se dvěma sýry a citronem",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia з лимоном",
        "рол Philadelphia з тунцем",
        "рол Klasická Philadelphia",
        "рол Tamago з двома сирами та лимоном",
        "рол California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll with lemon",
        "Philadelphia roll with tuna",
        "Classic Philadelphia roll",
        "Tamago roll with two cheeses and lemon",
        "California tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle mit Zitrone",
        "Philadelphia-Rolle mit Thunfisch",
        "Klassische Philadelphia-Rolle",
        "Tamago-Rolle mit zwei Käsesorten und Zitrone",
        "California-Tempura-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia au citron",
        "Maki Philadelphia au thon",
        "Maki Philadelphia classique",
        "Maki Tamago aux deux fromages et citron",
        "Maki California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia con limón",
        "Roll Philadelphia con atún",
        "Roll Philadelphia clásico",
        "Roll Tamago con dos quesos y limón",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia com limão",
        "Roll Philadelphia com atum",
        "Roll Philadelphia clássico",
        "Roll Tamago com dois queijos e limão",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "40 un" },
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

print("DONE migrate-create-set-morska-dobrodruzstvi");
