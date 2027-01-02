/**
 * CREATE: Slavnostní set 2 kg
 * Source: https://praha.sushiboss.cz/slavnostni-set-2-kg-p2364c57c73/
 * Target: NEW shop_products._id = "set_slavnostni2kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-slavnostni-2kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-slavnostni-2kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_slavnostni2kg";
const legacyUrl = "https://praha.sushiboss.cz/slavnostni-set-2-kg-p2364c57c73/";
/** Slot 34 = right after Set sushi 2 kg Happiness (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 34;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Святковий» 2 кг",
    cs: "Slavnostní set 2 kg",
    en: "Festive Set 2 kg",
    de: "Festliches Set 2 kg",
    fr: "Set festif 2 kg",
    es: "Set festivo 2 kg",
    "pt-BR": "Set festivo 2 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 2038,
  priceCents: NumberLong("119900"),
  compareAtCents: NumberLong("159900"),
  imagePath: "/images/products/sets/set_slavnostni_2kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia Kansai",
        "Roll Lazy Mango Mix",
        "Roll Philadelphia v sezamu black",
        "Roll Dva sýry",
        "futomaki tamago",
        "Roll Philadelphia s mangem",
        "Roll Okara",
        "Roll Lazy Tuňák",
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
        "рол Philadelphia Kansai",
        "рол Lazy Mango Mix",
        "рол Philadelphia в чорному кунжуті",
        "рол «Dva sýry»",
        "futomaki tamago",
        "рол Philadelphia з манго",
        "рол Okara",
        "рол Lazy Tuňák",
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
        "Philadelphia Kansai roll",
        "Lazy Mango Mix roll",
        "Philadelphia roll in black sesame",
        "Two Cheeses roll",
        "tamago futomaki",
        "Philadelphia roll with mango",
        "Okara roll",
        "Lazy Tuna roll",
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
        "Rolle Philadelphia Kansai",
        "Rolle Lazy Mango Mix",
        "Rolle Philadelphia im schwarzen Sesam",
        "Rolle Zwei Käse",
        "Futomaki tamago",
        "Rolle Philadelphia mit Mango",
        "Rolle Okara",
        "Rolle Lazy Thunfisch",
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
        "Maki Philadelphia Kansai",
        "Maki Lazy Mango Mix",
        "Maki Philadelphia au sésame noir",
        "Maki Deux fromages",
        "Futomaki tamago",
        "Maki Philadelphia à la mangue",
        "Maki Okara",
        "Maki Lazy Thon",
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
        "Roll Philadelphia Kansai",
        "Roll Lazy Mango Mix",
        "Roll Philadelphia en sésamo negro",
        "Roll Dos quesos",
        "Futomaki tamago",
        "Roll Philadelphia con mango",
        "Roll Okara",
        "Roll Lazy Atún",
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
        "Roll Philadelphia Kansai",
        "Roll Lazy Mango Mix",
        "Roll Philadelphia em gergelim preto",
        "Roll Dois queijos",
        "Futomaki tamago",
        "Roll Philadelphia com manga",
        "Roll Okara",
        "Roll Lazy Atum",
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

print("DONE migrate-create-set-slavnostni-2kg");
