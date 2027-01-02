/**
 * CREATE: Krémová roláda Teriyaki
 * Source: https://praha.sushiboss.cz/kremova-rolada-teriyaki-p2449c18c197/
 * Target: NEW shop_products._id = "roll_kremovaRoladaTeriyaki"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-kremova-rolada-teriyaki.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_kremovaRoladaTeriyaki";
/** Slot 46 = after roll_dvaSyry @ 45, before fishDogs. */
const SORT_SLOT = 46;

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
    "Rýže, nori, smažený losos (teriyaki), smetanový sýr, okurka, omáčka z koření\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, смажений лосось (teriyaki), вершковий сир, огірок, соус зі спецій\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, fried salmon (teriyaki), cream cheese, cucumber, spiced sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, gebratener Lachs (Teriyaki), Frischkäse, Gurke, Gewürzsauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, saumon frit (teriyaki), fromage à la crème, concombre, sauce aux épices\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, salmón frito (teriyaki), queso crema, pepino, salsa especiada\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, salmão frito (teriyaki), cream cheese, pepino, molho temperado\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Krémová roláda Teriyaki",
    cs: "Krémová roláda Teriyaki",
    en: "Creamy teriyaki roll",
    de: "Cremige Teriyaki-Roláda",
    fr: "Maki Teriyaki crémeux",
    es: "Roll Teriyaki cremoso",
    "pt-BR": "Roll Teriyaki cremoso",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 241,
  priceCents: NumberLong("13900"),
  imagePath: "/images/products/rolls/roll_kremova_rolada_teriyaki.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_dvaSyry @ 45)");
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
print("DONE migrate-create-roll-kremova-rolada-teriyaki");
