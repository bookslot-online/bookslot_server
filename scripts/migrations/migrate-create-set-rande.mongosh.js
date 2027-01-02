/**
 * CREATE: Set Rande
 * Source: https://praha.sushiboss.cz/set-rande-p2438c57c71/
 * Target: NEW shop_products._id = "set_rande"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-rande.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-rande.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_rande";
const legacyUrl = "https://praha.sushiboss.cz/set-rande-p2438c57c71/";
/** Slot 36 = right after Set Philadelphia Mini (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 36;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «На побачення»",
    cs: "Set Rande",
    en: "Date Night Set",
    de: "Date-Set",
    fr: "Set Rendez-vous",
    es: "Set Cita",
    "pt-BR": "Set Encontro",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 517,
  priceCents: NumberLong("59900"),
  imagePath: "/images/products/sets/set_rande.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Zapečená Philadelphia s citronem 4 ks",
        "roll Philadelphia s tuňákem 4 ks",
        "roll Krémový teriyaki 4 ks",
        "roll Losos v sezamu 4 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 1 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "16 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол запечена Philadelphia з лимоном 4 шт",
        "рол Philadelphia з тунцем 4 шт",
        "рол «Krémový teriyaki» 4 шт",
        "рол Losos в кунжуті 4 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 1 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "16 шт" },
      ],
    },
    en: {
      compositionLines: [
        "baked Philadelphia roll with lemon 4 pcs",
        "Philadelphia roll with tuna 4 pcs",
        "Creamy teriyaki roll 4 pcs",
        "Salmon roll in sesame 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 1 pc, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "16 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Gebackene Philadelphia mit Zitrone 4 Stk",
        "Rolle Philadelphia mit Thunfisch 4 Stk",
        "Rolle Cremiger Teriyaki 4 Stk",
        "Rolle Lachs im Sesam 4 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 1 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "16 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia cuit au citron 4 pcs",
        "Maki Philadelphia au thon 4 pcs",
        "Maki Teriyaki crémeux 4 pcs",
        "Maki Saumon au sésame 4 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 1 pc, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "16 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia horneado con limón 4 uds",
        "Roll Philadelphia con atún 4 uds",
        "Roll Teriyaki cremoso 4 uds",
        "Roll Salmón en sésamo 4 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 1 ud, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "16 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia assado com limão 4 un",
        "Roll Philadelphia com atum 4 un",
        "Roll Teriyaki cremoso 4 un",
        "Roll Salmão em gergelim 4 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 1 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "16 un" },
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

print("DONE migrate-create-set-rande");
