/**
 * CREATE: Roll Philadelphia classic
 * Source: https://praha.sushiboss.cz/roll-philadelphia-classic-p2368c18c77/
 * Target: NEW shop_products._id = "roll_philadelphiaClassic"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-philadelphia-classic.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_philadelphiaClassic";
/** Slot 34 = after roll_alaskaShrimp @ 33, before fishDogs. */
const SORT_SLOT = 34;

const dryRun = process.env.APPLY !== "1";

const ROLL_LEGACY_EXTRAS = [
  "extra_sushiSet",
  "extra_sushiSetSidesCombo",
  "extra_holders",
  "extra_wasabi1",
  "extra_pickledGinger1",
  "extra_soySauce1",
  "extra_unagiSauce20gPlus",
  "extra_salmon20g",
  "extra_salmonTeriyaki20g",
  "extra_tuna20g",
  "extra_eel20g",
  "extra_shrimp20g",
  "extra_avocado20g",
  "extra_creamCheese20g",
  "extra_packaging",
];

const detailTextByLocale = {
  cs: "Rýže, nori, smetanový sýr, losos",
  uk: "Рис, норі, вершковий сир, лосось",
  en: "Rice, nori, cream cheese, salmon",
  de: "Reis, Nori, Frischkäse, Lachs",
  fr: "Riz, nori, fromage à la crème, saumon",
  es: "Arroz, nori, queso crema, salmón",
  "pt-BR": "Arroz, nori, cream cheese, salmão",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Philadelphia classic",
    cs: "Roll Philadelphia classic",
    en: "Philadelphia classic roll",
    de: "Philadelphia classic Rolle",
    fr: "Maki Philadelphia classic",
    es: "Roll Philadelphia classic",
    "pt-BR": "Roll Philadelphia classic",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 246,
  priceCents: NumberLong("20900"),
  imagePath: "/images/products/rolls/roll_philadelphia_classic.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_alaskaShrimp @ 33)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: false (not Novinka — user policy for new imports)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-philadelphia-classic");
