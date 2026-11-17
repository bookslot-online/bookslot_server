/**
 * MIGRATE (existing seed): Fish-dog Crunch mix
 * Source: https://praha.sushiboss.cz/fish-dog-crunch-mix-p2512c81/
 * Target: shop_products._id = "fishDog_crunchMix"
 *
 * Legacy extras (not full garnish set — only 3 items under "Sada na ozdobu sushi"):
 *   ginger, soy sauce, unagi + roll add-ons + packaging.
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-crunch-mix.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-crunch-mix.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_crunchMix";

const dryRun = process.env.APPLY !== "1";

/** Same allow-list as legacy fish-dog product page (no extra_sushiSet / combo set). */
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
    "Rýže, nori, krémový sýr, vařená tygří kreveta, salát chuka, omáčka spicy, omáčka unagi, masago kaviár, těstíčko, panko strouhanka, smažený tuňák, losos\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Рис, норі, вершковий сир, варена тигрова креветка, салат чука, соус spicy, соус unagi, ікра масаго, тісто, panko панірування, смажений тунець, лосось\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, cooked tiger shrimp, chuka salad, spicy sauce, unagi sauce, masago caviar, batter, panko breadcrumbs, fried tuna, salmon\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, gekochte Tigergarnelen, Chuka-Salat, Spicy-Sauce, Unagi-Sauce, Masago-Kaviar, Teig, Panko-Paniermehl, gebratener Thunfisch, Lachs\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, crevette tigrée cuite, salade chuka, sauce spicy, sauce unagi, caviar masago, pâte, chapelure panko, thon frit, saumon\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, gamba tigre cocida, ensalada chuka, salsa spicy, salsa unagi, caviar masago, masa, pan rallado panko, atún frito, salmón\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, camarão tigre cozido, salada chuka, molho spicy, molho unagi, caviar masago, massa, farinha panko, atum frito, salmão\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Fish-dog Crunch mix",
    cs: "Fish-dog Crunch mix",
    en: "Fish-dog Crunch mix",
    de: "Fish-Dog Crunch mix",
    fr: "Fish-dog Crunch mix",
    es: "Fish-dog Crunch mix",
    "pt-BR": "Fish-dog Crunch mix",
  },
  weightGrams: 391,
  priceCents: NumberLong("29900"),
  imagePath: "/images/products/fishDogs/fish_dog_crunch_mix.jpg",
  active: true,
  newProduct: true,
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
print("Current image:", current.imagePath, "→", patch.imagePath);
print("Extras: legacy fish-dog allow-list (", FISH_DOG_LEGACY_EXTRAS.length, "items, no garnish set combo)");
print("Detail text → descriptions (Upřesnění style, no INGREDIENTS header); ingredients cleared");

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

print("DONE migrate-update-fish-dog-crunch-mix");
