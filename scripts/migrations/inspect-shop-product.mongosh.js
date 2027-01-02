/**
 * Print current description/set-content state for a shop product (preflight helper).
 *
 * Usage:
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/inspect-shop-product.mongosh.js -- set_doubleFish
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const productId = process.argv.find((arg) => /^[a-z][a-zA-Z0-9_]*$/.test(arg) && arg.includes("_"));
if (!productId) {
  print("Usage: mongosh <uri>/sushiboss inspect-shop-product.mongosh.js -- <product_id>");
  quit(1);
}

const col = db.getCollection("shop_products");
const doc = col.findOne({ _id: productId });
if (!doc) {
  print("NOT FOUND:", productId);
  quit(1);
}

const summary = fieldSummary(doc);
print("=== INSPECT:", productId, "===");
print("category:", doc.category);
print("names.cs:", doc.names?.cs ?? "(missing)");
print("descriptions:", summary.hasDescriptions ? JSON.stringify(doc.descriptions) : "empty");
print("ingredients:", summary.hasIngredients ? JSON.stringify(doc.ingredients) : "empty");
print("allowedExtraOptionProductIds:", summary.extras);
print("setContentByLocale:", summary.hasSetContent ? JSON.stringify(doc.setContentByLocale, null, 2) : "empty");
print("DONE inspect-shop-product");
