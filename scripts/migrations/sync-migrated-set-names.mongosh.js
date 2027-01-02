/**
 * Sync names for migrated sets from shop-product-names.json into Mongo.
 * Usage: mongosh "<uri>/sushiboss" scripts/migrations/sync-migrated-set-names.mongosh.js
 */
const fs = require("fs");
const path = require("path");

function migrationsDir() {
  const candidates = [
    path.join(process.cwd(), "src/main/resources"),
    path.join(process.cwd(), "sushiboss_server/src/main/resources"),
  ];
  for (const dir of candidates) {
    const file = path.join(dir, "shop-product-names.json");
    if (fs.existsSync(file)) return file;
  }
  throw new Error("shop-product-names.json not found");
}

const canonical = JSON.parse(fs.readFileSync(migrationsDir(), "utf8"));
const ids = [
  "set_ahojLetoDarek",
  "set_summerBox15kgRollZdarma",
  "set_cervna13kg",
  "set_velkaParta2kg",
  "set_chillVibe1kg",
  "set_zapecenyBeachBox12kg",
  "set_sushiRybiLiga",
  "set_sushiBoxMagic",
  "set_lotsOfFish11kg",
  "set_filaVTrendu15kg",
  "set_proVsedniDen13kg",
  "set_philaBoomBox",
  "set_sushiBoxPro2",
  "set_lava12kg",
  "set_teplaVecere14kg",
  "set_morskaDobrodruzstvi",
  "set_hotFila",
  "set_hotRollParty13kg",
  "set_bossParty2kg",
  "set_doubleFish",
  "set_sushiSigma",
  "set_sushiSada1kgProRelaxaci",
  "set_pecenaTrojka",
  "set_proPar",
  "set_sushiPraha15kg",
  "set_fishFila1kg",
  "set_myQueen16kg",
  "set_philadelphia",
  "set_rodinnyCas19kg",
  "set_horkyHot",
  "set_horkySet",
  "set_bombastickyVecer21kg",
  "set_makiPaki",
  "set_philadelphia5050",
  "set_polibMe",
  "set_sushi2kgHappiness",
  "set_slavnostni2kg",
  "set_philadelphiaMini",
  "set_rande",
];

const col = db.getCollection("shop_products");
for (const id of ids) {
  const names = canonical[id];
  if (!names) {
    print("SKIP missing canonical names:", id);
    continue;
  }
  const r = col.updateOne({ _id: id }, { $set: { names } });
  print(id, "matched", r.matchedCount, "uk=", names.uk);
}
print("DONE sync-migrated-set-names");
