/**
 * CREATE: Sushi set června 1,3 kg
 * Source: https://praha.sushiboss.cz/sushi-set-cervna-1-3-kg-p2674c57c72/
 * Target: NEW shop_products._id = "set_cervna13kg"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-cervna-13kg.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-cervna-13kg.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_cervna13kg";
const legacyUrl = "https://praha.sushiboss.cz/sushi-set-cervna-1-3-kg-p2674c57c72/";
/** Slot 2 = third in migrated catalog (after Ahoj léto, Summer Box). */
const SORT_SLOT = 2;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет суші червень 1,3 кг",
    cs: "Sushi set června 1,3 kg",
    en: "Sushi set June 1.3 kg",
    de: "Sushi-Set Juni 1,3 kg",
    fr: "Sushi set juin 1,3 kg",
    es: "Sushi set junio 1,3 kg",
    "pt-BR": "Sushi set junho 1,3 kg",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1275,
  priceCents: NumberLong("64900"),
  compareAtCents: NumberLong("82500"),
  imagePath: "/images/products/sets/set_cervna_13kg.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Chci k moři",
        "roll Alaska s krevetou 4 ks",
        "roll Philadelphia v sezamovém mixu 4 ks",
        "roll Letní",
        "roll California s červeným kaviárem masago",
        "roll Líné kuře",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "roll Chci k moři",
        "roll Alaska з креветкою 4 ks",
        "roll Philadelphia в кунжутовій суміші 4 ks",
        "roll Letní",
        "roll California з червоною ікрою масаго",
        "roll Líné kuře",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll Chci k moři",
        "roll Alaska with shrimp 4 pcs",
        "roll Philadelphia in sesame mix 4 pcs",
        "roll Letní",
        "roll California with red masago caviar",
        "roll Lazy chicken roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Chci k moři",
        "Rolle Alaska mit Garnele 4 Stk",
        "Rolle Philadelphia in Sesammischung 4 Stk",
        "Rolle Letní",
        "Rolle California mit rotem Masago-Kaviar",
        "Rolle Lazy Huhn",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki Chci k moři",
        "maki Alaska aux crevettes 4 pcs",
        "maki Philadelphia au melange de sesame 4 pcs",
        "maki Letní",
        "maki California au masago rouge",
        "maki Lazy poulet",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre marine - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll Chci k moři",
        "roll Alaska con gambas 4 uds",
        "roll Philadelphia en mezcla de sesamo 4 uds",
        "roll Letní",
        "roll California con masago rojo",
        "roll Lazy pollo",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll Chci k moři",
        "roll Alaska com camarao 4 un",
        "roll Philadelphia em mistura de gergelim 4 un",
        "roll Letní",
        "roll California com masago vermelho",
        "roll Lazy frango",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "40 un" },
      ],
    },
  },
};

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

print("DONE migrate-create-set-cervna-13kg");
