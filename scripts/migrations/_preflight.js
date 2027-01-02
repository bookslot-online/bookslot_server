/**
 * Shared helpers for shop_products migration scripts (mongosh load()).
 *
 * Workflow (mandatory):
 * 1. Preflight only — show diff/summary, never APPLY=1 without explicit user "ok".
 * 2. New sets: assign sortOrder from _migration-order.json in the order the user
 *    submits legacy URLs (first submitted = 0, second = 1, …). Each new migration
 *    takes the next free slot immediately after the previous submission — do not
 *    append after older sets that were deferred (e.g. Velká párta moves down when
 *    a newer URL is applied at its slot).
 * 3. newProduct (Novinka): true only for sets migrated before Double Fish; false from Double Fish onward (incl. Velká párta) unless user asks.
 *
 * Naming policy for cs copy: keep SushiBoss wording/shape from DB or seed;
 * when migrating from legacy HTML, add Czech diacritics only — do not swap
 * for abbreviated legacy labels (e.g. keep "Sojová omáčka - 2 ks", not "sója-2 ks").
 * Product names: `names.cs` = Czech from legacy; every other locale gets a full
 * translation (no Czech leftovers in uk/en/de/…). Source of truth after merge:
 * shop-product-names.json — keep in sync with migrate scripts and i18n setProducts.
 */

function pathJoin(a, b) {
  return require("path").join(a, b);
}

function migrationsDir() {
  const path = require("path");
  const fs = require("fs");
  const candidates = [
    typeof __dirname !== "undefined" ? __dirname : null,
    path.join(process.cwd(), "scripts/migrations"),
    path.join(process.cwd(), "sushiboss_server/scripts/migrations"),
  ].filter(Boolean);
  for (const dir of candidates) {
    if (fs.existsSync(path.join(dir, "_migration-order.json"))) {
      return dir;
    }
  }
  return path.join(process.cwd(), "scripts/migrations");
}

/** @deprecated use migrationsDir() — kept for older scripts */
const MIGRATION_ORDER_PATH = pathJoin(migrationsDir(), "_migration-order.json");

function readMigrationOrder() {
  try {
    const fs = require("fs");
    const path = require("path");
    return JSON.parse(fs.readFileSync(path.join(migrationsDir(), "_migration-order.json"), "utf8"));
  } catch (e) {
    return { nextSortOrder: 0, migratedSets: [] };
  }
}

function writeMigrationOrder(state) {
  const fs = require("fs");
  const path = require("path");
  fs.writeFileSync(path.join(migrationsDir(), "_migration-order.json"), JSON.stringify(state, null, 2) + "\n");
}

/** Reserve the next catalog slot for a newly migrated set (call only after user confirms APPLY). */
function reserveMigratedSetSortOrder(productId, legacyUrl) {
  const state = readMigrationOrder();
  const existing = state.migratedSets.find((e) => e.id === productId);
  if (existing) {
    return existing.sortOrder;
  }
  const sortOrder = state.nextSortOrder;
  state.migratedSets.push({ id: productId, sortOrder, legacyUrl: legacyUrl || "" });
  state.nextSortOrder = sortOrder + 1;
  writeMigrationOrder(state);
  print("Migration sortOrder reserved:", productId, "→", sortOrder);
  return sortOrder;
}

function isEmptyMap(map) {
  return !map || Object.keys(map).length === 0;
}

function isEmptySetContent(setContentByLocale) {
  if (!setContentByLocale || Object.keys(setContentByLocale).length === 0) {
    return true;
  }
  return Object.values(setContentByLocale).every((loc) => {
    const lines = loc?.compositionLines?.length ?? 0;
    const included = loc?.included?.length ?? 0;
    return lines === 0 && included === 0;
  });
}

function stableJson(value) {
  return JSON.stringify(value);
}

function fieldSummary(doc) {
  const hasDescriptions = !isEmptyMap(doc.descriptions);
  const hasIngredients = !isEmptyMap(doc.ingredients);
  const hasSetContent = !isEmptySetContent(doc.setContentByLocale);
  const extras =
    doc.allowedExtraOptionProductIds && doc.allowedExtraOptionProductIds.length > 0
      ? doc.allowedExtraOptionProductIds.join(", ")
      : "(none)";

  return {
    hasDescriptions,
    hasIngredients,
    hasSetContent,
    extras,
    localesWithSetContent: hasSetContent
      ? Object.keys(doc.setContentByLocale).filter((loc) => {
          const c = doc.setContentByLocale[loc];
          return (c?.compositionLines?.length ?? 0) > 0 || (c?.included?.length ?? 0) > 0;
        })
      : [],
  };
}

