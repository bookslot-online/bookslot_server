/**
 * CREATE: Sushi set Box pro 2
 * Source: https://praha.sushiboss.cz/sushi-set-box-pro-2-p2686c57c72/
 * Target: NEW shop_products._id = "set_sushiBoxPro2"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-box-pro-2.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-box-pro-2.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiBoxPro2";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-box-pro-2-p2686c57c72/";
/** Slot 10 = right after Phila Boom Box (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 10;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Бокс на двох»",
    cs: "Sushi set Box pro 2",
    en: "Sushi set Box for 2",
    de: "Sushi-Set Box für 2",
    fr: "Sushi set Box pour 2",
    es: "Sushi set Box para 2",
    "pt-BR": "Sushi set Box para 2",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 839,
  priceCents: NumberLong("47900"),
  compareAtCents: NumberLong("70400"),
  imagePath: "/images/products/sets/set_sushi_box_pro_2.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia 4 ks",
        "Roll California s lososem a avokádem",
        "Roll Královna",
        "Roll Philadelphia v sezamu mix 4 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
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
        "Рол California з лососем та авокадо",
        "Рол Královna",
        "Рол Philadelphia в кунжутовій суміші 4 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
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
        "California roll with salmon and avocado",
        "Královna roll",
        "Philadelphia roll in sesame mix 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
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
        "California-Rolle mit Lachs und Avocado",
        "Královna-Rolle",
        "Philadelphia-Rolle in Sesammischung 4 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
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
        "Maki California au saumon et avocat",
        "Maki Královna",
        "Maki Philadelphia au mélange de sésame 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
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
        "Roll California con salmón y aguacate",
        "Roll Královna",
        "Roll Philadelphia en mezcla de sésamo 4 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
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
        "Roll California com salmão e abacate",
        "Roll Královna",
        "Roll Philadelphia em mistura de gergelim 4 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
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

print("DONE migrate-create-set-sushi-box-pro-2");
