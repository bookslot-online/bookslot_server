/**
 * CREATE: Set sushi Praha 1,5 kg
 * Source: https://praha.sushiboss.cz/set-sushi-praha1-5-kg-p2641c57c74/
 * Target: NEW shop_products._id = "set_sushiPraha15kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-praha-15kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-praha-15kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiPraha15kg";
const legacyUrl = "https://praha.sushiboss.cz/set-sushi-praha1-5-kg-p2641c57c74/";
/** Slot 22 = right after Set Pro pár (previous submission). Seed sets shift down on apply. */
const SORT_SLOT = 22;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Praha» 1,5 кг",
    cs: "Set sushi Praha1,5 kg",
    en: "Sushi Set Prague 1.5 kg",
    de: "Set sushi Praha 1,5 kg",
    fr: "Set sushi Praha 1,5 kg",
    es: "Set sushi Praha 1,5 kg",
    "pt-BR": "Set sushi Praha 1,5 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1508,
  priceCents: NumberLong("89900"),
  compareAtCents: NumberLong("109900"),
  imagePath: "/images/products/sets/set_sushi_praha_15kg.jpg",
  active: true,
  newProduct: false,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll pečená ze sopky",
        "roll Ayashiho hot roll",
        "roll krabího dortu",
        "roll Philadelphia classic 4 ks",
        "futomak tamago",
        "roll klasická filadelfská s tuňákem 4 ks",
        "roll Philadelphia v sezamové směsi",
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
        "рол «Запечена з вулкана»",
        "рол Ayashiho hot roll",
        "рол «Krabí dort»",
        "рол Philadelphia classic 4 шт",
        "futomaki tamago",
        "рол класична Philadelphia з тунцем 4 шт",
        "рол Philadelphia в кунжутовій суміші",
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
        "Baked from volcano roll",
        "Ayashi hot roll",
        "Crab cake roll",
        "Philadelphia classic roll 4 pcs",
        "Tamago futomaki",
        "Classic Philadelphia with tuna roll 4 pcs",
        "Philadelphia roll in sesame mix",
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
        "Rolle „Gebacken vom Vulkan“",
        "Rolle Ayashiho hot roll",
        "Rolle Krabbenkuchen",
        "Rolle Philadelphia classic 4 Stk",
        "Futomaki tamago",
        "Rolle klassische Philadelphia mit Thunfisch 4 Stk",
        "Rolle Philadelphia in Sesammischung",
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
        "Maki gratiné du volcan",
        "Maki Ayashiho hot roll",
        "Maki gâteau de crabe",
        "Maki Philadelphia classic 4 pcs",
        "Futomaki tamago",
        "Maki Philadelphia classique au thon 4 pcs",
        "Maki Philadelphia au mélange de sésame",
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
        "Roll horneado del volcán",
        "Roll Ayashiho hot roll",
        "Roll pastel de cangrejo",
        "Roll Philadelphia classic 4 uds",
        "Futomaki tamago",
        "Roll Philadelphia clásica con atún 4 uds",
        "Roll Philadelphia en mezcla de sésamo",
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
        "Roll assado do vulcão",
        "Roll Ayashiho hot roll",
        "Roll bolo de caranguejo",
        "Roll Philadelphia classic 4 un",
        "Futomaki tamago",
        "Roll Philadelphia clássica com atum 4 un",
        "Roll Philadelphia em mistura de gergelim",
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
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-sushi-praha-15kg");
