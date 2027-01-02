/**
 * CREATE: Summer Box 1,5 kg + roll zdarma!
 * Source: https://praha.sushiboss.cz/summer-box-1-5-kg-roll-zdarma-p2691c57c73/
 * Target: NEW shop_products._id = "set_summerBox15kgRollZdarma"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-summer-box-15kg-roll-zdarma.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-summer-box-15kg-roll-zdarma.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_summerBox15kgRollZdarma";
const legacyUrl = "https://praha.sushiboss.cz/summer-box-1-5-kg-roll-zdarma-p2691c57c73/";
/** Slot 1 = second in catalog (right after set_ahojLetoDarek). Slot 2 stays free for the next migration. */
const SORT_SLOT = 1;

const dryRun = process.env.APPLY !== "1";
const sortOrder = SORT_SLOT;

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Літній бокс 1,5 кг + безкоштовний рол",
    cs: "Summer Box 1,5 kg + roll zdarma!",
    en: "Summer Box 1.5 kg + free roll",
    de: "Summer Box 1,5 kg + Gratis-Rolle",
    fr: "Summer Box 1,5 kg + roll offert !",
    es: "Summer Box 1,5 kg + roll gratis",
    "pt-BR": "Summer Box 1,5 kg + roll grátis",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1514,
  priceCents: NumberLong("79900"),
  compareAtCents: NumberLong("94700"),
  imagePath: "/images/products/sets/set_summer_box_15kg_roll_zdarma.jpg",
  active: true,
  newProduct: true,
  sortOrder,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia Masago Teriyaki",
        "roll Mix Chicken",
        "roll Líný tuňák 4 ks",
        "roll California v sezamu",
        "roll Philadelphia 4 ks",
        "roll Líné kuře 4 ks",
        "roll Philadelphia v černém sezamu 4 ks",
        "Roll zdarma: roll Líný losos",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "roll Philadelphia Masago Teriyaki",
        "roll Mix Chicken",
        "roll Líný tuňák 4 ks",
        "roll California в кунжуті",
        "roll Philadelphia 4 ks",
        "roll Líné kuře 4 ks",
        "roll Philadelphia в чорному кунжуті 4 ks",
        "Безкоштовний рол: roll Líný losos",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll Philadelphia Masago Teriyaki",
        "roll Mix Chicken",
        "roll Lazy tuna 4 pcs",
        "roll California in sesame",
        "roll Philadelphia 4 pcs",
        "roll Lazy chicken 4 pcs",
        "roll Philadelphia in black sesame 4 pcs",
        "Free roll: Lazy salmon roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia Masago Teriyaki",
        "Rolle Mix Chicken",
        "Rolle Lazy Thunfisch 4 Stk",
        "Rolle California im Sesam",
        "Rolle Philadelphia 4 Stk",
        "Rolle Lazy Huhn 4 Stk",
        "Rolle Philadelphia im schwarzen Sesam 4 Stk",
        "Gratis-Rolle: Lazy Lachs-Rolle",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki Philadelphia Masago Teriyaki",
        "maki Mix Chicken",
        "maki Lazy thon 4 pcs",
        "maki California au sesame",
        "maki Philadelphia 4 pcs",
        "maki Lazy poulet 4 pcs",
        "maki Philadelphia au sesame noir 4 pcs",
        "Roll offert : maki Lazy saumon",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre marine - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll Philadelphia Masago Teriyaki",
        "roll Mix Chicken",
        "roll Lazy atun 4 uds",
        "roll California en sesamo",
        "roll Philadelphia 4 uds",
        "roll Lazy pollo 4 uds",
        "roll Philadelphia en sesamo negro 4 uds",
        "Roll gratis: roll Lazy salmon",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll Philadelphia Masago Teriyaki",
        "roll Mix Chicken",
        "roll Lazy atum 4 un",
        "roll California em gergelim",
        "roll Philadelphia 4 un",
        "roll Lazy frango 4 un",
        "roll Philadelphia em gergelim preto 4 un",
        "Roll gratis: roll Lazy salmao",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "40 un" },
      ],
    },
  },
};

if (!dryRun) {
  // Summer at 1; leave sortOrder 2 for the next migrated set; push Velká párta + seed sets down.
  const shift = col.updateMany(
    { category: "sets", sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 2 } }
  );
  print("Shifted sets sortOrder +2 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

const result = applyProductCreate(col, productId, doc, dryRun);

if (!dryRun && result.ok) {
  const state = readMigrationOrder();
  state.migratedSets = state.migratedSets.filter((e) => e.id !== productId);
  state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka) velka.sortOrder = 3;
  state.nextSortOrder = 2;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=2 (slot for next migration)");
}

print("DONE migrate-create-set-summer-box-15kg-roll-zdarma");
