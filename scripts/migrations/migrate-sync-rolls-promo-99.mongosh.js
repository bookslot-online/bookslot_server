/**
 * Sync Prague legacy «Роллы за 99 Kč» (/rolly-za-99-kc-c207/) — filter tags + listing prices.
 * Source: scripts/praha-rolls-scrape-cache.json (2026-03).
 */
const entries = [
  { id: "roll_teriyakiAssorti", priceCents: 19900, weightGrams: 240 },
  { id: "roll_filaMasagoTeriyaki", priceCents: 14900, weightGrams: 237 },
  { id: "roll_hotRolopad", priceCents: 18900, weightGrams: 303 },
  { id: "roll_californiaCucumberSalmon", priceCents: 17900, weightGrams: 263 },
  { id: "roll_mangoTeriyaki", priceCents: 14900, weightGrams: 232 },
  { id: "roll_teriyakiTamagoKrab", priceCents: 14900, weightGrams: 247 },
  { id: "roll_filadrama", priceCents: 14900, weightGrams: 252 },
  { id: "roll_lazyFishDuo", priceCents: 17900, weightGrams: 252 },
  { id: "roll_lazyLosos", priceCents: 19900, weightGrams: 280 },
  { id: "roll_lazyTeriyaki", priceCents: 19900, weightGrams: 250 },
  { id: "roll_teriyakiMangoTempura", priceCents: 15900, weightGrams: 230 },
];

const TAG = "rolls_promo_99";

for (const row of entries) {
  const doc = db.shop_products.findOne({ _id: row.id });
  if (!doc) {
    print(`SKIP missing ${row.id}`);
    continue;
  }
  const tags = Array.isArray(doc.filterCategories) ? [...doc.filterCategories] : [];
  if (!tags.includes(TAG)) {
    tags.push(TAG);
  }
  const res = db.shop_products.updateOne(
    { _id: row.id },
  {
    $set: {
      filterCategories: tags,
      priceCents: NumberLong(String(row.priceCents)),
      weightGrams: row.weightGrams,
      newProduct: true,
      active: true,
    },
  }
  );
  print(`${row.id}: matched=${res.matchedCount} modified=${res.modifiedCount} price=${row.priceCents}`);
}
