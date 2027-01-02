/**
 * MIGRATE (existing seed): Set Fish-dog
 * Source: https://praha.sushiboss.cz/set-fish-dog-p2355c81/
 * Target: shop_products._id = "fishDog_fishDogSet"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-fish-dog-set.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-fish-dog-set.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_fishDogSet";

const dryRun = process.env.APPLY !== "1";

const FISH_DOG_LEGACY_EXTRAS = [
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

const setContentByLocale = {
  cs: {
    compositionLines: [
      "fish-dog s lososem",
      "fish-dog s krevetou",
      "fish-dog s tuňákem",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
      },
      { kind: "ROLLS", detail: "3 ks" },
    ],
  },
  uk: {
    compositionLines: [
      "fish-dog з лососем",
      "fish-dog з креветкою",
      "fish-dog з тунцем",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
      },
      { kind: "ROLLS", detail: "3 шт" },
    ],
  },
  en: {
    compositionLines: [
      "fish-dog with salmon",
      "fish-dog with shrimp",
      "fish-dog with tuna",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
      },
      { kind: "ROLLS", detail: "3 pcs" },
    ],
  },
  de: {
    compositionLines: [
      "Fish-Dog mit Lachs",
      "Fish-Dog mit Garnelen",
      "Fish-Dog mit Thunfisch",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
      },
      { kind: "ROLLS", detail: "3 Stk" },
    ],
  },
  fr: {
    compositionLines: [
      "fish-dog au saumon",
      "fish-dog aux crevettes",
      "fish-dog au thon",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
      },
      { kind: "ROLLS", detail: "3 pcs" },
    ],
  },
  es: {
    compositionLines: [
      "fish-dog con salmon",
      "fish-dog con gamba",
      "fish-dog con atun",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
      },
      { kind: "ROLLS", detail: "3 uds" },
    ],
  },
  "pt-BR": {
    compositionLines: [
      "fish-dog com salmao",
      "fish-dog com camarao",
      "fish-dog com atum",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
      },
      { kind: "ROLLS", detail: "3 un" },
    ],
  },
};

const patch = {
  names: {
    uk: "Сет Fish-dog",
    cs: "Set Fish-dog",
    en: "Fish-dog set",
    de: "Fish-Dog-Set",
    fr: "Set fish-dog",
    es: "Set Fish-dog",
    "pt-BR": "Set Fish-dog",
  },
  weightGrams: 1174,
  priceCents: NumberLong("79900"),
  imagePath: "/images/products/fishDogs/set_fish_dog.jpg",
  active: true,
  newProduct: false,
  allowedExtraOptionProductIds: FISH_DOG_LEGACY_EXTRAS,
  setContentByLocale,
  descriptions: {},
  ingredients: {},
};

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "(update in place)");
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Extras: legacy fish-dog allow-list (", FISH_DOG_LEGACY_EXTRAS.length, "items)");
print("Content: setContentByLocale (3 fish-dogs + přílohy ×2 + 3 ks)");
print("newProduct: false (Novinka ❌)");

printPreflightReport(productId, current, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const result = col.updateOne({ _id: productId }, { $set: patch, $unset: { compareAtCents: "" } });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-update-fish-dog-fish-dog-set");
