/**
 * CREATE: Zapečený Beach Box 1,2 kg
 * Source: https://praha.sushiboss.cz/zapeceny-beach-box-1-2-kg-p2678c57c74/
 * Target: NEW shop_products._id = "set_zapecenyBeachBox12kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-zapeceny-beach-box-12kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-zapeceny-beach-box-12kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_zapecenyBeachBox12kg";
const legacyUrl = "https://praha.sushiboss.cz/zapeceny-beach-box-1-2-kg-p2678c57c74/";
/** Slot 4 = right after Chill Vibe (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 4;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Запечений сет «Пляжний бокс» 1,2 кг",
    cs: "Zapečený Beach Box 1,2 kg",
    en: "Baked Beach Box 1.2 kg",
    de: "Gebackene Beach Box 1,2 kg",
    fr: "Beach Box cuit au four 1,2 kg",
    es: "Beach Box horneado 1,2 kg",
    "pt-BR": "Beach Box assado 1,2 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1250,
  priceCents: NumberLong("69900"),
  compareAtCents: NumberLong("89900"),
  imagePath: "/images/products/sets/set_zapeceny_beach_box_12kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia s tuňákem 4 ks",
        "Roll California v okurce s tuňákem",
        "Roll California v červeném masagu",
        "Roll Lazy Chicken 4 ks",
        "Zapečený Roll Krabík",
        "Roll Philadelphia 4 ks",
        "Roll Lazy Losos 4 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол Philadelphia з тунцем 4 шт",
        "Рол California в огірку з тунцем",
        "Рол California з червоним масаго",
        "Рол Lazy Chicken 4 шт",
        "Запечений рол Krabík",
        "Рол Philadelphia 4 шт",
        "Рол Lazy Losos 4 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll with tuna 4 pcs",
        "California roll in cucumber with tuna",
        "California roll with red masago",
        "Lazy Chicken roll 4 pcs",
        "Baked Krabík roll",
        "Philadelphia roll 4 pcs",
        "Lazy Salmon roll 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle mit Thunfisch 4 Stk",
        "California-Rolle in Gurke mit Thunfisch",
        "California-Rolle mit rotem Masago",
        "Lazy Chicken Rolle 4 Stk",
        "Gebackene Krabík-Rolle",
        "Philadelphia-Rolle 4 Stk",
        "Lazy Lachs Rolle 4 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia au thon 4 pcs",
        "California roll au concombre et thon",
        "California roll au masago rouge",
        "Maki Lazy Chicken 4 pcs",
        "Maki Krabík cuit au four",
        "Maki Philadelphia 4 pcs",
        "Maki Lazy Saumon 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia con atún 4 uds",
        "California roll en pepino con atún",
        "California roll con masago rojo",
        "Roll Lazy Chicken 4 uds",
        "Roll Krabík horneado",
        "Roll Philadelphia 4 uds",
        "Roll Lazy Salmón 4 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia com atum 4 un",
        "California roll em pepino com atum",
        "California roll com masago vermelho",
        "Roll Lazy Chicken 4 un",
        "Roll Krabík assado",
        "Roll Philadelphia 4 un",
        "Roll Lazy Salmão 4 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 un" },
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

print("DONE migrate-create-set-zapeceny-beach-box-12kg");
