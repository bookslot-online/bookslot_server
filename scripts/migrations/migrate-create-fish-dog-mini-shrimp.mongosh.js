/**
 * CREATE: Mini fish-dog s krevetou
 * Source: https://praha.sushiboss.cz/mini-fish-dog-s-krevetou-p2348c81/
 * Target: NEW shop_products._id = "fishDog_miniShrimp"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-mini-shrimp.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-fish-dog-mini-shrimp.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_miniShrimp";
const legacyUrl = "https://praha.sushiboss.cz/mini-fish-dog-s-krevetou-p2348c81/";
/** Slot 19 = right after Fish-Dog Kuřecí Crunch (previous submission). */
const SORT_SLOT = 19;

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
    "Rýže, nori, smetanový sýr, vařená tygří kreveta, avokádo, omáčka unagi, spicy omáčka, sezam\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Рис, норі, вершковий сир, варена тигрова креветка, авокадо, соус unagi, соус spicy, кунжут\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, cooked tiger shrimp, avocado, unagi sauce, spicy sauce, sesame\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, gekochte Tigergarnelen, Avocado, Unagi-Sauce, Spicy-Sauce, Sesam\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, crevette tigrée cuite, avocat, sauce unagi, sauce spicy, sésame\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, gamba tigre cocida, aguacate, salsa unagi, salsa spicy, sésamo\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, camarão tigre cozido, abacate, molho unagi, molho spicy, gergelim\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "fishDogs",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Mini fish-dog з креветкою",
    cs: "Mini fish-dog s krevetou",
    en: "Mini fish-dog with shrimp",
    de: "Mini Fish-Dog mit Garnelen",
    fr: "Mini fish-dog aux crevettes",
    es: "Mini fish-dog con gamba",
    "pt-BR": "Mini fish-dog com camarao",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: FISH_DOG_LEGACY_EXTRAS,
  weightGrams: 195,
  priceCents: NumberLong("14900"),
  imagePath: "/images/products/fishDogs/fish_dog_mini_s_krevetou.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after fishDog_kureciCrunch @ 18)");
print("Note: fishDog_shrimp (391 g / 299 Kč) stays separate — this is the mini SKU");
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
print("DONE migrate-create-fish-dog-mini-shrimp");
