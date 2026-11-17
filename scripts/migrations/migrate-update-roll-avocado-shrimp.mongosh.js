/**
 * UPDATE: Roll Avokádo s krevetou (existing stub @ sortOrder 10)
 * Source: https://praha.sushiboss.cz/roll-avokado-s-krevetou-p1081c18c77/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-roll-avocado-shrimp.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_avocadoShrimp";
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
  cs:
    "Rýže, nori, smetanový sýr, krevety, avokádo, unagi omáčka\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, креветки, авокадо, соус unagi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, shrimp, avocado, unagi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Garnelen, Avocado, Unagi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, crevettes, avocat, sauce unagi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, gambas, aguacate, salsa unagi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, camarão, abacate, molho unagi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Рол Авокадо з креветкою",
    cs: "Roll Avokado s krevetou",
    en: "Avocado & shrimp roll",
    de: "Avocado & Garnele Rolle",
    fr: "Maki avocat & crevette",
    es: "Roll de aguacate y gambas",
    "pt-BR": "Roll de abacate com camarão",
  },
  weightGrams: 261,
  priceCents: NumberLong("21900"),
  imagePath: "/images/products/rolls/roll_avokado_s_krevetou.jpg",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  descriptions: detailTextByLocale,
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT UPDATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place, no shift)");
print("Current price:", current.priceCents, "→", patch.priceCents);
print("newProduct:", current.newProduct, "→ false");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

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

print("DONE migrate-update-roll-avocado-shrimp");
