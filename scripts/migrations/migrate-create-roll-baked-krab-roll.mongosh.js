/**
 * CREATE: Baked krab roll
 * Source: https://praha.sushiboss.cz/baked-krab-roll-p2693c18c25/
 * Target: NEW shop_products._id = "roll_bakedKrabRoll"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-roll-baked-krab-roll.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-roll-baked-krab-roll.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_bakedKrabRoll";
const legacyUrl = "https://praha.sushiboss.cz/baked-krab-roll-p2693c18c25/";
/** Slot 1 = second in entire catalog (right after set_ahojLetoDarek @ 0). */
const SORT_SLOT = 1;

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
    "Rýže, nori, krabí mix, okurka, sýrový přeliv, unagi omáčka, oranžové masago kaviár\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, крабовий мікс, огірок, сирний соус, соус unagi, помаранчева ікра masago\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, crab mix, cucumber, cheese topping, unagi sauce, orange masago caviar\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Krabbenmix, Gurke, Käseüberzug, Unagi-Sauce, orangefarbener Masago-Kaviar\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, mélange de crabe, concombre, nappage fromage, sauce unagi, caviar masago orange\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, mix de cangrejo, pepino, cobertura de queso, salsa unagi, caviar masago naranja\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, mix de caranguejo, pepino, cobertura de queijo, molho unagi, caviar masago laranja\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Запечений рол з крабом",
    cs: "Baked krab roll",
    en: "Baked crab roll",
    de: "Gebackene Krabben-Rolle",
    fr: "Maki crabe cuit au four",
    es: "Roll cangrejo horneado",
    "pt-BR": "Roll caranguejo assado",
  },
  descriptions: detailTextByLocale,
  ingredients: {
    cs: "Rýže, nori, krabí mix, okurka, sýrový přeliv, unagi omáčka, oranžové masago kaviár",
    uk: "Рис, норі, крабовий мікс, огірок, сирний соус, соус unagi, помаранчева ікра masago",
    en: "Rice, nori, crab mix, cucumber, cheese topping, unagi sauce, orange masago caviar",
    de: "Reis, Nori, Krabbenmix, Gurke, Käseüberzug, Unagi-Sauce, orangefarbener Masago-Kaviar",
    fr: "Riz, nori, mélange de crabe, concombre, nappage fromage, sauce unagi, caviar masago orange",
    es: "Arroz, nori, mix de cangrejo, pepino, cobertura de queso, salsa unagi, caviar masago naranja",
    "pt-BR": "Arroz, nori, mix de caranguejo, pepino, cobertura de queijo, molho unagi, caviar masago laranja",
  },
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 285,
  priceCents: NumberLong("15900"),
  compareAtCents: null,
  imagePath: "/images/products/rolls/roll_baked_krab_roll.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  filterCategories: ["rolls_baked"],
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(second in entire catalog, after set_ahojLetoDarek @ 0)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: true (Novinka)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-baked-krab-roll");
