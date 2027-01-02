/**
 * Backfill filterCategories + fullText on shop_products.
 * Run: mongosh "<uri>" --file scripts/migrations/sync-catalog-filters.mongosh.js
 *
 * Filter membership mirrors ShopCatalogFilterDefinitions.java (legacy praha.sushiboss.cz pages).
 */

const FILTER_BY_PRODUCT_ID = {
  set_pecenaTrojka: ["sets_0_5_kg", "sets_baked"],
  set_proPar: ["sets_0_5_kg"],
  set_horkyHot: ["sets_0_5_kg", "sets_baked"],
  set_horkySet: ["sets_0_5_kg"],
  set_makiPaki: ["sets_0_5_kg"],
  set_philadelphia5050: ["sets_0_5_kg"],
  set_philadelphiaMini: ["sets_0_5_kg"],
  set_rande: ["sets_0_5_kg"],
  set_sushiBoxMagic: ["sets_0_5_kg"],
  set_sushiBoxPro2: ["sets_0_5_kg"],

  set_doubleFish: ["sets_1_kg"],
  set_chillVibe1kg: ["sets_1_kg"],
  set_sushiSigma: ["sets_1_kg"],
  set_zapecenyBeachBox12kg: ["sets_1_kg", "sets_baked"],
  set_lotsOfFish11kg: ["sets_1_kg"],
  set_sushiPraha15kg: ["sets_1_kg", "sets_baked"],
  set_fishFila1kg: ["sets_1_kg"],
  set_polibMe: ["sets_1_kg"],
  set_dovolena: ["sets_1_kg"],
  set_pekelny: ["sets_1_kg", "sets_baked"],
  set_filaWow: ["sets_1_kg"],
  set_srpen12kgDarekRollZdarma: ["sets_1_kg"],

  set_summerBox15kgRollZdarma: ["sets_1_5_2_kg"],
  set_velkaParta2kg: ["sets_1_5_2_kg"],
  set_filaVTrendu15kg: ["sets_1_5_2_kg"],
  set_teplaVecere14kg: ["sets_1_5_2_kg", "sets_baked"],
  set_myQueen16kg: ["sets_1_5_2_kg"],
  set_philadelphia: ["sets_1_5_2_kg"],
  set_rodinnyCas19kg: ["sets_1_5_2_kg"],
  set_hotFila: ["sets_1_5_2_kg"],
  set_slavnostni2kg: ["sets_1_5_2_kg"],
  set_bossParty2kg: ["sets_1_5_2_kg"],
  set_hotRollParty13kg: ["sets_1_5_2_kg", "sets_baked"],
  set_slunecniPhiladelphia13kg: ["sets_1_5_2_kg"],
  set_gigantello25kg: ["sets_1_5_2_kg", "sets_baked"],
  set_vyhodnaNabidka2kg: ["sets_1_5_2_kg", "sets_baked"],

  roll_lazyMangoMix: ["rolls_philadelphia"],
  roll_alaskaShrimp: ["rolls_philadelphia"],
  roll_philadelphia: ["rolls_philadelphia"],
  roll_philadelphiaClassic: ["rolls_philadelphia"],
  roll_philadelphiaEel: ["rolls_philadelphia"],
  roll_philadelphiaTuna: ["rolls_philadelphia"],
  roll_krevetaCrunchMix: ["rolls_philadelphia"],
  roll_philadelphiaTunaClassic: ["rolls_philadelphia"],
  roll_philaSurimi: ["rolls_philadelphia"],
  roll_alaskaCrunchMangoCucumber: ["rolls_philadelphia"],
  roll_kralovna: ["rolls_philadelphia"],
  roll_lazyLosos: ["rolls_philadelphia"],
  roll_philadelphiaSesame: ["rolls_philadelphia"],
  roll_lazyTeriyaki: ["rolls_philadelphia"],
  roll_philadelphiaLux: ["rolls_philadelphia"],
  roll_vulkanWhite: ["rolls_philadelphia"],
  roll_avocadoFriedSalmon: ["rolls_philadelphia"],
  roll_filaCrunchMangoAvocado: ["rolls_philadelphia"],
  roll_vulkanLosos: ["rolls_philadelphia"],
  roll_avocadoShrimp: ["rolls_philadelphia"],
  roll_cucumberFriedSalmonMango: ["rolls_philadelphia"],
  roll_dvaSyry: ["rolls_philadelphia"],
  roll_philadelphiaTeriyaki: ["rolls_philadelphia"],
  roll_tunaTeriyakiLosos: ["rolls_philadelphia"],

  roll_letni: ["rolls_california"],
  roll_californiaMasago: ["rolls_california"],
  roll_aljasky: ["rolls_california"],
  roll_californiaSesame: ["rolls_california"],
  roll_dvaSyryChicken: ["rolls_california"],
  roll_teriyakiAssorti: ["rolls_california"],

  roll_bakedKrabRoll: ["rolls_baked"],
  roll_pecenaSopkaTuna: ["rolls_baked"],
  roll_hotAyashi: ["rolls_baked"],
  roll_hotItaliano: ["rolls_baked"],
  roll_hotSyrova: ["rolls_baked"],
  roll_pecenaPhiladelphiaShrimp: ["rolls_baked"],
  roll_pecenaPhiladelphiaShrimp229: ["rolls_baked"],
  roll_pecenyCheeseRoll: ["rolls_baked"],
  roll_pecenySmetanovyRoll: ["rolls_baked"],

  roll_linyTempura: ["rolls_tempura"],
  roll_tunaTempura: ["rolls_tempura"],
  roll_teriyakiTempura: ["rolls_tempura"],
  roll_californiaTempura: ["rolls_tempura"],
  roll_firemniTempura: ["rolls_tempura"],
  roll_bossTempura: ["rolls_tempura"],

  roll_miniFilo: ["rolls_maki"],
  roll_miniLetni: ["rolls_maki"],
  roll_miniAvocado: ["rolls_maki"],
  roll_miniCheese: ["rolls_maki"],
  roll_miniEel: ["rolls_maki"],
  roll_miniSalmon: ["rolls_maki"],
  roll_miniCucumber: ["rolls_maki"],
  roll_miniTuna: ["rolls_maki"],
  roll_miniTeriyaki: ["rolls_maki"],

  roll_futomakiSalmon: ["rolls_futomaki"],
  roll_futomakiTuna: ["rolls_futomaki"],
  roll_futomakiShrimpTempuraMango: ["rolls_futomaki"],
  roll_kremovaRoladaTeriyaki: ["rolls_futomaki"],
};

function mapValues(doc, field) {
  const m = doc[field];
  if (!m || typeof m !== "object") return [];
  return Object.values(m).filter((v) => typeof v === "string" && v.trim());
}

function buildFullText(doc, filterCategories) {
  const parts = [doc._id, doc._id.replace(/_/g, " ")];
  parts.push(...mapValues(doc, "names"));
  parts.push(...mapValues(doc, "descriptions"));
  parts.push(...mapValues(doc, "ingredients"));
  for (const tag of filterCategories) {
    parts.push(tag.replace(/_/g, " "));
  }
  return parts
    .join(" ")
    .toLowerCase()
    .replace(/\s+/g, " ")
    .trim();
}

const col = db.getCollection("shop_products");
let updated = 0;

col.find({}).forEach((doc) => {
  const filterCategories = FILTER_BY_PRODUCT_ID[doc._id] || [];
  const fullText = buildFullText(doc, filterCategories);
  col.updateOne(
    { _id: doc._id },
    { $set: { filterCategories, fullText } }
  );
  updated++;
});

print(`Synced filterCategories + fullText for ${updated} shop_products documents.`);
