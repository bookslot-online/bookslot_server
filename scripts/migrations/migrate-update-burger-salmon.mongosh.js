/**
 * MIGRATE (existing seed): Sushi burger s lososem
 * Source: https://praha.sushiboss.cz/sushi-burger-s-lososem-p2624c205/
 * Target: shop_products._id = "burger_salmon"
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "burger_salmon";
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
    "Nori, rýže, smetanový sýr, losos, avokádo, yaki omáčka, unagi, sezam, těsto, panko strouhanka\n\nPřílohy: Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Норі, рис, вершковий сир, лосось, авокадо, соус yaki, unagi, кунжут, тісто, panko панірування\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Nori, rice, cream cheese, salmon, avocado, yaki sauce, unagi, sesame, dough, panko breadcrumbs\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Nori, Reis, Frischkäse, Lachs, Avocado, Yaki-Sauce, Unagi, Sesam, Teig, Panko-Paniermehl\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Nori, riz, fromage à la crème, saumon, avocat, sauce yaki, unagi, sésame, pâte, chapelure panko\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Nori, arroz, queso crema, salmon, aguacate, salsa yaki, unagi, sesamo, masa, pan rallado panko\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Nori, arroz, cream cheese, salmao, abacate, molho yaki, unagi, gergelim, massa, farinha panko\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Суші-бургер з лососем",
    cs: "Sushi burger s lososem",
    en: "Sushi burger with salmon",
    de: "Sushi-Burger mit Lachs",
    fr: "Sushi burger au saumon",
    es: "Sushi burger con salmon",
    "pt-BR": "Sushi burger com salmao",
  },
  weightGrams: 310,
  priceCents: NumberLong("33900"),
  imagePath: "/images/products/burgers/sushi_burger_s_lososem.jpg",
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

print("DONE migrate-update-burger-salmon");
