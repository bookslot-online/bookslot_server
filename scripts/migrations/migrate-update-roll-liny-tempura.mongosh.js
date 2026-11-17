/**
 * UPDATE: Líný tempura roll (existing seed roll_linyTempura)
 * Source: https://praha.sushiboss.cz/liny-tempura-roll-p2601c18c86/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-roll-liny-tempura.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "roll_linyTempura";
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
    "Rýže, nori, krabí mix, omeleta tamago, těstíčko, panko strouhanka, losos, tuňák, omáčka Kewpie\n\nPřílohy: sójová omáčka – 1 ks, zázvor – 1 ks, wasabi – 1 ks",
  uk:
    "Рис, норі, крабовий мікс, омлет tamago, тісто, panko панірування, лосось, тунець, соус Kewpie\n\nДодатково: соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
  en:
    "Rice, nori, crab mix, tamago omelette, batter, panko breadcrumbs, salmon, tuna, Kewpie sauce\n\nSides: soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
  de:
    "Reis, Nori, Krabbenmix, Tamago-Omelett, Teig, Panko-Paniermehl, Lachs, Thunfisch, Kewpie-Sauce\n\nBeilagen: Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
  fr:
    "Riz, nori, mélange de crabe, omelette tamago, pâte, chapelure panko, saumon, thon, sauce Kewpie\n\nAccompagnements: sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
  es:
    "Arroz, nori, mix de cangrejo, tortilla tamago, masa, pan rallado panko, salmón, atún, salsa Kewpie\n\nGuarniciones: salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
  "pt-BR":
    "Arroz, nori, mix de caranguejo, omelete tamago, massa, farinha panko, salmão, atum, molho Kewpie\n\nAcompanhamentos: shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
};

const patch = {
  names: {
    uk: "Рол Líný tempura",
    cs: "Líný tempura roll",
    en: "Liny tempura roll",
    de: "Liny-Tempura-Rolle",
    fr: "Maki tempura Liny",
    es: "Roll tempura Liny",
    "pt-BR": "Roll tempura Liny",
  },
  weightGrams: 230,
  priceCents: NumberLong("25900"),
  imagePath: "/images/products/rolls/liny_tempura_roll.jpg",
  active: true,
  newProduct: true,
  allowedExtraOptionProductIds: ROLL_LEGACY_EXTRAS,
  descriptions: detailTextByLocale,
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT UPDATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place)");
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Extras: legacy roll allow-list (", ROLL_LEGACY_EXTRAS.length, "items)");
print("newProduct: true (Novinka ✅)");

printPreflightReport(productId, current, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const result = col.updateOne(
    { _id: productId },
    { $set: patch, $unset: { compareAtCents: "", ingredients: "" } }
  );
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-update-roll-liny-tempura");
