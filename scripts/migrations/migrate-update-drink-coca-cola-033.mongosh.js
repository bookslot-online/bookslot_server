/**
 * MIGRATE (existing seed): Nápoj Coca-Cola 0,33 l
 * Source: https://praha.sushiboss.cz/napoje-c33/
 * Target: shop_products._id = "drink_cocaCola033"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-drink-coca-cola-033.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-drink-coca-cola-033.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "drink_cocaCola033";

const dryRun = process.env.APPLY !== "1";

const patch = {
  priceCents: NumberLong("4900"),
  active: true,
  newProduct: false,
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place)");
print("Current price:", current.priceCents, "→", patch.priceCents, "(49 Kč legacy)");
print("Names unchanged — already match legacy cs");

printPreflightReport(productId, current, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const result = col.updateOne({ _id: productId }, { $set: patch, $unset: { compareAtCents: "" } });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-update-drink-coca-cola-033");
