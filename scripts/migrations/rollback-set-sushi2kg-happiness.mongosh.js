/**
 * Rollback: remove wrongly applied Velká párta content from set_sushi2kgHappiness.
 * Restores empty setContentByLocale + no extras (matches original export).
 *
 * Usage:
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/rollback-set-sushi2kg-happiness.mongosh.js
 */
const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const current = col.findOne({ _id: "set_sushi2kgHappiness" });
if (!current) {
  print("ERROR: set_sushi2kgHappiness not found");
} else {
  print("Before:", JSON.stringify({
    hasSetContent: !!(current.setContentByLocale && Object.keys(current.setContentByLocale).length),
    extras: current.allowedExtraOptionProductIds ?? [],
  }));
  if (dryRun) {
    print("DRY RUN — would $unset setContentByLocale and set allowedExtraOptionProductIds=[]");
  } else {
    const r = col.updateOne(
      { _id: "set_sushi2kgHappiness" },
      { $set: { allowedExtraOptionProductIds: [] }, $unset: { setContentByLocale: "" } }
    );
    print("APPLIED matched=", r.matchedCount, "modified=", r.modifiedCount);
  }
}
print("DONE rollback-set-sushi2kg-happiness");
