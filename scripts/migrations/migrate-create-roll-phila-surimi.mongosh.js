/**
 * CREATE: Roll od Phila Surimy
 * Source: https://praha.sushiboss.cz/roll-od-phila-surimy-p2384c18c77/
 * Target: NEW shop_products._id = "roll_philaSurimi"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-phila-surimi.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_philaSurimi";
/** Slot 37 = after roll_pecenaSopkaTuna @ 36, before fishDogs. */
const SORT_SLOT = 37;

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
  cs: "Rýže, nori, losos, smetanový sýr, směs krabů",
  uk: "Рис, норі, лосось, вершковий сир, крабова суміш",
  en: "Rice, nori, salmon, cream cheese, crab mix",
  de: "Reis, Nori, Lachs, Frischkäse, Krabbensalat",
  fr: "Riz, nori, saumon, fromage à la crème, mélange de crabe",
  es: "Arroz, nori, salmón, queso crema, mezcla de cangrejo",
  "pt-BR": "Arroz, nori, salmão, cream cheese, mix de caranguejo",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол od Phila Surimy",
    cs: "Roll od Phila Surimy",
    en: "Phila Surimi roll",
    de: "Phila Surimi Rolle",
    fr: "Maki Phila Surimi",
    es: "Roll Phila Surimi",
    "pt-BR": "Roll Phila Surimi",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 251,
  priceCents: NumberLong("22900"),
  imagePath: "/images/products/rolls/roll_od_phila_surimy.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_pecenaSopkaTuna @ 36)");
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
print("DONE migrate-create-roll-phila-surimi");
