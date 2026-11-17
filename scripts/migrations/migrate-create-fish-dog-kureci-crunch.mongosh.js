/**
 * CREATE: Fish-Dog Kuřecí Crunch
 * Source: https://praha.sushiboss.cz/fish-dog-kureci-crunch-p2665c81/
 * Target: NEW shop_products._id = "fishDog_kureciCrunch"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-kureci-crunch.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-kureci-crunch.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_kureciCrunch";
const legacyUrl = "https://praha.sushiboss.cz/fish-dog-kureci-crunch-p2665c81/";
/** Slot 18 = right after Fish-dog Crunch mix (previous fish-dog submission). */
const SORT_SLOT = 18;

const dryRun = process.env.APPLY !== "1";

const FISH_DOG_LEGACY_EXTRAS = [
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
  cs:
    "Rýže, nori, krémový sýr, uzené kuře, avokádo, unagi omáčka, sezam mix, těstíčko, panko strouhanka, spicy omáčka",
  uk:
    "Рис, норі, вершковий сир, копчена курка, авокадо, соус unagi, суміш кунжуту, тісто, panko панірування, соус spicy",
  en:
    "Rice, nori, cream cheese, smoked chicken, avocado, unagi sauce, sesame mix, batter, panko breadcrumbs, spicy sauce",
  de:
    "Reis, Nori, Frischkäse, geräuchertes Hähnchen, Avocado, Unagi-Sauce, Sesammix, Teig, Panko-Paniermehl, Spicy-Sauce",
  fr:
    "Riz, nori, fromage à la crème, poulet fumé, avocat, sauce unagi, mélange de sésame, pâte, chapelure panko, sauce spicy",
  es:
    "Arroz, nori, queso crema, pollo ahumado, aguacate, salsa unagi, mezcla de sésamo, masa, pan rallado panko, salsa spicy",
  "pt-BR":
    "Arroz, nori, cream cheese, frango defumado, abacate, molho unagi, mix de gergelim, massa, farinha panko, molho spicy",
};

const doc = {
  category: "fishDogs",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Fish-Dog Kuřecí Crunch",
    cs: "Fish-Dog Kuřecí Crunch",
    en: "Fish-Dog Chicken Crunch",
    de: "Fish-Dog Hähnchen Crunch",
    fr: "Fish-Dog Poulet Crunch",
    es: "Fish-Dog Pollo Crunch",
    "pt-BR": "Fish-Dog Frango Crunch",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: FISH_DOG_LEGACY_EXTRAS,
  weightGrams: 385,
  priceCents: NumberLong("19900"),
  imagePath: "/images/products/fishDogs/fish_dog_kureci_crunch.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after fishDog_crunchMix @ 17)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: true (Novinka ✅)");
print("Extras: legacy fish-dog allow-list (", FISH_DOG_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

const result = applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-fish-dog-kureci-crunch");
