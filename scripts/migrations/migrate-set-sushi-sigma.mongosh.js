/**
 * Migration: Set Sushi Sigma — content from legacy page
 * Source: https://praha.sushiboss.cz/set-sushi-sigma-1-3-kg-p2670c89/
 * Target: shop_products._id = "set_sushiSigma"
 *
 * Review summary in chat before running.
 *
 * Usage (preflight — no write):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-sushi-sigma.mongosh.js
 *
 * Apply to Mongo:
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-sushi-sigma.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");

const patch = {
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Líný mix",
        "roll Philadelphia s tuňákem a citronem",
        "roll Okara",
        "roll Philadelphia v černém sezamu",
        "roll California v masagu",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Liny mix",
        "рол Philadelphia з тунцем і лимоном",
        "рол Okara",
        "рол Philadelphia в чорному кунжуті",
        "рол California в масаго",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll Liny mix",
        "roll Philadelphia with tuna and lemon",
        "roll Okara",
        "roll Philadelphia in black sesame",
        "roll California with masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Liny mix",
        "Rolle Philadelphia mit Thunfisch und Zitrone",
        "Rolle Okara",
        "Rolle Philadelphia in schwarzem Sesam",
        "Rolle California mit Masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki Liny mix",
        "maki Philadelphia au thon et citron",
        "maki Okara",
        "maki Philadelphia au sesame noir",
        "maki California au masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre marine - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll Liny mix",
        "roll Philadelphia con atun y limon",
        "roll Okara",
        "roll Philadelphia en sesamo negro",
        "roll California con masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll Liny mix",
        "roll Philadelphia com atum e limao",
        "roll Okara",
        "roll Philadelphia em gergelim preto",
        "roll California com masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "40 un" },
      ],
    },
  },
};

const dryRun = process.env.APPLY !== "1";
applyPatch(col, "set_sushiSigma", patch, dryRun);
print("DONE migrate-set-sushi-sigma");
