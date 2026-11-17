/**
 * Fix Czech diacritics on extra product display names.
 * Policy: keep existing SushiBoss wording, add háčky/čárky only (no legacy renames).
 *
 * Usage:
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-extras-cs-diacritics.mongosh.js
 */
const col = db.getCollection("shop_products");

const csNamesById = {
  extra_sushiSetSidesCombo: "Suprava příloh",
  extra_sushiSet: "Sada na sushi",
  extra_holders: "Držáky",
  extra_wasabi1: "Wasabi 1 ks",
  extra_pickledGinger1: "Nakládaný zázvor 1 ks",
  extra_soySauce1: "Sojová omáčka",
  extra_unagiSauce20gPlus: "Omáčka Unagi (20 g)",
  extra_salmon20g: "Losos (20 g)",
  extra_salmonTeriyaki20g: "Losos Teriyaki (20 g)",
  extra_tuna20g: "Tuňák (20 g)",
  extra_eel20g: "Úhoř (20 g)",
  extra_shrimp20g: "Kreveta (20 g)",
  extra_avocado20g: "Avokádo (20 g)",
  extra_creamCheese20g: "Smetanový sýr (20 g)",
  extra_packaging: "Balení",
  extra_chopsticks: "Hůlky na sushi",
  // Deactivated catalog duplicates — keep names correct if re-enabled later
  extra_wasabi10g: "Wasabi 10 g",
  extra_pickledGinger: "Nakládaný zázvor 15 g",
  extra_soySauce40ml: "Sojová omáčka 40 ml",
  extra_unagiSauce20g: "Omáčka Unagi 20 g",
};

for (const [id, csName] of Object.entries(csNamesById)) {
  const r = col.updateOne({ _id: id }, { $set: { "names.cs": csName } });
  print(id, "→", csName, "| matched=", r.matchedCount, "modified=", r.modifiedCount);
}

print("DONE migrate-extras-cs-diacritics");
