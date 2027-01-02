/**
 * Apply a migration seed JSON to MongoDB shop_products.
 *
 * Usage:
 *   mongosh "<mongodb-uri>/sushiboss" scripts/apply-product-migration.mongosh.js -- \
 *     scripts/migrations/set-double-fish.seed.json
 *
 * The seed file is printed for review first; pass APPLY=1 to execute updates:
 *   APPLY=1 mongosh "<uri>/sushiboss" scripts/apply-product-migration.mongosh.js -- seed.json
 */
const fs = require("fs");
const path = require("path");

const seedArg = process.argv.find((arg) => arg.endsWith(".json"));
if (!seedArg) {
  print("Usage: mongosh <uri>/sushiboss apply-product-migration.mongosh.js -- <seed.json>");
  quit(1);
}

const seedPath = path.isAbsolute(seedArg) ? seedArg : path.join(process.cwd(), seedArg);
const seed = JSON.parse(fs.readFileSync(seedPath, "utf8"));
const col = db.getCollection(seed.collection || "shop_products");
const dryRun = process.env.APPLY !== "1";

print("Seed:", seed.description || seedPath);
print("Operations:", (seed.operations || []).length);
print(dryRun ? "DRY RUN (set APPLY=1 to write)" : "APPLYING updates");

for (const op of seed.operations || []) {
  const id = op.filter && op.filter._id;
  const fields = Object.keys((op.update && op.update.$set) || {});
  print("-", id, "fields:", fields.join(", ") || "(none)");

  if (dryRun) {
    continue;
  }

  if (op.type === "updateOne") {
    const r = col.updateOne(op.filter, op.update);
    print("  matched=", r.matchedCount, "modified=", r.modifiedCount);
  } else if (op.type === "insertMany") {
    let inserted = 0;
    let updated = 0;
    for (const doc of op.documents || []) {
      const r = col.updateOne({ _id: doc._id }, { $set: doc }, { upsert: true });
      if (r.matchedCount > 0) updated++;
      if (r.upsertedCount > 0) inserted++;
    }
    print("  insertMany-as-upsert inserted=", inserted, "updated=", updated);
  } else {
    print("  skip unknown op", JSON.stringify(op.type));
  }
}

print(dryRun ? "DONE (dry run)" : "DONE (applied)");
