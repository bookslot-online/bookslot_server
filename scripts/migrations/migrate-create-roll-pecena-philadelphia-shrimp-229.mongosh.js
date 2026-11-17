/**
 * CREATE: Roll Pečená Philadelphia s krevetami (229 Kč / 262 g variant)
 * Source: https://praha.sushiboss.cz/roll-pecena-philadelphia-s-krevetami-p2632c18c25/
 * Note: distinct from roll_pecenaPhiladelphiaShrimp (169 Kč / 300 g, p2653).
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-pecena-philadelphia-shrimp-229.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_pecenaPhiladelphiaShrimp229";
/** Slot 18 = after roll_pecenaPhiladelphiaShrimp @ 17, before fishDogs. */
const SORT_SLOT = 18;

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
    uk: "Рол Pečená Philadelphia з креветками",
    cs: "Roll Pečená Philadelphia s krevetami",
    en: "Baked Philadelphia roll with shrimp",
    de: "Gebackene Philadelphia-Rolle mit Garnelen",
    fr: "Maki Philadelphia gratiné aux crevettes",
    es: "Roll Philadelphia horneado con gambas",
    "pt-BR": "Roll Philadelphia assado com camarão",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 262,
  priceCents: NumberLong("22900"),
  imagePath: "/images/products/rolls/roll_pecena_philadelphia_s_krevetami_229.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_pecenaPhiladelphiaShrimp @ 17)");
print("Variant: 229 Kč / 262 g (legacy p2632; 169 Kč variant is roll_pecenaPhiladelphiaShrimp)");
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
print("DONE migrate-create-roll-pecena-philadelphia-shrimp-229");
