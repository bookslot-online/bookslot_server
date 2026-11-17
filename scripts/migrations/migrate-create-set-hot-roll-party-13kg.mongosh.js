/**
 * CREATE: Sushi set Hot Roll Party 1,3 kg
 * Source: https://praha.sushiboss.cz/sushi-set-hot-roll-party-1-3-kg-p2687c57c74/
 * Target: NEW shop_products._id = "set_hotRollParty13kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-hot-roll-party-13kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-hot-roll-party-13kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_hotRollParty13kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-hot-roll-party-1-3-kg-p2687c57c74/";
const SORT_SLOT = 37;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Hot Roll Party» 1,3 кг",
    cs: "Sushi set Hot Roll Party 1,3 kg",
    en: "Sushi set Hot Roll Party 1.3 kg",
    de: "Sushi-Set Hot Roll Party 1,3 kg",
    fr: "Sushi set Hot Roll Party 1,3 kg",
    es: "Sushi set Hot Roll Party 1,3 kg",
    "pt-BR": "Sushi set Hot Roll Party 1,3 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1357,
  priceCents: NumberLong("79900"),
  compareAtCents: NumberLong("92400"),
  imagePath: "/images/products/sets/set_hot_roll_party_13kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  filterCategories: ["sets_1_5_2_kg", "sets_baked"],
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Baked Volcano roll s tuňákem",
        "Hot Roll Ayashi",
        "Hot sýrový roll",
        "Lazy Mango Mix roll",
        "Kreveta Crunch Mix roll",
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
        "Запечений Volcano roll з тунцем",
        "Hot Roll Ayashi",
        "Hot сирний roll",
        "Lazy Mango Mix roll",
        "Kreveta Crunch Mix roll",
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
        "Baked Volcano roll with tuna",
        "Hot Roll Ayashi",
        "Hot cheese roll",
        "Lazy Mango Mix roll",
        "Shrimp Crunch Mix roll",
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
        "Gebackene Volcano-Rolle mit Thunfisch",
        "Hot Roll Ayashi",
        "Hot Käse-Rolle",
        "Lazy Mango Mix Rolle",
        "Garnelen Crunch Mix Rolle",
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
        "Maki Volcano cuit au four au thon",
        "Hot Roll Ayashi",
        "Maki chaud au fromage",
        "Lazy Mango Mix roll",
        "Maki Crevettes Crunch Mix",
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
        "Roll Volcano horneado con atún",
        "Hot Roll Ayashi",
        "Roll caliente con queso",
        "Lazy Mango Mix roll",
        "Roll Crunch Mix con gambas",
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
        "Roll Volcano assado com atum",
        "Hot Roll Ayashi",
        "Roll quente com queijo",
        "Lazy Mango Mix roll",
        "Roll Crunch Mix com camarão",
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
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-hot-roll-party-13kg");
