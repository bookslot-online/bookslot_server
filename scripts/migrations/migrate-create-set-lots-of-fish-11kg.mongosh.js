/**
 * CREATE: Sushi set Lots of Fish 1,1 kg
 * Source: https://praha.sushiboss.cz/sushi-set-lots-of-fish-1-1-kg-p2633c57c72/
 * Target: NEW shop_products._id = "set_lotsOfFish11kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-lots-of-fish-11kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-lots-of-fish-11kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_lotsOfFish11kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-lots-of-fish-1-1-kg-p2633c57c72/";
/** Slot 7 = right after Sushi Box Magic (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 7;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Багато риби» 1,1 кг",
    cs: "Sushi set Lots of Fish 1,1 kg",
    en: 'Sushi set "Lots of Fish" 1.1 kg',
    de: "Sushi-Set „Lots of Fish“ 1,1 kg",
    fr: "Sushi set « Lots of Fish » 1,1 kg",
    es: "Sushi set « Lots of Fish » 1,1 kg",
    "pt-BR": "Sushi set « Lots of Fish » 1,1 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1069,
  priceCents: NumberLong("74900"),
  compareAtCents: NumberLong("89900"),
  imagePath: "/images/products/sets/set_lots_of_fish_11kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia s tuňákem 4 ks",
        "roll Philadelphia 4 ks",
        "roll Fila tuňáková královská",
        "roll California s masagem",
        "roll Alaska s krevetami masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia з тунцем 4 шт",
        "рол Philadelphia 4 шт",
        "рол Fila tuňáková královská",
        "рол California з масаго",
        "рол Alaska з креветками та масаго",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll with tuna 4 pcs",
        "Philadelphia roll 4 pcs",
        "Fila royal tuna roll",
        "California roll with masago",
        "Alaska roll with shrimp and masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle mit Thunfisch 4 Stk",
        "Philadelphia-Rolle 4 Stk",
        "Fila königliche Thunfisch-Rolle",
        "California-Rolle mit Masago",
        "Alaska-Rolle mit Garnelen und Masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia au thon 4 pcs",
        "Maki Philadelphia 4 pcs",
        "Maki Fila thon royal",
        "Maki California au masago",
        "Maki Alaska aux crevettes et masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia con atún 4 uds",
        "Roll Philadelphia 4 uds",
        "Roll Fila atún real",
        "Roll California con masago",
        "Roll Alaska con gambas y masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia com atum 4 un",
        "Roll Philadelphia 4 un",
        "Roll Fila atum real",
        "Roll California com masago",
        "Roll Alaska com camarao e masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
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

print("DONE migrate-create-set-lots-of-fish-11kg");
