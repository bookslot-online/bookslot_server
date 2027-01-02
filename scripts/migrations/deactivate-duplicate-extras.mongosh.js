/**
 * Legacy policy: standalone doplňky catalog SKUs (sortOrder < 1000) are listed on /shop/extras.
 * Product-page option SKUs (extra_wasabi1, extra_pickledGinger1, …) stay active at sortOrder ≥ 1000.
 *
 * Do NOT deactivate either set — ShopCatalogService filters extras category by sortOrder.
 *
 * Usage (only if re-enabling wrongly deactivated bulk SKUs):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/deactivate-duplicate-extras.mongosh.js
 */
const col = db.getCollection("shop_products");

const deactivateIds = [
  "extra_wasabi10g",
  "extra_pickledGinger",
  "extra_soySauce40ml",
  "extra_unagiSauce20g",
];

for (const id of deactivateIds) {
  const r = col.updateOne({ _id: id }, { $set: { active: false } });
  print(id, "matched=", r.matchedCount, "modified=", r.modifiedCount);
}

print("DONE deactivate-duplicate-extras");
