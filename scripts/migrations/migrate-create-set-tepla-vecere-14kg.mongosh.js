/**
 * CREATE: Sushi set Teplá Večeře 1,4 kg
 * Source: https://praha.sushiboss.cz/sushi-set-tepla-vecere-1-4-kg-p2685c57c74/
 * Target: NEW shop_products._id = "set_teplaVecere14kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-tepla-vecere-14kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-tepla-vecere-14kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_teplaVecere14kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-tepla-vecere-1-4-kg-p2685c57c74/";
/** Slot 12 = right after Lava (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 12;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Тепла вечеря» 1,4 кг",
    cs: "Sushi set Teplá Večeře 1,4 kg",
    en: "Sushi set Warm Dinner 1.4 kg",
    de: "Sushi-Set Warmes Abendessen 1,4 kg",
    fr: "Sushi set Dîner chaud 1,4 kg",
    es: "Sushi set Cena caliente 1,4 kg",
    "pt-BR": "Sushi set Jantar quente 1,4 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1307,
  priceCents: NumberLong("69900"),
  compareAtCents: NumberLong("85900"),
  imagePath: "/images/products/sets/set_tepla_vecere_14kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Baked krab roll",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "Roll California v okurce s tuňákem",
        "Lazy tuňák roll",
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
        "Запечений рол з крабом",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "Рол California в огірку з тунцем",
        "Lazy tuňák roll",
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
        "Baked crab roll",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "California roll in cucumber with tuna",
        "Lazy tuna roll",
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
        "Gebackene Krabben-Rolle",
        "Hot Roll Ayashi",
        "Lazy Mango Mix Rolle",
        "California-Rolle in Gurke mit Thunfisch",
        "Lazy Thunfisch-Rolle",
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
        "Maki crabe cuit au four",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "Maki California au concombre et thon",
        "Lazy thon roll",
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
        "Roll cangrejo horneado",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "Roll California en pepino con atún",
        "Lazy atún roll",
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
        "Roll caranguejo assado",
        "Hot Roll Ayashi",
        "Lazy Mango Mix roll",
        "Roll California em pepino com atum",
        "Lazy atum roll",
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

print("DONE migrate-create-set-tepla-vecere-14kg");
