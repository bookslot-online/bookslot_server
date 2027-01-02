/**
 * MIGRATE (existing seed): Sushi burger s krevetami
 * Source: https://praha.sushiboss.cz/sushi-burger-s-krevetami-p2625c205/
 * Target: shop_products._id = "burger_shrimp"
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "burger_shrimp";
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
    "Nori, rýže, smetanový sýr, krevety, avokádo, yaki omáčka, unagi, sezam, těsto, panko strouhanka\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Норі, рис, вершковий сир, креветки, авокадо, соус yaki, unagi, кунжут, тісто, panko панірування\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Nori, rice, cream cheese, shrimp, avocado, yaki sauce, unagi, sesame, dough, panko breadcrumbs\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Nori, Reis, Frischkäse, Garnelen, Avocado, Yaki-Sauce, Unagi, Sesam, Teig, Panko-Paniermehl\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Nori, riz, fromage à la crème, crevettes, avocat, sauce yaki, unagi, sésame, pâte, chapelure panko\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Nori, arroz, queso crema, camaron, aguacate, salsa yaki, unagi, sesamo, masa, pan rallado panko\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Nori, arroz, cream cheese, camarao, abacate, molho yaki, unagi, gergelim, massa, farinha panko\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Суші-бургер з креветками",
    cs: "Sushi burger s krevetami",
    en: "Sushi burger with shrimp",
    de: "Sushi-Burger mit Garnelen",
    fr: "Sushi burger aux crevettes",
    es: "Sushi burger con camaron",
    "pt-BR": "Sushi burger com camarao",
  },
  weightGrams: 298,
  priceCents: NumberLong("34900"),
  imagePath: "/images/products/burgers/sushi_burger_s_krevetami.jpg",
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

print("DONE migrate-update-burger-shrimp");
