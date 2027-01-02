/**
 * CREATE: Roll Vulkan losos
 * Source: https://praha.sushiboss.cz/roll-vulkan-losos-p2588c18c77/
 * Target: NEW shop_products._id = "roll_vulkanLosos"
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-roll-vulkan-losos.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_vulkanLosos";
/** Slot 44 = after roll_vulkanWhite @ 43, before fishDogs. */
const SORT_SLOT = 44;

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
    "Rýže, nori, krémový sýr, krabí mix, okurka, losos, masago kaviár, omáčka spicy, mix sezamu\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, вершковий сир, крабовий мікс, огірок, лосось, ікра масago, гострий соус, мікс кунжуту\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, cream cheese, crab mix, cucumber, salmon, masago caviar, spicy sauce, sesame mix\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Frischkäse, Krabbensalat, Gurke, Lachs, Masago-Kaviar, scharfe Sauce, Sesammix\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, fromage à la crème, mélange de crabe, concombre, saumon, caviar masago, sauce épicée, mélange de sésame\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, queso crema, mezcla de cangrejo, pepino, salmón, caviar masago, salsa picante, mezcla de sésamo\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, cream cheese, mix de caranguejo, pepino, salmão, caviar masago, molho picante, mix de gergelim\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const doc = {
  category: "rolls",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Рол Vulkan losos",
    cs: "Roll Vulkan losos",
    en: "Vulkan salmon roll",
    de: "Vulkan-Lachs-Rolle",
    fr: "Maki Vulkan losos",
    es: "Roll Vulkan losos",
    "pt-BR": "Roll Vulkan losos",
  },
  descriptions: detailTextByLocale,
  ingredients: {},
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  weightGrams: 260,
  priceCents: NumberLong("19900"),
  imagePath: "/images/products/rolls/roll_vulkan_losos.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
};

print("=== PREFLIGHT CREATE:", productId, "===");
print("sortOrder slot:", SORT_SLOT, "(after roll_vulkanWhite @ 43)");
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
print("DONE migrate-create-roll-vulkan-losos");
