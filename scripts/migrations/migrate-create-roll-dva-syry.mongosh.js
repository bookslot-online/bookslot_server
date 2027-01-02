/**
 * CREATE: Roll Dva sýry
 * Source: https://praha.sushiboss.cz/roll-dva-syry-p2287c18c77/
 * Target: NEW shop_products._id = "roll_dvaSyry"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-dva-syry.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_dvaSyry";
/** Slot 45 = after roll_vulkanLosos @ 44, before fishDogs. */
const SORT_SLOT = 45;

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
    "Rýže, nori, smetanový sýr, čedar, okurka, sezam, omáčka unagi\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, чедер, огірок, кунжут, соус unagi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, cheddar, cucumber, sesame, unagi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Cheddar, Gurke, Sesam, Unagi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, cheddar, concombre, sésame, sauce unagi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, cheddar, pepino, sésamo, salsa unagi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, cheddar, pepino, gergelim, molho unagi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Два сири",
    cs: "Roll Dva sýry",
    en: "Two cheese roll",
    de: "Zwei-Käse-Rolle",
    fr: "Maki deux fromages",
    es: "Roll de dos quesos",
    "pt-BR": "Roll de dois queijos",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 274,
  priceCents: NumberLong("15900"),
  imagePath: "/images/products/rolls/roll_dva_syry.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_vulkanLosos @ 44)");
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
print("DONE migrate-create-roll-dva-syry");
