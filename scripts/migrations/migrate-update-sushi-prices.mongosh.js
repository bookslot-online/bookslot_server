/**
 * Sushi nigiri prices from https://praha.sushiboss.cz/susi-c20/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-sushi-prices.mongosh.js
 */
const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const PRICES = {
  sushi_tuna: 5900,
  sushi_salmon: 6900,
  sushi_tigerShrimp: 6900,
};

print("=== MIGRATE: sushi prices (legacy susi-c20) ===");
for (const [id, priceCents] of Object.entries(PRICES)) {
  const current = col.findOne({ _id: id }, { priceCents: 1, names: 1 });
  if (!current) {
    print("ERROR: not found:", id);
    quit(1);
  }
  print(id, current.names?.cs, "|", Number(current.priceCents) / 100, "Kč →", priceCents / 100, "Kč");
  if (!dryRun) {
    const r = col.updateOne({ _id: id }, { $set: { priceCents: NumberLong(String(priceCents)) } });
    print("  APPLIED matched=", r.matchedCount, "modified=", r.modifiedCount);
  }
}

if (dryRun) {
  print("DRY RUN — set APPLY=1 to update Mongo.");
} else {
  print("DONE migrate-update-sushi-prices");
}
