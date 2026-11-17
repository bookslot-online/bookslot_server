/**
 * Set newProduct: true on all active rolls in catalog.
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-rolls-all-novinka.mongosh.js
 */
const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const toUpdate = col
  .find({
    category: "rolls",
    active: true,
    $or: [{ newProduct: { $ne: true } }, { newProduct: { $exists: false } }],
  })
  .toArray()
  .map((r) => r._id);

print("=== Active rolls → newProduct: true ===");
print("Need update:", toUpdate.length);
toUpdate.forEach((id) => print(" -", id));

if (dryRun) {
  print("DRY RUN — set APPLY=1 to apply.");
} else {
  const result = col.updateMany({ category: "rolls", active: true }, { $set: { newProduct: true } });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-rolls-all-novinka");
