/**
 * MIGRATE (existing seed): Fish-dog s lososem
 * Source: https://praha.sushiboss.cz/fish-dog-s-lososem-p2347c81/
 * Target: shop_products._id = "fishDog_salmon"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-salmon.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-salmon.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_salmon";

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

const patch = {
  names: {
    uk: "Fish-dog з лососем",
    cs: "Fish-dog s lososem",
    en: "Fish-dog with salmon",
    de: "Fish-Dog mit Lachs",
    fr: "Fish-dog au saumon",
    es: "Fish-dog con salmon",
    "pt-BR": "Fish-dog com salmao",
  },
  weightGrams: 391,
  priceCents: NumberLong("29900"),
  imagePath: "/images/products/fishDogs/fish_dog_s_lososem.jpg",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: FISH_DOG_LEGACY_EXTRAS,
  descriptions: detailTextByLocale,
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place)");
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Extras: legacy fish-dog allow-list (", FISH_DOG_LEGACY_EXTRAS.length, "items)");
print("Detail text → descriptions; newProduct: false");

printPreflightReport(productId, current, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const result = col.updateOne(
    { _id: productId },
    { $set: patch, $unset: { compareAtCents: "", ingredients: "" } }
  );
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-update-fish-dog-salmon");
