/**
 * CREATE: Mini fish-dog s lososem
 * Source: https://praha.sushiboss.cz/mini-fish-dog-s-lososem-p2352c81/
 * Target: NEW shop_products._id = "fishDog_miniSalmon"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-mini-salmon.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-mini-salmon.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_miniSalmon";
const legacyUrl = "https://praha.sushiboss.cz/mini-fish-dog-s-lososem-p2352c81/";
/** Slot 20 = right after Mini fish-dog s krevetou (previous submission). */
const SORT_SLOT = 20;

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
    "Rýže, nori, smetanový sýr, losos, avokádo, omáčka unagi, spicy omáčka, sezam\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Рис, норі, вершковий сир, лосось, авокадо, соус unagi, соус spicy, кунжут\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, salmon, avocado, unagi sauce, spicy sauce, sesame\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Lachs, Avocado, Unagi-Sauce, Spicy-Sauce, Sesam\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, saumon, avocat, sauce unagi, sauce spicy, sésame\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, salmón, aguacate, salsa unagi, salsa spicy, sésamo\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, salmão, abacate, molho unagi, molho spicy, gergelim\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "fishDogs",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Mini fish-dog з лососем",
    cs: "Mini fish-dog s lososem",
    en: "Mini fish-dog with salmon",
    de: "Mini Fish-Dog mit Lachs",
    fr: "Mini fish-dog au saumon",
    es: "Mini fish-dog con salmon",
    "pt-BR": "Mini fish-dog com salmao",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: FISH_DOG_LEGACY_EXTRAS,
  weightGrams: 195,
  priceCents: NumberLong("14900"),
  imagePath: "/images/products/fishDogs/fish_dog_mini_s_lososem.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after fishDog_miniShrimp @ 19)");
print("Note: fishDog_salmon (391 g / 279 Kč) stays separate — this is the mini SKU");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: false (Novinka ❌ — say if you want true)");
print("Extras: legacy fish-dog allow-list (", FISH_DOG_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-fish-dog-mini-salmon");
