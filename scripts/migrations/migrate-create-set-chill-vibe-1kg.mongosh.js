/**
 * CREATE: Sushi set „Chill Vibe“ 1 kg
 * Source: https://praha.sushiboss.cz/sushi-set-chill-vibe-1-kg-p2692c57c72/
 * Target: NEW shop_products._id = "set_chillVibe1kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-chill-vibe-1kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-chill-vibe-1kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_chillVibe1kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-chill-vibe-1-kg-p2692c57c72/";
/** Slot 3 = right after června (user submission order). Velká párta shifts to 4 on apply. */
const SORT_SLOT = 3;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Спокійний вайб» 1 кг",
    cs: "Sushi set „Chill Vibe“ 1 kg",
    en: 'Sushi set "Chill Vibe" 1 kg',
    de: "Sushi-Set „Chill Vibe“ 1 kg",
    fr: "Sushi set « Chill Vibe » 1 kg",
    es: "Sushi set « Chill Vibe » 1 kg",
    "pt-BR": "Sushi set « Chill Vibe » 1 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 984,
  priceCents: NumberLong("44900"),
  compareAtCents: NumberLong("63800"),
  imagePath: "/images/products/sets/set_chill_vibe_1kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll s kuřecím masem Lazy Chicken",
        "California Roll v červeném masagu",
        "California Roll v sezamu",
        "Philadelphia Roll s masagem a teriyaki omáčkou",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол з курячим м'ясом Lazy Chicken",
        "California Roll з червоним масаго",
        "California Roll у кунжуті",
        "Philadelphia Roll з масаго та соусом теріякі",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Lazy Chicken roll with chicken",
        "California roll with red masago",
        "California roll with sesame",
        "Philadelphia roll with masago and teriyaki sauce",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Lazy Chicken mit Hähnchen",
        "California-Rolle mit rotem Masago",
        "California-Rolle mit Sesam",
        "Philadelphia-Rolle mit Masago und Teriyaki-Sauce",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Lazy Chicken au poulet",
        "California roll au masago rouge",
        "California roll au sésame",
        "Philadelphia roll au masago et sauce teriyaki",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Lazy Chicken con pollo",
        "California roll con masago rojo",
        "California roll con sésamo",
        "Philadelphia roll con masago y salsa teriyaki",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Lazy Chicken com frango",
        "California roll com masago vermelho",
        "California roll com gergelim",
        "Philadelphia roll com masago e molho teriyaki",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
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

print("DONE migrate-create-set-chill-vibe-1kg");
