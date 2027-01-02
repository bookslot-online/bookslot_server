/**
 * Fix legacy set rows: placeholder weightGrams (20) and wrong included kinds (all CHOPSTICKS).
 *
 * Apply:
 *   mongosh "<uri>/sushiboss" scripts/migrations/fix-set-weight-and-included.mongosh.js
 */
const col = db.getCollection("shop_products");

const CANONICAL_SET_WEIGHTS = {
  set_ahojLetoDarek: 1216,
  set_summerBox15kgRollZdarma: 1514,
  set_cervna13kg: 1275,
  set_chillVibe1kg: 984,
  set_zapecenyBeachBox12kg: 1250,
  set_sushiRybiLiga: 1121,
  set_sushiBoxMagic: 857,
  set_lotsOfFish11kg: 1069,
  set_filaVTrendu15kg: 1488,
  set_proVsedniDen13kg: 1318,
  set_philaBoomBox: 1007,
  set_sushiBoxPro2: 839,
  set_lava12kg: 1212,
  set_teplaVecere14kg: 1307,
  set_morskaDobrodruzstvi: 1292,
  set_hotFila: 1985,
  set_bossParty2kg: 1850,
  set_doubleFish: 966,
  set_sushiSigma: 1311,
  set_velkaParta2kg: 1957,
  set_sushiSada1kgProRelaxaci: 991,
  set_pecenaTrojka: 788,
  set_proPar: 801,
  set_sushiPraha15kg: 1508,
  set_fishFila1kg: 1006,
  set_myQueen16kg: 1607,
  set_philadelphia: 1368,
  set_rodinnyCas19kg: 1919,
  set_horkyHot: 773,
  set_horkySet: 733,
  set_bombastickyVecer21kg: 2086,
  set_makiPaki: 450,
  set_philadelphia5050: 779,
  set_polibMe: 989,
  set_sushi2kgHappiness: 1994,
  set_slavnostni2kg: 2038,
  set_philadelphiaMini: 721,
  set_rande: 517,
  set_hotRollParty13kg: 1357,
  set_pohodicka1kgDarek: 1000,
  set_pekelny: 900,
  set_slunecniPhiladelphia13kg: 1300,
  set_dovolena: 1200,
  set_cervencovyLinaRolkaLosos: 1100,
};

const INCLUDED_KINDS = ["CHOPSTICKS", "SIDES", "ROLLS"];

function parseWeightFromName(name) {
  if (!name) return null;
  const kg = name.match(/(\d+[,.]?\d*)\s*(kg|кг)\b/i);
  if (kg) return Math.round(parseFloat(kg[1].replace(",", ".")) * 1000);
  return null;
}

function resolveWeight(doc) {
  const canonical = CANONICAL_SET_WEIGHTS[doc._id];
  if (canonical) return canonical;
  const fromName =
    parseWeightFromName(doc.names?.uk) ||
    parseWeightFromName(doc.names?.cs) ||
    parseWeightFromName(doc.names?.en);
  if (fromName) return fromName;
  if (doc.weightGrams != null && doc.weightGrams > 20) return doc.weightGrams;
  return null;
}

function fixIncluded(included) {
  if (!included?.length) return included;
  const allChopsticks = included.every((line) => line.kind === "CHOPSTICKS");
  if (!allChopsticks || included.length < 2) return included;
  return included.map((line, index) => ({
    ...line,
    kind: INCLUDED_KINDS[Math.min(index, INCLUDED_KINDS.length - 1)],
  }));
}

let weightFixed = 0;
let includedFixed = 0;

col.find({ category: "sets" }).forEach((doc) => {
  const patch = {};
  const nextWeight = resolveWeight(doc);
  if (nextWeight != null && doc.weightGrams !== nextWeight) {
    patch.weightGrams = nextWeight;
    weightFixed++;
  }

  const locales = doc.setContentByLocale;
  if (locales && typeof locales === "object") {
    let localeChanged = false;
    const nextLocales = {};
    for (const [locale, content] of Object.entries(locales)) {
      if (!content?.included?.length) {
        nextLocales[locale] = content;
        continue;
      }
      const fixed = fixIncluded(content.included);
      if (JSON.stringify(fixed) !== JSON.stringify(content.included)) {
        localeChanged = true;
        nextLocales[locale] = { ...content, included: fixed };
      } else {
        nextLocales[locale] = content;
      }
    }
    if (localeChanged) {
      patch.setContentByLocale = nextLocales;
      includedFixed++;
    }
  }

  if (Object.keys(patch).length > 0) {
    col.updateOne({ _id: doc._id }, { $set: patch });
    print("fixed", doc._id, JSON.stringify(patch.weightGrams ?? ""), patch.setContentByLocale ? "included" : "");
  }
});

print("DONE — weight rows:", weightFixed, "| included locales:", includedFixed);
