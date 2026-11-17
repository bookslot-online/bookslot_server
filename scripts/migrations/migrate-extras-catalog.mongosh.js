/**
 * Doplňky catalog: legacy prices + sortOrder from https://praha.sushiboss.cz/doplnky-c198/
 * Standalone SKUs only (sortOrder 34–39). Option SKUs stay at sortOrder ≥ 1000 for product pages.
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-extras-catalog.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

/** Legacy doplňky category order and prices (Kč → haléř). */
const CATALOG_EXTRAS = [
  { _id: "extra_unagiSauce20g", sortOrder: 34, priceCents: 4000, weightGrams: 20 },
  { _id: "extra_sushiSet", sortOrder: 35, priceCents: 2500, weightGrams: null },
  { _id: "extra_chopsticks", sortOrder: 36, priceCents: 500, weightGrams: null },
  { _id: "extra_pickledGinger", sortOrder: 37, priceCents: 2900, weightGrams: 15 },
  { _id: "extra_wasabi10g", sortOrder: 38, priceCents: 400, weightGrams: 10 },
  { _id: "extra_soySauce40ml", sortOrder: 39, priceCents: 2400, weightGrams: 40 },
];

print("=== PREFLIGHT: doplňky catalog (6 standalone SKUs) ===");
print("Option duplicates (wasabi1, pickledGinger1, …) stay active at sortOrder ≥ 1000 for product pages.");
print("");

let applied = 0;
for (const row of CATALOG_EXTRAS) {
  const current = col.findOne({ _id: row._id });
  if (!current) {
    print("ERROR: not found:", row._id);
    quit(1);
  }
  const patch = {
    sortOrder: row.sortOrder,
    priceCents: NumberLong(String(row.priceCents)),
    weightGrams: row.weightGrams,
    active: true,
    newProduct: false,
  };
  print("---", row._id, "---");
  print("price:", current.priceCents, "→", patch.priceCents, "| sortOrder:", current.sortOrder, "→", patch.sortOrder);
  printPreflightReport(row._id, current, patch);

  if (!dryRun) {
    const result = col.updateOne({ _id: row._id }, { $set: patch, $unset: { compareAtCents: "" } });
    print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
    applied++;
  }
}

if (dryRun) {
  print("");
  print("DRY RUN — set APPLY=1 to update Mongo.");
} else {
  print("");
  print("DONE — updated", applied, "catalog extras.");
}
