/**
 * DEACTIVATE: Roll Philadelphia (179 Kč) — removed from catalog per user request.
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-deactivate-roll-philadelphia.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_philadelphia";
const dryRun = process.env.APPLY !== "1";

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: product not found:", productId);
  quit(1);
}

print("=== DEACTIVATE:", productId, "===");
print("Current: active=", current.active, "priceCents=", current.priceCents, "sortOrder=", current.sortOrder);

if (dryRun) {
  print("Would set active: false (DRY RUN — set APPLY=1 to apply).");
} else {
  const result = col.updateOne({ _id: productId }, { $set: { active: false } });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-deactivate-roll-philadelphia");
