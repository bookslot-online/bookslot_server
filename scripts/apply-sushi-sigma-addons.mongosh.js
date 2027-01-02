/**
 * Upsert extras from sushi-sigma-addons.seed.json.
 * Preferred: start Spring Boot with profile=dev (ShopCatalogSeedRunner + set-content-map.json).
 * This file no longer writes setContentByLocale.
 */
const fs = require("fs");
const path = require("path");

const seedPath = path.join(__dirname, "sushi-sigma-addons.seed.json");
const seed = JSON.parse(fs.readFileSync(seedPath, "utf8"));
const col = db.getCollection(seed.collection || "shop_products");

for (const op of seed.operations || []) {
  if (op.type === "updateOne") {
    const r = col.updateOne(op.filter, op.update);
    print("updateOne", JSON.stringify(op.filter), "matched=", r.matchedCount, "modified=", r.modifiedCount);
  } else if (op.type === "insertMany") {
    let inserted = 0;
    let upserted = 0;
    for (const doc of op.documents || []) {
      const r = col.updateOne({ _id: doc._id }, { $set: doc }, { upsert: true });
      if (r.matchedCount > 0) upserted++;
      if (r.upsertedCount > 0) inserted++;
    }
    print("insertMany-as-upsert", "inserted=", inserted, "updated=", upserted);
  } else {
    print("skip unknown op", JSON.stringify(op.type));
  }
}

print("DONE sushi-sigma-addons");

