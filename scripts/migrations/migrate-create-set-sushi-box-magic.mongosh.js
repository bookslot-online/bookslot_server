/**
 * CREATE: Sushi Box Magic
 * Source: https://praha.sushiboss.cz/sushi-box-magic-p2664c57c72/
 * Target: NEW shop_products._id = "set_sushiBoxMagic"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-box-magic.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-box-magic.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiBoxMagic";
const legacyUrl = "https://praha.sushiboss.cz/sushi-box-magic-p2664c57c72/";
/** Slot 6 = right after Rybí liga (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 6;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Чарівний бокс»",
    cs: "Sushi Box Magic",
    en: "Magic Sushi Box",
    de: "Magische Sushi-Box",
    fr: "Boîte sushi magique",
    es: "Caja sushi mágica",
    "pt-BR": "Caixa sushi mágica",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 857,
  priceCents: NumberLong("57900"),
  imagePath: "/images/products/sets/set_sushi_box_magic.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia 4 ks",
        "Roll Královna",
        "Roll Philadelphia s tuňákem 4 ks",
        "Roll Alaska s krevetou 4 ks",
        "Roll Dva sýry 4 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "24 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол Philadelphia 4 шт",
        "Рол Královna",
        "Рол Philadelphia з тунцем 4 шт",
        "Рол Alaska з креветкою 4 шт",
        "Рол «Два сири» 4 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "24 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll 4 pcs",
        "Královna roll",
        "Philadelphia roll with tuna 4 pcs",
        "Alaska roll with shrimp 4 pcs",
        "Two Cheeses roll 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle 4 Stk",
        "Královna-Rolle",
        "Philadelphia-Rolle mit Thunfisch 4 Stk",
        "Alaska-Rolle mit Garnele 4 Stk",
        "Zwei Käse Rolle 4 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "24 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia 4 pcs",
        "Maki Královna",
        "Maki Philadelphia au thon 4 pcs",
        "Maki Alaska aux crevettes 4 pcs",
        "Maki Deux fromages 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia 4 uds",
        "Roll Královna",
        "Roll Philadelphia con atún 4 uds",
        "Roll Alaska con gambas 4 uds",
        "Roll Dos quesos 4 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "24 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia 4 un",
        "Roll Královna",
        "Roll Philadelphia com atum 4 un",
        "Roll Alaska com camarao 4 un",
        "Roll Dois queijos 4 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 un" },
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
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-sushi-box-magic");
