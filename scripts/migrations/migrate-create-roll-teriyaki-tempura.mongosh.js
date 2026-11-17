/**
 * CREATE: Roll Teriyaki v tempuře
 * Source: https://praha.sushiboss.cz/roll-teriyaki-v-tempure-p2415c18c86/
 * Target: NEW shop_products._id = "roll_teriyakiTempura"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-teriyaki-tempura.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_teriyakiTempura";
/** Slot 29 = after roll_cucumberFriedSalmonMango @ 28, before fishDogs. */
const SORT_SLOT = 29;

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
    "Rýže, nori, smažený losos (teriyaki), krabí mix, krémový sýr, panko strouhanka, těstíčko\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, смажений лосось (teriyaki), крабовий мікс, вершковий сир, панко, тісто\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, fried salmon (teriyaki), crab mix, cream cheese, panko breadcrumbs, batter\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, gebratener Lachs (Teriyaki), Krabbenmix, Frischkäse, Panko-Paniermehl, Teig\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, saumon frit (teriyaki), mélange de crabe, fromage à la crème, chapelure panko, pâte\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, salmón frito (teriyaki), mix de cangrejo, queso crema, pan rallado panko, masa\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, salmão frito (teriyaki), mix de caranguejo, cream cheese, farinha panko, massa\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Teriyaki у темпурі",
    cs: "Roll Teriyaki v tempuře",
    en: "Teriyaki tempura roll",
    de: "Teriyaki-Tempura-Rolle",
    fr: "Maki teriyaki tempura",
    es: "Roll teriyaki en tempura",
    "pt-BR": "Roll teriyaki em tempura",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 260,
  priceCents: NumberLong("15900"),
  imagePath: "/images/products/rolls/roll_teriyaki_v_tempure.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_cucumberFriedSalmonMango @ 28)");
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
print("DONE migrate-create-roll-teriyaki-tempura");
