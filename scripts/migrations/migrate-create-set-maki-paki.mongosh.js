/**
 * CREATE: Set Maki Paki
 * Source: https://praha.sushiboss.cz/set-maki-paki-p2241c57c71/
 * Target: NEW shop_products._id = "set_makiPaki"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-maki-paki.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-maki-paki.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_makiPaki";
const legacyUrl = "https://praha.sushiboss.cz/set-maki-paki-p2241c57c71/";
/** Slot 30 = right after Set Bombastický večer (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 30;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Maki Paki»",
    cs: "Set Maki Paki",
    en: "Maki Paki Set",
    de: "Set Maki Paki",
    fr: "Set Maki Paki",
    es: "Set Maki Paki",
    "pt-BR": "Set Maki Paki",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 450,
  priceCents: NumberLong("29900"),
  imagePath: "/images/products/sets/set_maki_paki.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "mini rolls avokádem",
        "mini roll s lososem",
        "mini roll s tuňákem",
        "mini roll s tuňákem teriyaki",
        "mini roll s okurkou",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 1 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "30 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "mini rolls з авокадо",
        "mini roll з лососем",
        "mini roll з тунцем",
        "mini roll з тунцем teriyaki",
        "mini roll з огірком",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 1 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "30 шт" },
      ],
    },
    en: {
      compositionLines: [
        "mini rolls with avocado",
        "mini roll with salmon",
        "mini roll with tuna",
        "mini roll with teriyaki tuna",
        "mini roll with cucumber",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 1 pc, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "30 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Mini-Rolls mit Avocado",
        "Mini-Roll mit Lachs",
        "Mini-Roll mit Thunfisch",
        "Mini-Roll mit Thunfisch teriyaki",
        "Mini-Roll mit Gurke",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 1 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "30 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "mini maki à l'avocat",
        "mini maki au saumon",
        "mini maki au thon",
        "mini maki au thon teriyaki",
        "mini maki au concombre",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 1 pc, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "30 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "mini rolls con aguacate",
        "mini roll con salmón",
        "mini roll con atún",
        "mini roll con atún teriyaki",
        "mini roll con pepino",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 1 ud, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "30 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "mini rolls com abacate",
        "mini roll com salmão",
        "mini roll com atum",
        "mini roll com atum teriyaki",
        "mini roll com pepino",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 1 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "30 un" },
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

print("DONE migrate-create-set-maki-paki");