function diffScalar(path, before, after) {
  if (stableJson(before) === stableJson(after)) {
    return null;
  }
  return { path, before, after };
}

function diffPatch(current, patch) {
  const changes = [];

  if (patch.allowedExtraOptionProductIds !== undefined) {
    const d = diffScalar(
      "allowedExtraOptionProductIds",
      current.allowedExtraOptionProductIds ?? [],
      patch.allowedExtraOptionProductIds
    );
    if (d) changes.push(d);
  }

  if (patch.descriptions !== undefined) {
    const d = diffScalar("descriptions", current.descriptions ?? {}, patch.descriptions);
    if (d) changes.push(d);
  }

  if (patch.ingredients !== undefined) {
    const d = diffScalar("ingredients", current.ingredients ?? {}, patch.ingredients);
    if (d) changes.push(d);
  }

  if (patch.setContentByLocale !== undefined) {
    const d = diffScalar(
      "setContentByLocale",
      current.setContentByLocale ?? {},
      patch.setContentByLocale
    );
    if (d) changes.push(d);
  }

  return changes;
}

function printPreflightReport(productId, current, patch) {
  const summary = fieldSummary(current);
  const changes = diffPatch(current, patch);

  print("=== PREFLIGHT:", productId, "===");
  print("Already in DB:");
  print("  descriptions:", summary.hasDescriptions ? "yes" : "empty");
  print("  ingredients:", summary.hasIngredients ? "yes" : "empty");
  print("  setContentByLocale:", summary.hasSetContent ? summary.localesWithSetContent.join(", ") : "empty");
  print("  allowedExtraOptionProductIds:", summary.extras);

  if (changes.length === 0) {
    print("Patch: no changes — DB already matches proposed payload.");
    return { productId, changes: [], noop: true };
  }

  print("Patch would change", changes.length, "field(s):");
  for (const c of changes) {
    print(" -", c.path);
    if (c.path === "setContentByLocale") {
      const beforeLocales = Object.keys(c.before || {});
      const afterLocales = Object.keys(c.after || {});
      const allLocales = [...new Set([...beforeLocales, ...afterLocales])].sort();
      for (const loc of allLocales) {
        const b = c.before?.[loc];
        const a = c.after?.[loc];
        if (stableJson(b) !== stableJson(a)) {
          print("   locale", loc, "CHANGED");
          if (b?.compositionLines || a?.compositionLines) {
            print("     compositionLines before:", JSON.stringify(b?.compositionLines ?? []));
            print("     compositionLines after: ", JSON.stringify(a?.compositionLines ?? []));
          }
          if (b?.included || a?.included) {
            print("     included before:", JSON.stringify(b?.included ?? []));
            print("     included after: ", JSON.stringify(a?.included ?? []));
          }
        }
      }
    } else {
      print("   before:", JSON.stringify(c.before));
      print("   after: ", JSON.stringify(c.after));
    }
  }

  return { productId, changes, noop: false };
}

function applyPatch(col, productId, patch, dryRun) {
  const current = col.findOne({ _id: productId });
  if (!current) {
    print("ERROR: product not found:", productId);
    return { ok: false, reason: "not_found" };
  }

  const report = printPreflightReport(productId, current, patch);
  if (dryRun) {
    print("DRY RUN — no write (set APPLY=1 to update Mongo).");
    return { ok: true, dryRun: true, ...report };
  }

  if (report.noop) {
    print("SKIP — nothing to update.");
    return { ok: true, skipped: true, ...report };
  }

  const result = col.updateOne({ _id: productId }, { $set: patch });
  print("APPLIED matched=", result.matchedCount, "modified=", result.modifiedCount);
  return { ok: true, applied: true, ...report, result };
}

function printCreatePreflightReport(productId, doc) {
  const existing = db.getCollection("shop_products").findOne({ _id: productId });
  print("=== PREFLIGHT CREATE:", productId, "===");
  if (existing) {
    print("ERROR: product already exists — use update migration instead.");
    printjson({ _id: existing._id, names: existing.names, weightGrams: existing.weightGrams, priceCents: existing.priceCents });
    return { ok: false, reason: "already_exists", productId };
  }
  print("Would INSERT new shop_products row:");
  printjson(doc);
  return { ok: true, productId, create: true };
}

function applyProductCreate(col, productId, doc, dryRun) {
  const report = printCreatePreflightReport(productId, doc);
  if (!report.ok) {
    return report;
  }
  if (dryRun) {
    print("DRY RUN — no write (set APPLY=1 to insert into Mongo).");
    return { ok: true, dryRun: true, ...report };
  }
  const result = col.insertOne({ _id: productId, ...doc });
  print("INSERTED id=", result.insertedId);
  return { ok: true, applied: true, ...report, result };
}
