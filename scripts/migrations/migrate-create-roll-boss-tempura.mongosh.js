/**
 * CREATE: Roll Boss v tempuře
 * Source: https://praha.sushiboss.cz/roll-boss-v-tempure-p495c18c86/
 * Target: NEW shop_products._id = "roll_bossTempura"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-boss-tempura.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_bossTempura";
/** Slot 49 = after roll_firemniTempura @ 48, before fishDogs. */
const SORT_SLOT = 49;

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
    "Rýže, nori, úhoř, filet z lososa, smetanový sýr, avokádo, panko strouhanka, těstíčko, kaviár masago orange\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вугор, філе лосося, вершковий сир, авокадо, панко, тісто, ікра masago orange\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, eel, salmon fillet, cream cheese, avocado, panko breadcrumbs, batter, orange masago roe\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Aal, Lachsfilet, Frischkäse, Avocado, Panko-Paniermehl, Teig, orangefarbener Masago-Kaviar\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, anguille, filet de saumon, fromage à la crème, avocat, chapelure panko, pâte, masago orange\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, anguila, filete de salmón, queso crema, aguacate, pan rallado panko, masa, masago naranja\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, enguia, filé de salmão, cream cheese, abacate, farinha panko, massa, masago laranja\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Boss у tempuře",
    cs: "Roll Boss v tempuře",
    en: "Boss roll in tempura",
    de: "Boss-Rolle in Tempura",
    fr: "Maki Boss en tempura",
    es: "Roll Boss en tempura",
    "pt-BR": "Roll Boss em tempura",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 240,
  priceCents: NumberLong("26900"),
  imagePath: "/images/products/rolls/roll_boss_v_tempure.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_firemniTempura @ 48)");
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
print("DONE migrate-create-roll-boss-tempura");
