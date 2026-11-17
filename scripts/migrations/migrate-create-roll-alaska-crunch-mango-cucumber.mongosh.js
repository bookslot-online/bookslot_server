/**
 * CREATE: Roll Alaska crunch s mangem a okurkou
 * Source: https://praha.sushiboss.cz/roll-alaska-crunch-s-mangem-a-okurkou-p2506c18c77/
 * Target: NEW shop_products._id = "roll_alaskaCrunchMangoCucumber"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-alaska-crunch-mango-cucumber.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_alaskaCrunchMangoCucumber";
/** Slot 21 = after roll_aljasky @ 20, before fishDogs. */
const SORT_SLOT = 21;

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
    "Rýže, nori, okurka, krémový sýr, vařená tygří kreveta, mango, tuňákové hobliny, omáčka spicy\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, огірок, вершковий сир, варена тигрова креветка, манго, стружка тунця, гострий соус\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cucumber, cream cheese, cooked tiger shrimp, mango, tuna flakes, spicy sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Gurke, Frischkäse, gekochte Tigergarnele, Mango, Thunflocken, scharfe Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, concombre, fromage à la crème, crevette tigrée cuite, mangue, copeaux de thon, sauce épicée\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, pepino, queso crema, gamba tigre cocida, mango, copos de atún, salsa picante\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, pepino, cream cheese, camarão-tigre cozido, manga, flocos de atum, molho picante\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Alaska crunch з манго та огірком",
    cs: "Roll Alaska crunch s mangem a okurkou",
    en: "Alaska crunch roll with mango and cucumber",
    de: "Alaska-Crunch-Rolle mit Mango und Gurke",
    fr: "Maki Alaska crunch mangue et concombre",
    es: "Roll Alaska crunch con mango y pepino",
    "pt-BR": "Roll Alaska crunch com manga e pepino",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 284,
  priceCents: NumberLong("22900"),
  imagePath: "/images/products/rolls/roll_alaska_crunch_mango_cucumber.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_aljasky @ 20)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: true (Novinka ✅)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-alaska-crunch-mango-cucumber");
