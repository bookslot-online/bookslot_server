/**
 * UPDATE: Roll Avokádo smažený losos (existing seed roll_avocadoFriedSalmon)
 * Source: https://praha.sushiboss.cz/roll-avokado-smazeny-losos-p2336c18c77/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-roll-avocado-fried-salmon.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_avocadoFriedSalmon";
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
    "Rýže, nori, smetanový sýr, avokádo, smažený losos, spicy omáčka, omáčka unagi, sezam\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, авокадо, смажений лосось, гострий соус, соус unagi, кунжут\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, avocado, fried salmon, spicy sauce, unagi sauce, sesame\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Avocado, gebratener Lachs, scharfe Sauce, Unagi-Sauce, Sesam\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, avocat, saumon frit, sauce épicée, sauce unagi, sésame\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, aguacate, salmón frito, salsa picante, salsa unagi, sésamo\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, abacate, salmão frito, molho picante, molho unagi, gergelim\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Рол Авокадо зі смаженим лососем",
    cs: "Roll Avokádo smažený losos",
    en: "Avocado & fried salmon roll",
    de: "Avocado & gebratener Lachs Rolle",
    fr: "Maki avocat & saumon frit",
    es: "Roll de aguacate y salmón frito",
    "pt-BR": "Roll de abacate com salmão frito",
  },
  weightGrams: 298,
  priceCents: NumberLong("19900"),
  imagePath: "/images/products/rolls/roll_avokado_smazeny_losos.jpg",
  active: true,
  newProduct: true,
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  descriptions: detailTextByLocale,
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT UPDATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place)");
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");
print("newProduct: true (Novinka ✅)");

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

print("DONE migrate-update-roll-avocado-fried-salmon");
