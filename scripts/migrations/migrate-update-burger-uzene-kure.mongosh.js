/**
 * MIGRATE (existing seed): Sushi Burger Uzené kuře
 * Source: https://praha.sushiboss.cz/sushi-burger-uzene-kure-p2623c205/
 * Target: shop_products._id = "burger_uzeneKure"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-burger-uzene-kure.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-burger-uzene-kure.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "burger_uzeneKure";

const dryRun = process.env.APPLY !== "1";

const BURGER_LEGACY_EXTRAS = [
  "extra_sushiSet",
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
    "Nori, rýže, smetanový sýr, uzené kuře, sýr čedar, okurka, yaki omáčka, unagi, těsto, panko strouhanka\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Норі, рис, вершковий сир, копчена курка, сир чеддер, огірок, соус yaki, unagi, тісто, пanko панірування\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Nori, rice, cream cheese, smoked chicken, cheddar cheese, cucumber, yaki sauce, unagi, dough, panko breadcrumbs\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Nori, Reis, Frischkäse, geräuchertes Hähnchen, Cheddar, Gurke, Yaki-Sauce, Unagi, Teig, Panko-Paniermehl\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Nori, riz, fromage à la crème, poulet fumé, cheddar, concombre, sauce yaki, unagi, pâte, chapelure panko\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Nori, arroz, queso crema, pollo ahumado, queso cheddar, pepino, salsa yaki, unagi, masa, pan rallado panko\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Nori, arroz, cream cheese, frango defumado, queijo cheddar, pepino, molho yaki, unagi, massa, farinha panko\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Суші-бургер з копченою куркою",
    cs: "Sushi Burger Uzené kuře",
    en: "Sushi burger with smoked chicken",
    de: "Sushi-Burger mit geräuchertem Hühnchen",
    fr: "Sushi burger au poulet fumé",
    es: "Sushi burger con pollo ahumado",
    "pt-BR": "Sushi burger com frango defumado",
  },
  weightGrams: 320,
  priceCents: NumberLong("24900"),
  imagePath: "/images/products/burgers/sushi_burger_uzene_kure.jpg",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: BURGER_LEGACY_EXTRAS,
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
print("Extras: legacy burger allow-list (", BURGER_LEGACY_EXTRAS.length, "items)");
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

print("DONE migrate-update-burger-uzene-kure");
