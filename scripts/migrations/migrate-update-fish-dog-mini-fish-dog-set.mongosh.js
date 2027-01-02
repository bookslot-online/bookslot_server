/**
 * MIGRATE (existing seed): Set Mini Fish-dog
 * Source: https://praha.sushiboss.cz/set-mini-fish-dog-p2353c81/
 * Target: shop_products._id = "fishDog_miniFishDogSet"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-mini-fish-dog-set.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-update-fish-dog-mini-fish-dog-set.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "fishDog_miniFishDogSet";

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
      "mini fish-dog s lososem",
      "mini fish-dog s krevetou",
      "mini fish-dog s tuňákem",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sojová omáčka - 1 ks, nakládaný zázvor - 1 ks, wasabi - 1 ks",
      },
      { kind: "ROLLS", detail: "3 ks" },
    ],
  },
  uk: {
    compositionLines: [
      "mini fish-dog з лососем",
      "mini fish-dog з креветкою",
      "mini fish-dog з тунцем",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Соєвий соус — 1 шт, маринований імбир — 1 шт, васабі — 1 шт",
      },
      { kind: "ROLLS", detail: "3 шт" },
    ],
  },
  en: {
    compositionLines: [
      "mini fish-dog with salmon",
      "mini fish-dog with shrimp",
      "mini fish-dog with tuna",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Soy sauce - 1 pc, pickled ginger - 1 pc, wasabi - 1 pc",
      },
      { kind: "ROLLS", detail: "3 pcs" },
    ],
  },
  de: {
    compositionLines: [
      "Mini Fish-Dog mit Lachs",
      "Mini Fish-Dog mit Garnelen",
      "Mini Fish-Dog mit Thunfisch",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sojasauce - 1 Stk, eingelegter Ingwer - 1 Stk, Wasabi - 1 Stk",
      },
      { kind: "ROLLS", detail: "3 Stk" },
    ],
  },
  fr: {
    compositionLines: [
      "mini fish-dog au saumon",
      "mini fish-dog aux crevettes",
      "mini fish-dog au thon",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Sauce soja - 1 pc, gingembre mariné - 1 pc, wasabi - 1 pc",
      },
      { kind: "ROLLS", detail: "3 pcs" },
    ],
  },
  es: {
    compositionLines: [
      "mini fish-dog con salmon",
      "mini fish-dog con gamba",
      "mini fish-dog con atun",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Salsa de soja - 1 ud, jengibre encurtido - 1 ud, wasabi - 1 ud",
      },
      { kind: "ROLLS", detail: "3 uds" },
    ],
  },
  "pt-BR": {
    compositionLines: [
      "mini fish-dog com salmao",
      "mini fish-dog com camarao",
      "mini fish-dog com atum",
    ],
    included: [
      {
        kind: "SIDES",
        detail: "Shoyu - 1 un, gengibre - 1 un, wasabi - 1 un",
      },
      { kind: "ROLLS", detail: "3 un" },
    ],
  },
};

const patch = {
  names: {
    uk: "Сет Mini Fish-dog",
    cs: "Set Mini Fish-dog",
    en: "Mini Fish-dog Set",
    de: "Set Mini Fish-Dog",
    fr: "Set Mini Fish-dog",
    es: "Set Mini Fish-dog",
    "pt-BR": "Set Mini Fish-dog",
  },
  weightGrams: 586,
  priceCents: NumberLong("37900"),
  imagePath: "/images/products/fishDogs/set_mini_fish_dog.jpg",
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
print("Content: setContentByLocale (3 mini fish-dogs + přílohy + 3 ks)");
print("newProduct: false (Novinka ❌)");

printPreflightReport(productId, current, patch);

if (dryRun) {
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const result = col.updateOne({ _id: productId }, { $set: patch, $unset: { compareAtCents: "" } });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
}

print("DONE migrate-update-fish-dog-mini-fish-dog-set");
