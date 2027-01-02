/**
 * CREATE: Roll v okurce se smaženým lososem a mangem
 * Source: https://praha.sushiboss.cz/roll-v-okurce-se-smazenym-lososem-a-mangem-p2447c18c77/
 * Target: NEW shop_products._id = "roll_cucumberFriedSalmonMango"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-cucumber-fried-salmon-mango.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_cucumberFriedSalmonMango";
/** Slot 28 = after roll_tunaTempura @ 27, before fishDogs. */
const SORT_SLOT = 28;

const dryRun = process.env.APPLY !== "1";

const ROLL_LEGACY_EXTRAS = [
  "extra_sushiSet",
  "extra_sushiSetSidesCombo",
  "extra_holders",
  "extra_wasabi1",
  "extra_pickledGinger1",
  "extra_soySauce1",
  "extra_unagiSauce20gPlus",
  "extra_salmon20g",
  "extra_salmonTeriyaki20g",
  "extra_tuna20g",
  "extra_eel20g",
  "extra_shrimp20g",
  "extra_avocado20g",
  "extra_creamCheese20g",
  "extra_packaging",
];

const detailTextByLocale = {
  cs:
    "Rýže, nori, krémový sýr, smažený losos (teriyaki), okurka, mango, omáčka unagi\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, смажений лосось (teriyaki), огірок, манго, соус unagi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, fried salmon (teriyaki), cucumber, mango, unagi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, gebratener Lachs (Teriyaki), Gurke, Mango, Unagi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, saumon frit (teriyaki), concombre, mangue, sauce unagi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, salmón frito (teriyaki), pepino, mango, salsa unagi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, salmão frito (teriyaki), pepino, manga, molho unagi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол в огірку зі смаженим лососем та манго",
    cs: "Roll v okurce se smaženým lososem a mangem",
    en: "Cucumber roll with fried salmon and mango",
    de: "Gurken-Rolle mit gebratenem Lachs und Mango",
    fr: "Maki en concombre au saumon frit et mangue",
    es: "Roll en pepino con salmón frito y mango",
    "pt-BR": "Roll em pepino com salmão frito e manga",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 272,
  priceCents: NumberLong("15900"),
  imagePath: "/images/products/rolls/roll_v_okurce_se_smazenym_lososem_a_mangem.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_tunaTempura @ 27)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: true (Novinka — all rolls policy)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-cucumber-fried-salmon-mango");
