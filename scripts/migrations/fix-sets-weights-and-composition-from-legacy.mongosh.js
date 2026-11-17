/**
 * Align set weights + compositionLines with praha.sushiboss.cz legacy catalog.
 *
 * Apply:
 *   APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/fix-sets-weights-and-composition-from-legacy.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const patches = {
  set_pohodicka1kgDarek: {
    weightGrams: 1157,
    compositionLines: [
      "Roll Losos Yaki",
      "Roll Philadelphia 4 ks",
      "Roll Philadelphia s tuňákem 4 ks",
      "Roll Dva sýry Tamago s citronem",
      "Roll California s oranžovým kaviárem Masago",
      "Dárek: Mini roll Letní",
    ],
  },
  set_summerBox15kgRollZdarma: {
    compositionLines: [
      "Roll Philadelphia Masago Teriyaki",
      "Roll Mix Chicken",
      "Roll Líný tuňák 4 ks",
      "Roll California v sezamu",
      "Roll Philadelphia 4 ks",
      "Roll Líné kuře 4 ks",
      "Roll Philadelphia v černém sezamu 4 ks",
      "Roll zdarma + Roll Líný losos",
    ],
  },
  set_pekelny: {
    weightGrams: 1061,
    compositionLines: [
      "Roll Zapečený krabík",
      "Roll Hot Ayashi",
      "Roll Líná Tempura",
      "Roll Losos Yaki",
    ],
  },
  set_chillVibe1kg: {
    compositionLines: [
      "Roll s kuřecím masem Lazy Chicken",
      "California Roll v červeném masagu",
      "California Roll v sezamu",
      "Philadelphia Roll s masagem a teriyaki omáčkou",
    ],
  },
  set_slunecniPhiladelphia13kg: {
    weightGrams: 1354,
  },
  set_dovolena: {
    weightGrams: 963,
  },
  set_cervencovyLinaRolkaLosos: {
    weightGrams: 1220,
    compositionLines: [
      "Kuře Futomaki",
      "Rozmanité Teriyaki Roll",
      "Philadelphia Roll (smíšený sezam)",
      "Kalifornská roláda s tuňákem",
      "Dárek zdarma: Líná rolka s lososem",
    ],
  },
  set_sushiBoxMagic: {
    compositionLines: [
      "Roll Philadelphia 4 ks",
      "Roll Královna",
      "Roll Philadelphia s tuňákem 4 ks",
      "Roll Alaska s krevetou 4 ks",
      "Roll Dva sýry 4 ks",
    ],
  },
  set_teplaVecere14kg: {
    compositionLines: [
      "Baked krab roll",
      "Hot Roll Ayashi",
      "Lazy Mango Mix roll",
      "Roll California v okurce s tuňákem",
    ],
  },
  set_filaVTrendu15kg: {
    compositionLines: [
      "roll s filetem z tuňáka královského",
      "roll s kuřecím masem mix",
      "roll s filetem z bonito",
      "roll kalifornská v masagu",
      "roll kalifornská tempura",
      "roll tamago tempura",
    ],
  },
  set_myQueen16kg: {
    compositionLines: [
      "roll Philadelphia classic 4 ks",
      "roll klasická Philadelphia v sezamu 4 ks",
      "roll mix kuře",
      "roll válet líný mix",
      "roll královna",
      "roll Kalifornská v masagu",
      "roll sopka bílá",
    ],
  },
  set_zapecenyBeachBox12kg: {
    compositionLines: [
      "Roll Philadelphia s tuňákem 4 ks",
      "Roll California v okurce s tuňákem",
      "Roll California v červeném masagu",
      "Roll Lazy Chicken 4 ks",
      "Zapečený Roll Krabík",
      "Roll Philadelphia 4 ks",
      "Roll Lazy Losos 4 ks",
    ],
  },
};

// Mafián gift label (legacy HTML splits gift section)
if (!dryRun) {
  col.updateOne(
    { _id: "set_mafian2MiniRollsZdarma" },
    {
      $set: {
        "setContentByLocale.cs.compositionLines": [
          "Roll Philadelphia s tuňákem – 4 ks",
          "Roll California v okurce s tuňákem",
          "Roll Mix Chicken",
          "Roll California v červeném masagu",
          "Roll Lazy Mango Mix",
          "Roll Philadelphia v černém sezamu Black – 4 ks",
          "Dárek:",
          "Mini roll s krabí tyčinkou",
          "Mini roll s okurkou",
        ],
      },
    }
  );
}

let updated = 0;
for (const [productId, patch] of Object.entries(patches)) {
  const existing = col.findOne({ _id: productId });
  if (!existing) {
    print("SKIP missing", productId);
    continue;
  }

  const setFields = {};
  if (patch.weightGrams != null) {
    setFields.weightGrams = patch.weightGrams;
  }
  if (patch.compositionLines) {
    setFields["setContentByLocale.cs.compositionLines"] = patch.compositionLines;
  }

  if (dryRun) {
    print("WOULD UPDATE", productId, JSON.stringify(setFields));
    continue;
  }

  col.updateOne({ _id: productId }, { $set: setFields });
  updated++;
}

print("DONE fix-sets-weights-and-composition-from-legacy updated=", updated, "dryRun=", dryRun);
