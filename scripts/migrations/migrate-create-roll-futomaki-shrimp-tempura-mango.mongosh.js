/**
 * CREATE: Roll Futomaki s krevetou v tempuře a mangem
 * Source: https://praha.sushiboss.cz/roll-futomaki-s-krevetou-v-tempure-a-mangem-p2510c18c197/
 * Target: NEW shop_products._id = "roll_futomakiShrimpTempuraMango"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-futomaki-shrimp-tempura-mango.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_futomakiShrimpTempuraMango";
/** Slot 25 = after roll_futomakiTuna @ 24, before fishDogs. */
const SORT_SLOT = 25;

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
    "Rýže, nori, krémový sýr, mango, vařená tygří kreveta, těstíčko, panko strouhanka, omáčka spicy\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, манго, варена тигрова креветка, тісто, панко, гострий соус\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, mango, cooked tiger shrimp, batter, panko breadcrumbs, spicy sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Mango, gekochte Tigergarnelen, Teig, Panko-Paniermehl, scharfe Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, mangue, crevette tigrée cuite, pâte, chapelure panko, sauce épicée\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, mango, gamba tigre cocida, masa, pan rallado panko, salsa picante\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, manga, camarão tigre cozido, massa, farinha panko, molho picante\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Futomaki з креветкою в темпурі та манго",
    cs: "Roll Futomaki s krevetou v tempuře a mangem",
    en: "Futomaki roll with tempura shrimp and mango",
    de: "Futomaki-Rolle mit Tempura-Garnelen und Mango",
    fr: "Maki futomaki aux crevettes tempura et mangue",
    es: "Roll futomaki con gamba en tempura y mango",
    "pt-BR": "Roll futomaki com camarão em tempura e manga",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 261,
  priceCents: NumberLong("16900"),
  imagePath: "/images/products/rolls/roll_futomaki_s_krevetou_v_tempure_a_mangem.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_futomakiTuna @ 24)");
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
print("DONE migrate-create-roll-futomaki-shrimp-tempura-mango");
