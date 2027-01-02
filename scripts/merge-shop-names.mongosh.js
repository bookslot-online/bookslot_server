/**
 * Run from repo root (adjust path if needed):
 *   mongosh "<mongodb+srv-uri>/sushiboss" scripts/merge-shop-names.mongosh.js
 * Uses fs + JSON from classpath resource — no credentials in this file.
 */
const fs = require("fs");
const path = require("path");
const jsonPath = path.join(__dirname, "..", "src", "main", "resources", "shop-product-names.json");
const data = JSON.parse(fs.readFileSync(jsonPath, "utf8"));
let matched = 0;
let missing = 0;
for (const [id, names] of Object.entries(data)) {
    const r = db.shop_products.updateOne({ _id: id }, { $set: { names: names } });
    if (r.matchedCount === 0) {
        missing++;
        print("NO_MATCH", id);
    } else {
        matched++;
    }
}
print("DONE matched=" + matched + " missing=" + missing + " jsonIds=" + Object.keys(data).length);
