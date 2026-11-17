/**
 * MIGRATE: sushi_cucumber → sushi_eel (wrong legacy id; image was already úhoř)
 * Source: https://praha.sushiboss.cz/sushi-s-uhorem-p123c20/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-rename-sushi-eel.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const OLD_ID = "sushi_cucumber";
const productId = "sushi_eel";

const detailTextByLocale = {
  cs: "Rýže, nori, úhoř, omáčka unagi, světlý sezam",
  uk: "Рис, норі, вугор, соус unagi, світлий кунжут",
  en: "Rice, nori, eel, unagi sauce, white sesame",
  de: "Reis, Nori, Aal, Unagi-Sauce, weißer Sesam",
  fr: "Riz, nori, anguille, sauce unagi, sésame blanc",
  es: "Arroz, nori, anguila, salsa unagi, sesamo blanco",
  "pt-BR": "Arroz, nori, enguia, molho unagi, gergelim branco",
};

const patch = {
  _id: productId,
  category: "sushi",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Нігірі з вугрем",
    cs: "Sushi s úhořem",
    en: "Sushi with eel",
    de: "Sushi mit Aal",
    fr: "Sushi à l'anguille",
    es: "Sushi con anguila",
    "pt-BR": "Sushi com enguia",
  },
  weightGrams: 40,
  priceCents: NumberLong("8900"),
  imagePath: "/images/products/sushi/sushi_s_uhorem.png",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: [],
  descriptions: detailTextByLocale,
  ingredients: {},
};

const old = col.findOne({ _id: OLD_ID });
if (!old) {
  print("ERROR: expected legacy row not found:", OLD_ID);
  quit(1);
}

patch.sortOrder = old.sortOrder;

print("=== PREFLIGHT MIGRATE:", OLD_ID, "→", productId, "===");
print("sortOrder:", patch.sortOrder, "(same slot)");
print("price:", old.priceCents, "→", patch.priceCents, "(89 Kč legacy)");
print("Rename id + fix names/descriptions/price");

const existingNew = col.findOne({ _id: productId });
if (existingNew) {
  printPreflightReport(productId, existingNew, patch);
} else {
  print("New _id:", productId, "(insert + delete", OLD_ID + ")");
}

if (dryRun) {
  print("DRY RUN — set APPLY=1 to update Mongo.");
} else {
  col.deleteOne({ _id: productId });
  col.insertOne(patch);
  col.deleteOne({ _id: OLD_ID });
  print("APPLIED: inserted", productId, "deleted", OLD_ID);
}

print("DONE migrate-rename-sushi-eel");
