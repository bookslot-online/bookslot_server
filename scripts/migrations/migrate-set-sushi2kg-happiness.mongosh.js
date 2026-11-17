/**
 * MIGRATE (existing seed): Set sushi 2 kg Happiness
 * Source: https://praha.sushiboss.cz/set-sushi-2-kg-happiness-p2587c57c73/
 * Target: shop_products._id = "set_sushi2kgHappiness" (seed row — update + catalog slot)
 *
 * NOT Velká párta — that is set_velkaParta2kg (separate product).
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-sushi2kg-happiness.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-set-sushi2kg-happiness.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_sushi2kgHappiness";
const legacyUrl = "https://praha.sushiboss.cz/set-sushi-2-kg-happiness-p2587c57c73/";
/** Slot 33 = right after Set Polib mě (previous submission). Already at this slot — update in place. */
const SORT_SLOT = 33;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет суші «2 кг щастя»",
    cs: "Set sushi 2 kg Happiness",
    en: "Sushi 2 kg Happiness Set",
    de: "Set Sushi 2 kg Glück",
    fr: "Set Sushi 2 kg Bonheur",
    es: "Set Sushi 2 kg Felicidad",
    "pt-BR": "Set Sushi 2 kg Felicidade",
  },
  weightGrams: 1994,
  priceCents: NumberLong("109900"),
  compareAtCents: NumberLong("139900"),
  imagePath: "/images/products/sets/set_sushi_2kg_happiness.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Philadelphia",
        "roll Philadelphia v sezamové směsi",
        "roll tuňáková tempura",
        "roll Kalifornská v masagu s tuňákem",
        "roll Kalifornská v masagu",
        "roll okara",
        "roll Kalifornská tempurová 16 ks",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 3 ks, nakládaný zázvor - 4 ks, wasabi - 4 ks",
        },
        { kind: "ROLLS", detail: "64 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Philadelphia",
        "рол Philadelphia в кунжутовій суміші",
        "рол тунцева темпура",
        "рол Kalifornská в масаго з тунцем",
        "рол Kalifornská в масаго",
        "рол okara",
        "рол Kalifornská темпурна 16 шт",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 3 шт, маринований імбир — 4 шт, васабі — 4 шт",
        },
        { kind: "ROLLS", detail: "64 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Philadelphia roll",
        "Philadelphia roll in sesame mix",
        "tuna tempura roll",
        "California roll with masago and tuna",
        "California roll with masago",
        "okara roll",
        "California tempura roll 16 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 3 pcs, pickled ginger - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Philadelphia",
        "Rolle Philadelphia in Sesammischung",
        "Rolle Thunfisch-Tempura",
        "Rolle Kalifornien mit Masago und Thunfisch",
        "Rolle Kalifornien mit Masago",
        "Rolle okara",
        "Rolle Kalifornien tempura 16 Stk",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 3 Stk, eingelegter Ingwer - 4 Stk, Wasabi - 4 Stk",
        },
        { kind: "ROLLS", detail: "64 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "maki Philadelphia",
        "maki Philadelphia au mélange de sésame",
        "maki tempura au thon",
        "maki Californie au masago et thon",
        "maki Californie au masago",
        "maki okara",
        "maki Californie tempura 16 pcs",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 3 pcs, gingembre mariné - 4 pcs, wasabi - 4 pcs",
        },
        { kind: "ROLLS", detail: "64 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "roll Philadelphia",
        "roll Philadelphia en mezcla de sésamo",
        "roll tempura de atún",
        "roll California con masago y atún",
        "roll California con masago",
        "roll okara",
        "roll California tempura 16 uds",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 3 uds, jengibre encurtido - 4 uds, wasabi - 4 uds",
        },
        { kind: "ROLLS", detail: "64 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "roll Philadelphia",
        "roll Philadelphia em mistura de gergelim",
        "roll tempura de atum",
        "roll California com masago e atum",
        "roll California com masago",
        "roll okara",
        "roll California tempura 16 un",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "4 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 3 un, gengibre - 4 un, wasabi - 4 un",
        },
        { kind: "ROLLS", detail: "64 un" },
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

printPreflightReport(productId, current, {
  names: patch.names,
  setContentByLocale: patch.setContentByLocale,
  allowedExtraOptionProductIds: patch.allowedExtraOptionProductIds,
});

if (dryRun) {
  print("Would reposition", productId, "from", current.sortOrder, "to slot", SORT_SLOT);
  if (current.sortOrder > SORT_SLOT) {
    print("Would shift sets in [", SORT_SLOT, ",", current.sortOrder, ") +1 (excluding", productId + ")");
  } else if (current.sortOrder < SORT_SLOT) {
    print("Would shift sets in (", current.sortOrder, ",", SORT_SLOT, "] -1 (excluding", productId + ")");
  } else {
    print("Already at target slot — update in place, no catalog shift.");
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
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-set-sushi2kg-happiness");
