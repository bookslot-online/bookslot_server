/**
 * CREATE: Set Boss Party 2 kg
 * Source: https://praha.sushiboss.cz/set-boss-party-2-kg-p2558c57c73/
 * Target: NEW shop_products._id = "set_bossParty2kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-boss-party-2kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-boss-party-2kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_bossParty2kg";
const legacyUrl = "https://praha.sushiboss.cz/set-boss-party-2-kg-p2558c57c73/";
/** Slot 15 = right after Hot Fila (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 15;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Boss Party» 2 кг",
    cs: "Set Boss Party 2 kg",
    en: "Boss Party Set 2 kg",
    de: "Set Boss Party 2 kg",
    fr: "Set Boss Party 2 kg",
    es: "Set Boss Party 2 kg",
    "pt-BR": "Set Boss Party 2 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1850,
  priceCents: NumberLong("79900"),
  compareAtCents: NumberLong("159900"),
  imagePath: "/images/products/sets/set_boss_party_2kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia",
        "roll California v sezamu",
        "roll „Chci k moři“",
        "roll Líný tuňákový",
        "roll Líný krabí chilli",
        "roll California tempura",
        "roll Tuňákový tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 4 ks, wasabi - 4 ks",
        },
        { kind: "ROLLS", detail: "56 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Філадельфія",
        "рол California в кунжуті",
        "рол «Хочу до моря»",
        "рол лінивий з тунцем",
        "рол лінивий крабовий з чилі",
        "рол California tempura",
        "рол тунець tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 4 шт, васабі — 4 шт",
        },
        { kind: "ROLLS", detail: "56 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll",
        "California roll in sesame",
        '"Chci k moři" roll',
        "Lazy tuna roll",
        "Lazy crab chili roll",
        "California tempura roll",
        "Tuna tempura roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "56 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Philadelphia-Rolle",
        "California-Rolle in Sesam",
        "Rolle „Chci k moři“",
        "Lazy Thunfisch-Rolle",
        "Lazy Krabben-Chili-Rolle",
        "California-Tempura-Rolle",
        "Thunfisch-Tempura-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 4 Stk, Wasabi - 4 Stk",
        },
        { kind: "ROLLS", detail: "56 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Philadelphia",
        "Maki California au sésame",
        "Maki « Chci k moři »",
        "Maki lazy au thon",
        "Maki lazy au crabe et piment",
        "Maki California tempura",
        "Maki thon tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "56 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Philadelphia",
        "Roll California en sésamo",
        "Roll «Chci k moři»",
        "Roll lazy con atún",
        "Roll lazy con cangrejo y chili",
        "Roll California tempura",
        "Roll atún tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 4 uds, wasabi - 4 uds",
        },
        { kind: "ROLLS", detail: "56 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Philadelphia",
        "Roll California no gergelim",
        "Roll «Chci k moři»",
        "Roll lazy com atum",
        "Roll lazy com caranguejo e chili",
        "Roll California tempura",
        "Roll atum tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 4 un, wasabi - 4 un",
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
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka) velka.sortOrder = SORT_SLOT + 1;
  state.nextSortOrder = SORT_SLOT + 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-boss-party-2kg");
