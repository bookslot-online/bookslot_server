/**
 * RENAME + UPDATE: Roll Philadelphia s úhořem (legacy mis-stubbed as roll_philadelphiaCucumber)
 * Source: https://praha.sushiboss.cz/roll-philadelphia-s-uhorem-p1090c18c77/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-roll-philadelphia-eel.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_philadelphiaEel";
const legacyId = "roll_philadelphiaCucumber";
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
    "Rýže, nori, okurka, úhoř, unagi omáčka, smetanový sýr, lehký sezam\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, огірок, вугор, соус unagi, вершковий сир, легкий кунжут\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cucumber, eel, unagi sauce, cream cheese, light sesame\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Gurke, Aal, Unagi-Sauce, Frischkäse, leichter Sesam\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, concombre, anguille, sauce unagi, fromage à la crème, sésame léger\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, pepino, anguila, salsa unagi, queso crema, sésamo ligero\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, pepino, enguia, molho unagi, cream cheese, gergelim leve\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Рол Philadelphia з вугрем",
    cs: "Roll Philadelphia s úhořem",
    en: "Philadelphia roll with eel",
    de: "Philadelphia-Rolle mit Aal",
    fr: "Maki Philadelphia à l'anguille",
    es: "Roll Philadelphia con anguila",
    "pt-BR": "Roll Philadelphia com enguia",
  },
  weightGrams: 276,
  priceCents: NumberLong("33900"),
  imagePath: "/images/products/rolls/roll_philadelphia_s_uhorem.jpg",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  descriptions: detailTextByLocale,
};

const current = col.findOne({ _id: productId });
const legacy = col.findOne({ _id: legacyId });

if (!current && !legacy) {
  print("ERROR: neither", productId, "nor", legacyId, "found in shop_products");
  quit(1);
}

const base = current || legacy;
const sortOrder = base.sortOrder;

print("=== PREFLIGHT RENAME + UPDATE: Roll Philadelphia s úhořem ===");
print("Target _id:", productId);
if (legacy && !current) {
  print("Rename:", legacyId, "→", productId, "(deactivate legacy stub)");
}
print("sortOrder:", sortOrder, "(update in place, no shift)");
print("Current price:", base.priceCents, "→", patch.priceCents);
print("newProduct: false (not Novinka — user policy for new imports)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

printPreflightReport(productId, base, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else if (current) {
  const result = col.updateOne(
    { _id: productId },
    { $set: patch, $unset: { compareAtCents: "", ingredients: "" } }
  );
  print("APPLIED update matched=", result.matchedCount, "modified=", result.modifiedCount);
  if (legacy && legacy.active) {
    col.updateOne({ _id: legacyId }, { $set: { active: false } });
    print("Deactivated legacy stub:", legacyId);
  }
} else {
  const newDoc = Object.assign({}, legacy, patch, {
    _id: productId,
    category: legacy.category || "rolls",
    sortOrder: legacy.sortOrder,
    _class: legacy._class || "com.panasiuk.pidkati.model.shop.ShopProduct",
  });
  col.insertOne(newDoc);
  col.updateOne({ _id: legacyId }, { $set: { active: false } });
  print("Inserted", productId, "and deactivated", legacyId);
}

print("DONE migrate-update-roll-philadelphia-eel");
