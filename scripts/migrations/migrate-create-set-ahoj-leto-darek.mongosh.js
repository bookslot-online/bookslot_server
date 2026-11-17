/**
 * CREATE: Sushi set „Ahoj léto“ + dárek
 * Source: https://praha.sushiboss.cz/sushi-set-ahoj-leto-darek-p2690c57c74/
 * Target: NEW shop_products._id = "set_ahojLetoDarek"
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-ahoj-leto-darek.mongosh.js
 *
 * Apply:
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-ahoj-leto-darek.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_ahojLetoDarek";

const doc = {
  category: "sets",
  allCities: true,
  cityIds: [],
  names: {
    uk: "Сет «Привіт, літо» + подарунок",
    cs: "Sushi set „Ahoj léto“ + dárek",
    en: "Sushi set \"Hello Summer\" + gift",
    de: "Sushi-Set „Hallo Sommer“ + Geschenk",
    fr: "Sushi set « Bonjour l'été » + cadeau",
    es: "Sushi set «Hola verano» + regalo",
    "pt-BR": "Sushi set «Olá verão» + presente",
  },
  descriptions: {},
  ingredients: {},
  allowedExtraOptionProductIds: ["*"],
  weightGrams: 1216,
  priceCents: NumberLong("66900"),
  compareAtCents: NumberLong("86700"),
  imagePath: "/images/products/sets/set_ahoj_leto_darek.jpg",
  active: true,
  newProduct: true,
  sortOrder: 0,
  _class: "com.panasiuk.pidkati.model.shop.ShopProduct",
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll California v okurce s tuňákem",
        "roll Letní",
        "roll Volcano s lososem",
        "roll California s červeným kaviárem masago",
        "roll Zapečený Volcano s tuňákem",
        "K setu zdarma přídavek dle vlastního výběru: losos nebo losos teriyaki.",
        "Akce platí pouze od pondělí do pátku.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "40 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол California в огірку з тунцем",
        "рол Letní",
        "рол Volcano з лососем",
        "рол California з червоною ікрою масаго",
        "рол запечений Volcano з тунцем",
        "До сету безкоштовна добавка на вибір: лосось або лосось теріякі.",
        "Акція діє лише з понеділка по п'ятницю.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "40 шт" },
      ],
    },
    en: {
      compositionLines: [
        "roll California in cucumber with tuna",
        "roll Letní",
        "roll Volcano with salmon",
        "roll California with red masago caviar",
        "roll baked Volcano with tuna",
        "Free add-on of your choice with the set: salmon or teriyaki salmon.",
        "Offer valid Monday through Friday only.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle California in Gurke mit Thunfisch",
        "Rolle Letní",
        "Rolle Volcano mit Lachs",
        "Rolle California mit rotem Masago-Kaviar",
        "Rolle gebackene Volcano mit Thunfisch",
        "Gratis Zugabe nach Wahl zum Set: Lachs oder Teriyaki-Lachs.",
        "Aktion gilt nur Montag bis Freitag.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "40 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki California au concombre et thon",
        "maki Letní",
        "maki Volcano au saumon",
        "maki California au masago rouge",
        "maki Volcano gratiné au thon",
        "Supplement gratuit au choix avec le set : saumon ou saumon teriyaki.",
        "Offre valable du lundi au vendredi uniquement.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre marine - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll California en pepino con atun",
        "roll Letní",
        "roll Volcano con salmon",
        "roll California con masago rojo",
        "roll Volcano horneado con atun",
        "Complemento gratis a elegir con el set: salmon o salmon teriyaki.",
        "Promocion valida solo de lunes a viernes.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "40 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll California em pepino com atum",
        "roll Letní",
        "roll Volcano com salmao",
        "roll California com masago vermelho",
        "roll Volcano assado com atum",
        "Adicional gratis a escolher no set: salmao ou salmao teriyaki.",
        "Promocao valida apenas de segunda a sexta.",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "5 un" },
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
applyProductCreate(col, productId, doc, dryRun);
print("DONE migrate-create-set-ahoj-leto-darek");
