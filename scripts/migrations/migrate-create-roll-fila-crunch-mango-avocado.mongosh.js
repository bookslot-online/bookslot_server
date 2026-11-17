/**
 * CREATE: Roll Fila crunch s mangem a avokádem
 * Source: https://praha.sushiboss.cz/roll-fila-crunch-s-mangem-a-avokadem-p2509c18c77/
 * Target: NEW shop_products._id = "roll_filaCrunchMangoAvocado"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-fila-crunch-mango-avocado.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_filaCrunchMangoAvocado";
/** Slot 26 = after roll_futomakiShrimpTempuraMango @ 25, before fishDogs. */
const SORT_SLOT = 26;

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
    "Rýže, nori, avokádo, mango, losos, krémový sýr, tuňákové hobliny, omáčka spicy\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, авокадо, манго, лосось, вершковий сир, тунцеві стружки, гострий соус\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, avocado, mango, salmon, cream cheese, tuna flakes, spicy sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Avocado, Mango, Lachs, Frischkäse, Thunflocken, scharfe Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, avocat, mangue, saumon, fromage à la crème, flocons de thon, sauce épicée\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, aguacate, mango, salmón, queso crema, copos de atún, salsa picante\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, abacate, manga, salmão, cream cheese, flocos de atum, molho picante\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Fila crunch з манго та авокадо",
    cs: "Roll Fila crunch s mangem a avokádem",
    en: "Fila crunch roll with mango and avocado",
    de: "Fila-Crunch-Rolle mit Mango und Avocado",
    fr: "Maki Fila crunch mangue et avocat",
    es: "Roll Fila crunch con mango y aguacate",
    "pt-BR": "Roll Fila crunch com manga e abacate",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 286,
  priceCents: NumberLong("18900"),
  imagePath: "/images/products/rolls/roll_fila_crunch_s_mangem_a_avokadem.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_futomakiShrimpTempuraMango @ 25)");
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
print("DONE migrate-create-roll-fila-crunch-mango-avocado");
