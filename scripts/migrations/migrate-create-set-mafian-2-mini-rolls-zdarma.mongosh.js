/**
 * CREATE: Set Mafián + 2 mini rolly zdarma
 * Source: https://praha.sushiboss.cz/set-mafian-2-mini-rolly-zdarma-p2700c57c72/
 * Target: shop_products._id = "set_mafian2MiniRollsZdarma"
 *
 * Apply:
 *   APPLY=1 mongosh "<uri>/sushiboss" scripts/migrations/migrate-create-set-mafian-2-mini-rolls-zdarma.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_mafian2MiniRollsZdarma";
const legacyUrl = "https://praha.sushiboss.cz/set-mafian-2-mini-rolly-zdarma-p2700c57c72/";
const SORT_SLOT = 2;

const dryRun = process.env.APPLY !== "1";

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Мафіан» + 2 міні-роли в подарунок",
    cs: "Set Mafián + 2 mini rolly zdarma",
    en: "Mafian Set + 2 mini rolls free",
    de: "Set Mafián + 2 Mini-Rollen gratis",
    fr: "Set Mafián + 2 mini makis offerts",
    es: "Set Mafián + 2 mini rolls gratis",
    "pt-BR": "Set Mafián + 2 mini rolls grátis",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1369,
  priceCents: NumberLong("76900"),
  compareAtCents: NumberLong("89900"),
  imagePath: "/images/products/sets/set_mafian_2_mini_rolls_zdarma.jpg",
  active: true,
  newProduct: true,
  sortOrder: SORT_SLOT,
  filterCategories: ["sets_1_kg"],
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "Roll Philadelphia s tuňákem – 4 ks",
        "Roll California v okurce s tuňákem",
        "Roll Mix Chicken",
        "Roll California v červeném masagu",
        "Roll Lazy Mango Mix",
        "Roll Philadelphia v černém sezamu Black – 4 ks",
        "Mini roll s krabí tyčinkou",
        "Mini roll s okurkou",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 ks" },
        {
          kind: "SIDES",
          detail: "Sójová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "Рол Philadelphia з тунцем – 4 шт",
        "Рол California в огірку з тунцем",
        "Рол Mix Chicken",
        "Рол California в червоному масаго",
        "Рол Lazy Mango Mix",
        "Рол Philadelphia в чорному кунжуті Black – 4 шт",
        "Mini roll з крабовою паличкою",
        "Mini roll з огірком",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "6 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
  },
};

if (!dryRun) {
  col.updateMany({ category: "sets", sortOrder: { $gte: SORT_SLOT } }, { $inc: { sortOrder: 1 } });
}

const result = applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-set-mafian-2-mini-rolls-zdarma", JSON.stringify(result));
