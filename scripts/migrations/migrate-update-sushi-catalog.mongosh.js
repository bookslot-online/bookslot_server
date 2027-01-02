/**
 * Localized sushi nigiri catalog (susi-c20).
 * Source: https://praha.sushiboss.cz/susi-c20/
 *
 * Apply: APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-update-sushi-catalog.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const dryRun = process.env.APPLY !== "1";

const SUSHI_CATALOG_BY_PRODUCT = {
  sushi_tuna: {
    names: {
      uk: "Нігірі з тунцем",
      cs: "Sushi s tuňákem",
      en: "Sushi with tuna",
      de: "Sushi mit Thunfisch",
      fr: "Sushi au thon",
      es: "Sushi con atún",
      "pt-BR": "Sushi com atum",
    },
    descriptions: {
      cs: "Rýže, nori, tuňák",
      uk: "Рис, норі, тунець",
      en: "Rice, nori, tuna",
      de: "Reis, Nori, Thunfisch",
      fr: "Riz, nori, thon",
      es: "Arroz, nori, atún",
      "pt-BR": "Arroz, nori, atum",
    },
    weightGrams: 35,
    priceCents: NumberLong("5900"),
    imagePath: "/images/products/sushi/sushi_s_tunakem.jpg",
  },
  sushi_salmon: {
    names: {
      uk: "Нігірі з лососем",
      cs: "Sushi s lososem",
      en: "Sushi with salmon",
      de: "Sushi mit Lachs",
      fr: "Sushi au saumon",
      es: "Sushi con salmón",
      "pt-BR": "Sushi com salmão",
    },
    descriptions: {
      cs: "Rýže, nori, losos",
      uk: "Рис, норі, лосось",
      en: "Rice, nori, salmon",
      de: "Reis, Nori, Lachs",
      fr: "Riz, nori, saumon",
      es: "Arroz, nori, salmón",
      "pt-BR": "Arroz, nori, salmão",
    },
    weightGrams: 35,
    priceCents: NumberLong("6900"),
    imagePath: "/images/products/sushi/sushi_s_lososem.jpg",
  },
  sushi_tigerShrimp: {
    names: {
      uk: "Нігірі з тигровою креветкою",
      cs: "Sushi s tygří krevetou",
      en: "Sushi with tiger prawn",
      de: "Sushi mit Tigergarnele",
      fr: "Sushi à la crevette tigrée",
      es: "Sushi con gamba tigre",
      "pt-BR": "Sushi com camarão tigre",
    },
    descriptions: {
      cs: "Rýže, nori, tygří kreveta",
      uk: "Рис, норі, тигрова креветка",
      en: "Rice, nori, tiger prawn",
      de: "Reis, Nori, Tigergarnele",
      fr: "Riz, nori, crevette tigrée",
      es: "Arroz, nori, gamba tigre",
      "pt-BR": "Arroz, nori, camarão tigre",
    },
    weightGrams: 35,
    priceCents: NumberLong("6900"),
    imagePath: "/images/products/sushi/sushi_s_tygri_krevetou.png",
  },
  sushi_eel: {
    names: {
      uk: "Нігірі з вугрем",
      cs: "Sushi s úhořem",
      en: "Sushi with eel",
      de: "Sushi mit Aal",
      fr: "Sushi à l'anguille",
      es: "Sushi con anguila",
      "pt-BR": "Sushi com enguia",
    },
    descriptions: {
      cs: "Rýže, nori, úhoř, omáčka unagi, světlý sezam",
      uk: "Рис, норі, вугор, соус unagi, світлий кунжут",
      en: "Rice, nori, eel, unagi sauce, white sesame",
      de: "Reis, Nori, Aal, Unagi-Sauce, weißer Sesam",
      fr: "Riz, nori, anguille, sauce unagi, sésame blanc",
      es: "Arroz, nori, anguila, salsa unagi, sésamo blanco",
      "pt-BR": "Arroz, nori, enguia, molho unagi, gergelim branco",
    },
    weightGrams: 40,
    priceCents: NumberLong("8900"),
    imagePath: "/images/products/sushi/sushi_s_uhorem.png",
  },
};

print("=== PREFLIGHT MIGRATE: sushi catalog (susi-c20) ===");
for (const [productId, patch] of Object.entries(SUSHI_CATALOG_BY_PRODUCT)) {
  const current = col.findOne({ _id: productId });
  if (!current) {
    print("ERROR: product not found:", productId);
    quit(1);
  }
  print(productId, "|", patch.names.cs, "|", patch.descriptions.cs);
  printPreflightReport(productId, current, {
    ...patch,
    category: "sushi",
    active: true,
    allowedExtraOptionProductIds: [],
  });
}

if (dryRun) {
  print("DRY RUN — set APPLY=1 to update Mongo.");
} else {
  for (const [productId, patch] of Object.entries(SUSHI_CATALOG_BY_PRODUCT)) {
    const current = col.findOne({ _id: productId });
    col.updateOne(
      { _id: productId },
      {
        $set: {
          ...patch,
          category: "sushi",
          allCities: true,
          cityIds: [],
          active: true,
          newProduct: false,
          allowedExtraOptionProductIds: [],
          ingredients: {},
        },
      }
    );
    print("APPLIED", productId, "sortOrder=", current.sortOrder);
  }
}

print("DONE migrate-update-sushi-catalog");
