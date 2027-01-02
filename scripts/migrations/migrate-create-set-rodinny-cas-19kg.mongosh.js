/**
 * CREATE: Set Rodinný čas 1,9 kg
 * Source: https://praha.sushiboss.cz/set-rodinny-cas-1-9-kg-p2501c57c73/
 * Target: NEW shop_products._id = "set_rodinnyCas19kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-rodinny-cas-19kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-rodinny-cas-19kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_rodinnyCas19kg";
const legacyUrl = "https://praha.sushiboss.cz/set-rodinny-cas-1-9-kg-p2501c57c73/";
/** Slot 26 = right after Set Philadelphia (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 26;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Родинний час» 1,9 кг",
    cs: "Set Rodinný čas 1,9 kg",
    en: "Family Time Set 1.9 kg",
    de: "Set Rodinný čas 1,9 kg",
    fr: "Set Rodinný čas 1,9 kg",
    es: "Set Rodinný čas 1,9 kg",
    "pt-BR": "Set Rodinný čas 1,9 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1919,
  priceCents: NumberLong("109900"),
  imagePath: "/images/products/sets/set_rodinny_cas_19kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll California fitness",
        "roll Líný mix",
        "roll Philadelphia",
        "roll Královna",
        "roll Okara",
        "roll Tuňákový v tempuře",
        "roll California s tuňákem",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 3 ks, wasabi - 3 ks",
        },
        { kind: "ROLLS", detail: "56 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол California fitness",
        "рол Líný mix",
        "рол Philadelphia",
        "рол «Královna»",
        "рол Okara",
        "рол тунець у темпурі",
        "рол California з тунцем",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 3 шт, васабі — 3 шт",
        },
        { kind: "ROLLS", detail: "56 шт" },
      ],
    },
    en: {
      compositionLines: [
        "California fitness roll",
        "Lazy mix roll",
        "Philadelphia roll",
        "Královna roll",
        "Okara roll",
        "Tuna tempura roll",
        "California roll with tuna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "56 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle California fitness",
        "Rolle Líný mix",
        "Rolle Philadelphia",
        "Rolle Královna",
        "Rolle Okara",
        "Rolle Thunfisch tempura",
        "Rolle California mit Thunfisch",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 3 Stk, Wasabi - 3 Stk",
        },
        { kind: "ROLLS", detail: "56 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki California fitness",
        "Maki Líný mix",
        "Maki Philadelphia",
        "Maki Královna",
        "Maki Okara",
        "Maki thon tempura",
        "Maki California au thon",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "56 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll California fitness",
        "Roll Líný mix",
        "Roll Philadelphia",
        "Roll Královna",
        "Roll Okara",
        "Roll atún tempura",
        "Roll California con atún",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 3 uds, wasabi - 3 uds",
        },
        { kind: "ROLLS", detail: "56 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll California fitness",
        "Roll Líný mix",
        "Roll Philadelphia",
        "Roll Královna",
        "Roll Okara",
        "Roll atum tempura",
        "Roll California com atum",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 3 un, wasabi - 3 un",
        },
        { kind: "ROLLS", detail: "56 un" },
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

print("DONE migrate-create-set-rodinny-cas-19kg");
