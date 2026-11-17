/**
 * CREATE: Firemní Roll v tempuře
 * Source: https://praha.sushiboss.cz/firemni-roll-v-tempure-p158c18c86/
 * Target: NEW shop_products._id = "roll_firemniTempura"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-firemni-tempura.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_firemniTempura";
/** Slot 48 = after roll_californiaTempura @ 47, before fishDogs. */
const SORT_SLOT = 48;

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
    "Rýže, nori, filet z lososa, okurka, smetanový sýr, panko strouhanka, těstíčko, omáčka unagi\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, філе лосося, огірок, вершковий сир, панко, тісто, соус unagi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, salmon fillet, cucumber, cream cheese, panko breadcrumbs, batter, unagi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Lachsfilet, Gurke, Frischkäse, Panko-Paniermehl, Teig, Unagi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, filet de saumon, concombre, fromage à la crème, chapelure panko, pâte, sauce unagi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, filete de salmón, pepino, queso crema, pan rallado panko, masa, salsa unagi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, filé de salmão, pepino, cream cheese, farinha panko, massa, molho unagi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Firemní у tempuře",
    cs: "Firemní Roll v tempuře",
    en: "Firemní roll in tempura",
    de: "Firemní-Rolle in Tempura",
    fr: "Maki Firemní en tempura",
    es: "Roll Firemní en tempura",
    "pt-BR": "Roll Firemní em tempura",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 254,
  priceCents: NumberLong("17900"),
  imagePath: "/images/products/rolls/roll_firemni_v_tempure.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_californiaTempura @ 47)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: false");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-firemni-tempura");
