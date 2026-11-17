/**
 * MIGRATE (existing seed): all drinks — legacy prices from napoje-c33
 * Source: https://praha.sushiboss.cz/napoje-c33/
 * 0,33 l → 49 Kč | 0,5 l → 59 Kč
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-drinks-prices.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const DRINK_PRICES = {
  drink_cocaCola033: 4900,
  drink_cocaCola05: 5900,
  drink_cocaColaZero033: 4900,
  drink_cocaColaZero05: 5900,
  drink_fanta033: 4900,
  drink_fanta05: 5900,
  drink_sprite033: 4900,
  drink_sprite05: 5900,
};

print("=== PREFLIGHT MIGRATE: drinks (all) ===");

let applied = 0;
for (const [productId, priceCents] of Object.entries(DRINK_PRICES)) {
  const current = col.findOne({ _id: productId });
  if (!current) {
    print("ERROR: not found:", productId);
    quit(1);
  }
  const patch = {
    priceCents: NumberLong(String(priceCents)),
    active: true,
    newProduct: false,
  };
  print("");
  print("---", productId, "---");
  print("sortOrder:", current.sortOrder, "| price:", current.priceCents, "→", patch.priceCents);
  printPreflightReport(productId, current, patch);

  if (!dryRun) {
    const result = col.updateOne({ _id: productId }, { $set: patch, $unset: { compareAtCents: "" } });
    print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
    applied++;
  }
}

if (dryRun) {
  print("");
  print("DRY RUN — no writes (set APPLY=1 to update Mongo).");
} else {
  print("");
  print("DONE — applied", applied, "drink price updates.");
}
