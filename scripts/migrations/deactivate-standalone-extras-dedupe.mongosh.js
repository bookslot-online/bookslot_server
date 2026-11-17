/**
 * Disable standalone /shop/extras catalog SKUs and remove duplicate ids from product allow-lists.
 *
 * Usage:
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/deactivate-standalone-extras-dedupe.mongosh.js
 */
const col = db.getCollection("shop_products");

const standaloneCatalogIds = [
  "extra_unagiSauce20g",
  "extra_sushiSet",
  "extra_chopsticks",
  "extra_pickledGinger",
  "extra_wasabi10g",
  "extra_soySauce40ml",
  "extra_placeholder_1",
];

for (const id of standaloneCatalogIds) {
  const r = col.updateOne({ _id: id }, { $set: { active: false } });
  print(id, "deactivated | matched=", r.matchedCount, "modified=", r.modifiedCount);
}

const pullFromAllowLists = [
  "extra_sushiSet",
  "extra_wasabi10g",
  "extra_pickledGinger",
  "extra_soySauce40ml",
  "extra_unagiSauce20g",
  "extra_chopsticks",
];

for (const id of pullFromAllowLists) {
  const r = col.updateMany(
    { allowedExtraOptionProductIds: id },
    { $pull: { allowedExtraOptionProductIds: id } }
  );
  print("pulled", id, "from allow-lists | matched=", r.matchedCount, "modified=", r.modifiedCount);
}

print("DONE deactivate-standalone-extras-dedupe");
