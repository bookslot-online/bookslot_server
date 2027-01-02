/**
 * CREATE: Phila Boom Box Set
 * Source: https://praha.sushiboss.cz/phila-boom-box-set-p2666c57c72/
 * Target: NEW shop_products._id = "set_philaBoomBox"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-phila-boom-box.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-phila-boom-box.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_philaBoomBox";
const legacyUrl = "https://praha.sushiboss.cz/phila-boom-box-set-p2666c57c72/";
/** Slot 9 = right after Fila v trendu (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 9;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Phila бум-бокс»",
    cs: "Phila Boom Box Set",
    en: "Phila Boom Box Set",
    de: "Phila Boom Box Set",
    fr: "Set Phila Boom Box",
    es: "Set Phila Boom Box",
    "pt-BR": "Set Phila Boom Box",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1007,
  priceCents: NumberLong("72900"),
  compareAtCents: NumberLong("95900"),
  imagePath: "/images/products/sets/set_phila_boom_box.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia",
        "Roll Alaska s krevetou 4 ks",
        "Roll Philadelphia s tuňákem",
        "Roll California v okurce s tuňákem",
        "Roll Philadelphia úhoř 4 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол Philadelphia",
        "Рол Alaska з креветкою 4 шт",
        "Рол Philadelphia з тунцем",
        "Рол California в огірку з тунцем",
        "Рол Philadelphia з вугрем 4 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 шт" },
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
        "Alaska roll with shrimp 4 pcs",
        "Philadelphia roll with tuna",
        "California roll in cucumber with tuna",
        "Philadelphia eel roll 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle",
        "Alaska-Rolle mit Garnele 4 Stk",
        "Philadelphia-Rolle mit Thunfisch",
        "California-Rolle in Gurke mit Thunfisch",
        "Philadelphia Aal-Rolle 4 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 Stk" },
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
        "Maki Alaska aux crevettes 4 pcs",
        "Maki Philadelphia au thon",
        "Maki California au concombre et thon",
        "Maki Philadelphia anguille 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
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
        "Roll Alaska con gambas 4 uds",
        "Roll Philadelphia con atún",
        "Roll California en pepino con atún",
        "Roll Philadelphia anguila 4 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 uds" },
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
        "Roll Alaska com camarao 4 un",
        "Roll Philadelphia com atum",
        "Roll California em pepino com atum",
        "Roll Philadelphia enguia 4 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 un" },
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
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-phila-boom-box");
