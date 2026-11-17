/**
 * CREATE: Set Fila v trendu 1,5 kg
 * Source: https://praha.sushiboss.cz/set-fila-v-trendu-1-5-kg-p2630c57c73/
 * Target: NEW shop_products._id = "set_filaVTrendu15kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-fila-v-trendu-15kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-fila-v-trendu-15kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_filaVTrendu15kg";
const legacyUrl = "https://praha.sushiboss.cz/set-fila-v-trendu-1-5-kg-p2630c57c73/";
/** Slot 8 = right after Lots of Fish (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 8;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Fila в тренді» 1,5 кг",
    cs: "Set Fila v trendu 1,5 kg",
    en: "Set Fila in Trend 1.5 kg",
    de: "Set Fila im Trend 1,5 kg",
    fr: "Set Fila tendance 1,5 kg",
    es: "Set Fila en tendencia 1,5 kg",
    "pt-BR": "Set Fila em tendência 1,5 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1488,
  priceCents: NumberLong("79900"),
  imagePath: "/images/products/sets/set_fila_v_trendu_15kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll s filetem z tuňáka královského",
        "roll s kuřecím masem mix",
        "roll s filetem z bonito",
        "roll kalifornská v masagu",
        "roll kalifornská tempura",
        "roll tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 3 ks, wasabi - 3 ks",
        },
        { kind: "ROLLS", detail: "48 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол з filé королівського тунця",
        "рол з курячим м'ясом mix",
        "рол з filé боніто",
        "рол калifornійська з масаго",
        "рол калifornійська темпура",
        "рол tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 3 шт, васабі — 3 шт",
        },
        { kind: "ROLLS", detail: "48 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll with royal tuna fillet",
        "roll with chicken mix",
        "roll with bonito fillet",
        "California roll with masago",
        "California tempura roll",
        "tamago tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "48 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle mit königlichem Thunfischfilet",
        "Rolle mit Hähnchenmix",
        "Rolle mit Bonito-Filet",
        "California-Rolle mit Masago",
        "California-Tempura-Rolle",
        "Tamago-Tempura-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 3 Stk, Wasabi - 3 Stk",
        },
        { kind: "ROLLS", detail: "48 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki au filet de thon royal",
        "maki au poulet mix",
        "maki au filet de bonite",
        "maki California au masago",
        "maki California tempura",
        "maki tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 3 pcs, wasabi - 3 pcs",
        },
        { kind: "ROLLS", detail: "48 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll con filete de atún real",
        "roll con pollo mix",
        "roll con filete de bonito",
        "roll California con masago",
        "roll California tempura",
        "roll tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 3 uds, wasabi - 3 uds",
        },
        { kind: "ROLLS", detail: "48 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll com filé de atum real",
        "roll com frango mix",
        "roll com filé de bonito",
        "roll California com masago",
        "roll California tempura",
        "roll tamago tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 3 un, wasabi - 3 un",
        },
        { kind: "ROLLS", detail: "48 un" },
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

print("DONE migrate-create-set-fila-v-trendu-15kg");
