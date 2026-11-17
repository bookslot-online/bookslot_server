/**
 * CREATE: Roll Kreveta Crunch Mix
 * Source: https://praha.sushiboss.cz/roll-kreveta-crunch-mix-p2663c18c77/
 * Target: NEW shop_products._id = "roll_krevetaCrunchMix"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-kreveta-crunch-mix.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_krevetaCrunchMix";
/** Slot 16 = after roll_hotSyrova @ 15, before fishDogs. */
const SORT_SLOT = 16;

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
    "Rýže, nori, omeleta tamago, okurka, krevety, tvrdý sýr, majonéza, omáčka unagi\n\nPřílohy: sójová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
  uk:
    "Рис, норі, омлет tamago, огірок, креветки, твердий сир, майонез, соус unagi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, tamago omelette, cucumber, shrimp, hard cheese, mayonnaise, unagi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Tamago-Omelett, Gurke, Garnelen, Hartkäse, Mayonnaise, Unagi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, omelette tamago, concombre, crevettes, fromage dur, mayonnaise, sauce unagi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, tortilla tamago, pepino, gambas, queso duro, mayonesa, salsa unagi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, omelete tamago, pepino, camarões, queijo duro, maionese, molho unagi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Kreveta Crunch Mix",
    cs: "Roll Kreveta Crunch Mix",
    en: "Shrimp Crunch Mix roll",
    de: "Garnele Crunch Mix Rolle",
    fr: "Maki Kreveta Crunch Mix",
    es: "Roll Kreveta Crunch Mix",
    "pt-BR": "Roll Kreveta Crunch Mix",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 274,
  priceCents: NumberLong("19900"),
  imagePath: "/images/products/rolls/roll_kreveta_crunch_mix.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_hotSyrova @ 15)");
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
print("DONE migrate-create-roll-kreveta-crunch-mix");
