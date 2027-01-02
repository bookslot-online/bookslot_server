/**
 * CREATE: Sushi set Hot Fila
 * Source: https://praha.sushiboss.cz/sushi-set-hot-fila-p2651c57c73/
 * Target: NEW shop_products._id = "set_hotFila"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-hot-fila.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-hot-fila.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_hotFila";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-hot-fila-p2651c57c73/";
/** Slot 14 = right after Mořská dobrodružství (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 14;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Hot Fila»",
    cs: "Sushi set Hot Fila",
    en: "Sushi set Hot Fila",
    de: "Sushi-Set Hot Fila",
    fr: "Sushi set Hot Fila",
    es: "Sushi set Hot Fila",
    "pt-BR": "Sushi set Hot Fila",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1985,
  priceCents: NumberLong("99900"),
  imagePath: "/images/products/sets/set_hot_fila.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Filadelfská rolka",
        "Letní rolka",
        "Líná rolka s krabem a chilli",
        "Líná rolka s kuřetem",
        "California rolka v masagu",
        "California rolka v masagu s tuňákem",
        "California rolka tempura",
        "Tamago tempura rolka",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 4 ks, nakládaný zázvor - 4 ks, wasabi - 4 ks",
        },
        { kind: "ROLLS", detail: "64 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Філадельфія",
        "рол Letní",
        "рол Líná з крабом та чилі",
        "рол Líná з куркою",
        "рол California з масаго",
        "рол California з масаго та тунцем",
        "рол California tempura",
        "рол Tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 4 шт, маринований імбир — 4 шт, васабі — 4 шт",
        },
        { kind: "ROLLS", detail: "64 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll",
        "Summer roll",
        "Lazy roll with crab and chili",
        "Lazy roll with chicken",
        "California roll with masago",
        "California roll with masago and tuna",
        "California tempura roll",
        "Tamago tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 4 pcs, pickled ginger - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle",
        "Sommer-Rolle",
        "Lazy Rolle mit Krabbe und Chili",
        "Lazy Rolle mit Hähnchen",
        "California-Rolle mit Masago",
        "California-Rolle mit Masago und Thunfisch",
        "California-Tempura-Rolle",
        "Tamago-Tempura-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 4 Stk, eingelegter Ingwer - 4 Stk, Wasabi - 4 Stk",
        },
        { kind: "ROLLS", detail: "64 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia",
        "Maki Letní",
        "Maki lazy au crabe et piment",
        "Maki lazy au poulet",
        "Maki California au masago",
        "Maki California au masago et thon",
        "Maki California tempura",
        "Maki tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 4 pcs, gingembre mariné - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia",
        "Roll Letní",
        "Roll lazy con cangrejo y chili",
        "Roll lazy con pollo",
        "Roll California con masago",
        "Roll California con masago y atún",
        "Roll California tempura",
        "Roll tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 4 uds, jengibre encurtido - 4 uds, wasabi - 4 uds",
        },
        { kind: "ROLLS", detail: "64 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia",
        "Roll Letní",
        "Roll lazy com caranguejo e chili",
        "Roll lazy com frango",
        "Roll California com masago",
        "Roll California com masago e atum",
        "Roll California tempura",
        "Roll tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "8 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 4 un, gengibre - 4 un, wasabi - 4 un",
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
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-hot-fila");
