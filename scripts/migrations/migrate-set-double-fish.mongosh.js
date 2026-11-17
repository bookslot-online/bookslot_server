/**
 * Migration: Set Double Fish — content from legacy page
 * Source: https://praha.sushiboss.cz/set-double-fish-p2270c57c72/
 * Target: shop_products._id = "set_doubleFish"
 *
 * Usage (preflight — no write):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-double-fish.mongosh.js
 *
 * Apply to Mongo:
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-double-fish.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");

const patch = {
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia 4 ks",
        "roll Fila masago teriyaki",
        "roll Alaska s krevetou 4 ks",
        "roll Philadelphia v sezamu",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "32 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia 4 шт",
        "рол Fila masago teriyaki",
        "рол Alaska з креветкою 4 шт",
        "рол Philadelphia в кунжуті",
        "рол California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "32 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll Philadelphia 4 pcs",
        "roll Fila masago teriyaki",
        "roll Alaska with shrimp 4 pcs",
        "roll Philadelphia in sesame",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia 4 Stk",
        "Rolle Fila masago teriyaki",
        "Rolle Alaska mit Garnele 4 Stk",
        "Rolle Philadelphia im Sesam",
        "Rolle California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "32 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki Philadelphia 4 pcs",
        "maki Fila masago teriyaki",
        "maki Alaska aux crevettes 4 pcs",
        "maki Philadelphia au sesame",
        "maki California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre marine - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "32 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll Philadelphia 4 uds",
        "roll Fila masago teriyaki",
        "roll Alaska con gambas 4 uds",
        "roll Philadelphia en sesamo",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "32 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll Philadelphia 4 un",
        "roll Fila masago teriyaki",
        "roll Alaska com camarao 4 un",
        "roll Philadelphia em gergelim",
        "roll California tempura",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "3 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "32 un" },
      ],
    },
  },
};

const dryRun = process.env.APPLY !== "1";
applyPatch(col, "set_doubleFish", patch, dryRun);
print("DONE migrate-set-double-fish");
