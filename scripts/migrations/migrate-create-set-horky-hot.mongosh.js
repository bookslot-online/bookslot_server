/**
 * MIGRATE (existing seed): Horký Hot set
 * Source: https://praha.sushiboss.cz/horky-hot-set-p2280c57c74/
 * Target: shop_products._id = "set_horkyHot" (seed row — update + reposition to slot 27)
 *
 * Usage (preflight):
 *   mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-horky-hot.mongosh.js
 *
 * Apply (only after user confirms):
 *   APPLY=1 mongosh "<mongodb-uri>/sushiboss" scripts/migrations/migrate-create-set-horky-hot.mongosh.js
 */
const path = require("path");
load(path.join(__dirname, "_preflight.js"));

const col = db.getCollection("shop_products");
const productId = "set_horkyHot";
const legacyUrl = "https://praha.sushiboss.cz/horky-hot-set-p2280c57c74/";
/** Slot 27 = right after Set Rodinný čas (previous submission). Moves before Philadelphia 50/50. */
const SORT_SLOT = 27;

const dryRun = process.env.APPLY !== "1";

const patch = {
  names: {
    uk: "Сет «Horký Hot»",
    cs: "Horký Hot set",
    en: "Horky Hot Set",
    de: "Horký Hot set",
    fr: "Horký Hot set",
    es: "Horký Hot set",
    "pt-BR": "Horký Hot set",
  },
  weightGrams: 773,
  priceCents: NumberLong("56900"),
  imagePath: "/images/products/sets/horky_hot_set.jpg",
  active: true,
  newProduct: false,
  sortOrder: SORT_SLOT,
  allowedExtraOptionProductIds: ["*"],
  setContentByLocale: {
    cs: {
      compositionLines: [
        "roll Hot Ayashi",
        "roll Hot sýrová",
        "roll Dva sýry",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 ks" },
        {
          kind: "SIDES",
          detail: "Sojová omáčka - 2 ks, nakládaný zázvor - 2 ks, wasabi - 2 ks",
        },
        { kind: "ROLLS", detail: "24 ks" },
      ],
    },
    uk: {
      compositionLines: [
        "рол Hot Ayashi",
        "рол Hot sýrová",
        "рол «Два сири»",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 шт" },
        {
          kind: "SIDES",
          detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
        },
        { kind: "ROLLS", detail: "24 шт" },
      ],
    },
    en: {
      compositionLines: [
        "Hot Ayashi roll",
        "Hot cheese roll",
        "Two Cheeses roll",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Soy sauce - 2 pcs, pickled ginger - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    de: {
      compositionLines: [
        "Rolle Hot Ayashi",
        "Rolle Hot sýrová",
        "Rolle Dva sýry",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 Stk" },
        {
          kind: "SIDES",
          detail: "Sojasauce - 2 Stk, eingelegter Ingwer - 2 Stk, Wasabi - 2 Stk",
        },
        { kind: "ROLLS", detail: "24 Stk" },
      ],
    },
    fr: {
      compositionLines: [
        "Maki Hot Ayashi",
        "Maki Hot sýrová",
        "Maki Deux fromages",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 pcs" },
        {
          kind: "SIDES",
          detail: "Sauce soja - 2 pcs, gingembre mariné - 2 pcs, wasabi - 2 pcs",
        },
        { kind: "ROLLS", detail: "24 pcs" },
      ],
    },
    es: {
      compositionLines: [
        "Roll Hot Ayashi",
        "Roll Hot sýrová",
        "Roll Dva sýry",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 uds" },
        {
          kind: "SIDES",
          detail: "Salsa de soja - 2 uds, jengibre encurtido - 2 uds, wasabi - 2 uds",
        },
        { kind: "ROLLS", detail: "24 uds" },
      ],
    },
    "pt-BR": {
      compositionLines: [
        "Roll Hot Ayashi",
        "Roll Hot sýrová",
        "Roll Dva sýry",
      ],
      included: [
        { kind: "CHOPSTICKS", detail: "2 un" },
        {
          kind: "SIDES",
          detail: "Shoyu - 2 un, gengibre - 2 un, wasabi - 2 un",
        },
        { kind: "ROLLS", detail: "24 un" },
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
print("Current compareAtCents:", current.compareAtCents, "→ (unset)");
print("Current image:", current.imagePath, "→", patch.imagePath);

printPreflightReport(productId, current, {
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

  const result = col.updateOne(
    { _id: productId },
    { $set: patch, $unset: { compareAtCents: "" } }
  );
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);

  const state = readMigrationOrder();
  state.migratedSets = state.migratedSets.filter((e) => e.id !== productId);
  state.migratedSets.push({ id: productId, sortOrder: SORT_SLOT, legacyUrl });
  state.nextSortOrder = SORT_SLOT + 1;
  state.migratedSets.sort((a, b) => a.sortOrder - b.sortOrder);
  writeMigrationOrder(state);
  print("Updated _migration-order.json — nextSortOrder=", state.nextSortOrder);
}

print("DONE migrate-create-set-horky-hot");
