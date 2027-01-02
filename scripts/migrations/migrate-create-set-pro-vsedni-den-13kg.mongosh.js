/**
 * CREATE: Sushi set pro všední den 1,3 kg
 * Source: https://praha.sushiboss.cz/sushi-set-pro-vsedni-den-1-3-kg-p2656c57c73/
 * Target: NEW shop_products._id = "set_proVsedniDen13kg"
 *
 * Placement: slot 9 — immediately after Set Fila v trendu 1,5 kg (user request).
 * Novinka: true (user request).
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-pro-vsedni-den-13kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-pro-vsedni-den-13kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_proVsedniDen13kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-pro-vsedni-den-1-3-kg-p2656c57c73/";
/** Slot 9 = right after Set Fila v trendu 1,5 kg (sortOrder 8). Shifts Phila Boom Box and below +1 on apply. */
const SORT_SLOT = 9;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «На будень» 1,3 кг",
    cs: "Sushi set pro všední den 1,3 kg",
    en: "Everyday Sushi Set 1.3 kg",
    de: "Sushi-Set für den Alltag 1,3 kg",
    fr: "Set sushi pour la semaine 1,3 kg",
    es: "Set sushi para el día a día 1,3 kg",
    "pt-BR": "Set sushi para o dia a dia 1,3 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1318,
  priceCents: NumberLong("72900"),
  imagePath: "/images/products/sets/set_pro_vsedni_den_13kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll s lososem 4 ks",
        "roll s kuřetem 4 ks",
        "roll Philadelphia v sezamové směsi",
        "roll California v masagu",
        "roll se dvěma sýry",
        "roll California Tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 3 ks, wasabi - 3 ks",
        },
        { kind: "ROLLS", detail: "46 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол з лососем 4 шт",
        "рол з куркою 4 шт",
        "рол Philadelphia в кунжутовій суміші",
        "рол California в масаго",
        "рол з двома сирами",
        "рол California Tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 3 шт, васабі — 3 шт",
        },
        { kind: "ROLLS", detail: "46 шт" },
      ],
    },
    en: {
      compositionLines: [
        "salmon roll 4 pcs",
        "chicken roll 4 pcs",
        "Philadelphia roll in sesame mix",
        "California roll with masago",
        "two-cheese roll",
        "California tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "46 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle mit Lachs 4 Stk",
        "Rolle mit Hähnchen 4 Stk",
        "Rolle Philadelphia in Sesammischung",
        "Rolle California mit Masago",
        "Rolle mit zwei Käsesorten",
        "Rolle California Tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 3 Stk, Wasabi - 3 Stk",
        },
        { kind: "ROLLS", detail: "46 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki au saumon 4 pcs",
        "Maki au poulet 4 pcs",
        "Maki Philadelphia au mélange de sésame",
        "Maki California au masago",
        "Maki aux deux fromages",
        "Maki California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "46 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll con salmón 4 uds",
        "Roll con pollo 4 uds",
        "Roll Philadelphia en mezcla de sésamo",
        "Roll California con masago",
        "Roll con dos quesos",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 3 uds, wasabi - 3 uds",
        },
        { kind: "ROLLS", detail: "46 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll com salmão 4 un",
        "Roll com frango 4 un",
        "Roll Philadelphia em mistura de gergelim",
        "Roll California com masago",
        "Roll com dois queijos",
        "Roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 3 un, wasabi - 3 un",
        },
        { kind: "ROLLS", detail: "46 un" },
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
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — inserted at slot", SORT_SLOT, "nextSortOrder unchanged:", state.nextSortOrder);
}

print("DONE migrate-create-set-pro-vsedni-den-13kg");
