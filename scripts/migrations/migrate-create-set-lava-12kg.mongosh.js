/**
 * CREATE: Sushi set Lava 1,2 kg
 * Source: https://praha.sushiboss.cz/sushi-set-lava-1-2-kg-p2688c57c74/
 * Target: NEW shop_products._id = "set_lava12kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-lava-12kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-lava-12kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_lava12kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-lava-1-2-kg-p2688c57c74/";
/** Slot 11 = right after Box pro 2 (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 11;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші «Лава» 1,2 кг",
    cs: "Sushi set Lava 1,2 kg",
    en: "Sushi set Lava 1.2 kg",
    de: "Sushi-Set Lava 1,2 kg",
    fr: "Sushi set Lava 1,2 kg",
    es: "Sushi set Lava 1,2 kg",
    "pt-BR": "Sushi set Lava 1,2 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1212,
  priceCents: NumberLong("73900"),
  compareAtCents: NumberLong("83900"),
  imagePath: "/images/products/sets/set_lava_12kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Baked krab roll",
        "Hot Roll Ayashi",
        "Baked kuřecí roll",
        "Roll Královna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Запечений рол з крабом",
        "Hot Roll Ayashi",
        "Запечений рол з куркою",
        "Рол Královna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Baked crab roll",
        "Hot Roll Ayashi",
        "Baked chicken roll",
        "Královna roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Gebackene Krabben-Rolle",
        "Hot Roll Ayashi",
        "Gebackene Hähnchen-Rolle",
        "Královna-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki crabe cuit au four",
        "Hot Roll Ayashi",
        "Maki poulet cuit au four",
        "Maki Královna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll cangrejo horneado",
        "Hot Roll Ayashi",
        "Roll pollo horneado",
        "Roll Královna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll caranguejo assado",
        "Hot Roll Ayashi",
        "Roll frango assado",
        "Roll Královna",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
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

print("DONE migrate-create-set-lava-12kg");
