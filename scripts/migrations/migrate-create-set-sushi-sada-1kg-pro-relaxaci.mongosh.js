/**
 * CREATE: Sushi sada 1 kg pro relaxaci
 * Source: https://praha.sushiboss.cz/sushi-sada-1-kg-pro-relaxaci-p2668c89/
 * Target: NEW shop_products._id = "set_sushiSada1kgProRelaxaci"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-sada-1kg-pro-relaxaci.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-sada-1kg-pro-relaxaci.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiSada1kgProRelaxaci";
const legacyUrl = "https://praha.sushiboss.cz/sushi-sada-1-kg-pro-relaxaci-p2668c89/";
/** Slot 19 = right after Velká párta (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 19;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Для релаксу» 1 кг",
    cs: "Sushi sada 1 kg pro relaxaci",
    en: "Sushi Set 1 kg for Relaxation",
    de: "Sushi-Set 1 kg zur Entspannung",
    fr: "Sushi set 1 kg pour se détendre",
    es: "Set sushi 1 kg para relajarse",
    "pt-BR": "Set sushi 1 kg para relaxar",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 991,
  priceCents: NumberLong("59900"),
  imagePath: "/images/products/sets/set_sushi_sada_1kg_pro_relaxaci.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll s lososem 4 ks",
        "roll s tuňákem 4 ks",
        "roll s kuřetem a avokádem",
        "roll letní",
        "roll kalifornská v masagu",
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
        "рол з лососем 4 шт",
        "рол з тунцем 4 шт",
        "рол з куркою та авокадо",
        "рол Letní",
        "рол каліфорнійська в масаго",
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
        "Salmon roll 4 pcs",
        "Tuna roll 4 pcs",
        "Roll with chicken and avocado",
        "Summer roll",
        "California roll with masago",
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
        "Lachs-Rolle 4 Stk",
        "Thunfisch-Rolle 4 Stk",
        "Rolle mit Hähnchen und Avocado",
        "Sommer-Rolle",
        "California-Rolle mit Masago",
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
        "Maki au saumon 4 pcs",
        "Maki au thon 4 pcs",
        "Maki au poulet et avocat",
        "Maki Letní",
        "Maki California au masago",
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
        "Roll con salmón 4 uds",
        "Roll con atún 4 uds",
        "Roll con pollo y aguacate",
        "Roll Letní",
        "Roll California con masago",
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
        "Roll com salmão 4 un",
        "Roll com atum 4 un",
        "Roll com frango e abacate",
        "Roll Letní",
        "Roll California com masago",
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
  if (velka && velka.sortOrder >= SORT_SLOT) {
    velka.sortOrder = SORT_SLOT + 1;
  }
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-sushi-sada-1kg-pro-relaxaci");
