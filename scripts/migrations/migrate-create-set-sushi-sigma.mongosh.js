/**
 * MIGRATE (existing seed): Set sushi Sigma 1,3 kg
 * Source: https://praha.sushiboss.cz/set-sushi-sigma-1-3-kg-p2670c89/
 * Target: shop_products._id = "set_sushiSigma" (seed row — update + catalog slot)
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-sigma.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-sushi-sigma.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushiSigma";
const legacyUrl = "https://praha.sushiboss.cz/set-sushi-sigma-1-3-kg-p2670c89/";
/** Slot 17 = right after Double Fish (previous submission). Velká párta + seed sets shift down on apply. */
const SORT_SLOT = 17;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет суші «Sushi Sigma» 1,3 кг",
    cs: "Set sushi Sigma 1,3 kg",
    en: "Sushi Sigma Set 1.3 kg",
    de: "Set sushi Sigma 1,3 kg",
    fr: "Set sushi Sigma 1,3 kg",
    es: "Set sushi Sigma 1,3 kg",
    "pt-BR": "Set sushi Sigma 1,3 kg",
  },
  weightGrams: 1311,
  priceCents: NumberLong("74900"),
  compareAtCents: NumberLong("98900"),
  imagePath: "/images/products/sets/set_sushi_sigma.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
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
        "рол Líný mix",
        "рол Філадельфія з тунцем і лимоном",
        "рол Okara",
        "рол Філадельфія в чорному кунжуті",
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
        "Lazy mix roll",
        "Philadelphia roll with tuna and lemon",
        "Okara roll",
        "Philadelphia roll in black sesame",
        "California roll with masago",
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
        "Lazy-Mix-Rolle",
        "Philadelphia-Rolle mit Thunfisch und Zitrone",
        "Okara-Rolle",
        "Philadelphia-Rolle in schwarzem Sesam",
        "California-Rolle mit Masago",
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
        "Maki lazy mix",
        "Maki Philadelphia au thon et citron",
        "Maki Okara",
        "Maki Philadelphia au sésame noir",
        "Maki California au masago",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "40 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll lazy mix",
        "Roll Philadelphia con atún y limón",
        "Roll Okara",
        "Roll Philadelphia en sésamo negro",
        "Roll California con masago",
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
        "Roll lazy mix",
        "Roll Philadelphia com atum e limão",
        "Roll Okara",
        "Roll Philadelphia no gergelim preto",
        "Roll California com masago",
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

const current = col.findOne({ _id: productId });
if (!current) {
  print("ERROR: seed product not found:", productId);
  quit(1);
}

print("=== PREFLIGHT MIGRATE:", productId, "===");
print("Current sortOrder:", current.sortOrder, "→ target:", SORT_SLOT);
print("Current price:", current.priceCents, "→", patch.priceCents);
print("Current compareAtCents:", current.compareAtCents, "→", patch.compareAtCents);
print("Current image:", current.imagePath, "→", patch.imagePath);
print("newProduct: false (no Novinka badge)");

printPreflightReport(productId, current, {
  names: patch.names,
  setContentByLocale: patch.setContentByLocale,
  allowedExtraOptionProductIds: patch.allowedExtraOptionProductIds,
});

if (dryRun) {
  print("Would reposition", productId, "from", current.sortOrder, "to slot", SORT_SLOT);
  if (current.sortOrder > SORT_SLOT) {
    print("Would shift sets in [", SORT_SLOT, ",", current.sortOrder, ") +1 (excluding", productId + ")");
  }
  print("DRY RUN — no write (set APPLY=1 to update Mongo).");
} else {
  const fromSlot = current.sortOrder;
  if (fromSlot > SORT_SLOT) {
    const shift = col.updateMany(
      {
        category: "sets",
        sortOrder: { $gte: SORT_SLOT, $lt: fromSlot },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: 1 } }
    );
    print(
      "Shifted sets sortOrder +1 in [",
      SORT_SLOT,
      ",",
      fromSlot,
      ") matched=",
      shift.matchedCount
    );
  } else if (fromSlot < SORT_SLOT) {
    const shift = col.updateMany(
      {
        category: "sets",
        sortOrder: { $gt: fromSlot, $lte: SORT_SLOT },
        _id: { $ne: productId },
      },
      { $inc: { sortOrder: -1 } }
    );
    print(
      "Shifted sets sortOrder -1 in (",
      fromSlot,
      ",",
      SORT_SLOT,
      "] matched=",
      shift.matchedCount
    );
  }

  const result = col.updateOne({ _id: productId }, { $set: patch });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);

  const state = readMigrationOrder();
  state.migratedSets = state.migratedSets.filter((e) => e.id !== productId);
  state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  const velka = state.migratedSets.find((e) => e.id === "set_velkaParta2kg");
  if (velka && velka.sortOrder >= SORT_SLOT) {
    velka.sortOrder = SORT_SLOT + 1;
  }
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-sushi-sigma");
