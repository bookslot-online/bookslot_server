/**
 * CREATE: Rolka Pečená sopka s tuňákem
 * Source: https://praha.sushiboss.cz/rolka-pecena-sopka-s-tunakem-p2631c18c25/
 * Target: NEW shop_products._id = "roll_pecenaSopkaTuna"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-pecena-sopka-tuna.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_pecenaSopkaTuna";
/** Slot 36 = after roll_philadelphiaTuna @ 35, before fishDogs. */
const SORT_SLOT = 36;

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
    "Rýže, nori, smetanový sýr, okurka, tuňák, masago kaviár, ayashi omáčka\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, огірок, тунець, ікра масago, соус ayashi\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, cucumber, tuna, masago caviar, ayashi sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Gurke, Thunfisch, Masago-Kaviar, Ayashi-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, concombre, thon, caviar masago, sauce ayashi\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, pepino, atún, caviar masago, salsa ayashi\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, pepino, atum, caviar masago, molho ayashi\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Ролка Pečená sopka з тунцем",
    cs: "Rolka Pečená sopka s tuňákem",
    en: "Baked volcano roll with tuna",
    de: "Gebackene Sopka-Rolle mit Thunfisch",
    fr: "Rolka Pečená sopka au thon",
    es: "Rolka Pečená sopka con atún",
    "pt-BR": "Rolka Pečená sopka com atum",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 280,
  priceCents: NumberLong("24900"),
  imagePath: "/images/products/rolls/roll_pecena_sopka_s_tunakem.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_philadelphiaTuna @ 35)");
print("On apply: shift catalog sortOrder +1 from slot", SORT_SLOT, "(excl. extras)");
print("newProduct: false (not Novinka — user policy for new imports)");
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");

if (!dryRun) {
  const shift = col.updateMany(
    { category: { $ne: "extras" }, sortOrder: { $gte: SORT_SLOT } },
    { $inc: { sortOrder: 1 } }
  );
  print("Shifted sortOrder +1 from slot", SORT_SLOT, "matched=", shift.matchedCount);
}

applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-roll-pecena-sopka-tuna");
