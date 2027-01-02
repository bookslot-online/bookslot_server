#!/usr/bin/env python3
"""Compare set weights and roll composition between legacy site and MongoDB."""

from __future__ import annotations

import importlib.util
import json
import re
import subprocess
import sys
import unicodedata
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
SYNC_PATH = SCRIPT_DIR / "sync-legacy-sets-catalog.py"

spec = importlib.util.spec_from_file_location("sync_legacy_sets_catalog", SYNC_PATH)
sync = importlib.util.module_from_spec(spec)
assert spec.loader is not None
spec.loader.exec_module(sync)

MONGO_URI = "mongodb://127.0.0.1:27017/sushiboss"


def load_mongo_sets() -> dict[str, dict[str, Any]]:
    js = """
JSON.stringify(
  db.shop_products
    .find({ category: "sets", active: true })
    .toArray()
    .reduce((acc, p) => {
      acc[p._id] = {
        id: p._id,
        name: (p.names && p.names.cs) || p._id,
        weightGrams: p.weightGrams,
        compositionLines:
          (p.setContentByLocale &&
            p.setContentByLocale.cs &&
            p.setContentByLocale.cs.compositionLines) ||
          [],
      };
      return acc;
    }, {})
)
"""
    out = subprocess.check_output(
        ["mongosh", MONGO_URI, "--quiet", "--eval", js],
        text=True,
    ).strip()
    return json.loads(out)


def normalize_line(line: str) -> str:
    line = sync.strip_tags(line)
    line = re.sub(r"\s+", " ", line).strip().lower()
    line = unicodedata.normalize("NFKD", line)
    line = "".join(ch for ch in line if not unicodedata.combining(ch))
    line = re.sub(r"[^a-z0-9]+", "", line)
    return line


def normalize_lines(lines: list[str]) -> list[str]:
    return [normalize_line(x) for x in lines if normalize_line(x)]


def parse_weight_from_json(page: str) -> int | None:
    match = re.search(r'"weight"\s*:\s*"(\d+(?:\.\d+)?)"', page)
    if not match:
        return None
    return int(float(match.group(1)))


def scrape_legacy_sets() -> dict[str, dict[str, Any]]:
    listing = sync.scrape_category_listing()
    by_mongo: dict[str, dict[str, Any]] = {}
    for item in listing:
        legacy_id = item.get("legacyId")
        if not legacy_id or legacy_id not in sync.LEGACY_ID_TO_MONGO:
            continue
        mongo_id = sync.LEGACY_ID_TO_MONGO[legacy_id]
        page = sync.fetch(item["url"])
        title = sync.parse_title(page)
        listing_weight = item.get("weight")
        page_weight = sync.parse_weight_grams(page)
        json_weight = parse_weight_from_json(page)
        weight = page_weight or listing_weight or json_weight
        description_html = sync.parse_description_block(page)
        composition = sync.parse_composition_lines(description_html)
        by_mongo[mongo_id] = {
            "legacyId": legacy_id,
            "url": item["url"],
            "name": title,
            "weightGrams": weight,
            "listingWeight": listing_weight,
            "pageWeight": page_weight,
            "jsonWeight": json_weight,
            "compositionLines": composition,
        }
    return by_mongo


def main() -> int:
    print("Loading MongoDB sets…")
    mongo = load_mongo_sets()
    print(f"Mongo active sets: {len(mongo)}")

    print("Scraping legacy sets…")
    legacy = scrape_legacy_sets()
    print(f"Legacy mapped sets: {len(legacy)}")

    common = sorted(set(mongo) & set(legacy))
    weight_mismatches: list[dict[str, Any]] = []
    composition_mismatches: list[dict[str, Any]] = []
    missing_composition_mongo: list[str] = []
    missing_composition_legacy: list[str] = []

    for pid in common:
        m = mongo[pid]
        l = legacy[pid]
        mw = m.get("weightGrams")
        lw = l.get("weightGrams")
        if mw != lw:
            weight_mismatches.append(
                {
                    "id": pid,
                    "name": l["name"],
                    "mongo": mw,
                    "legacy": lw,
                    "legacySources": {
                        "listing": l.get("listingWeight"),
                        "page": l.get("pageWeight"),
                        "json": l.get("jsonWeight"),
                    },
                }
            )

        m_lines = m.get("compositionLines") or []
        l_lines = l.get("compositionLines") or []
        if not m_lines:
            missing_composition_mongo.append(pid)
        if not l_lines:
            missing_composition_legacy.append(pid)

        m_norm = normalize_lines(m_lines)
        l_norm = normalize_lines(l_lines)
        if m_norm != l_norm:
            only_mongo = [x for x in m_lines if normalize_line(x) not in set(l_norm)]
            only_legacy = [x for x in l_lines if normalize_line(x) not in set(m_norm)]
            composition_mismatches.append(
                {
                    "id": pid,
                    "name": l["name"],
                    "mongoCount": len(m_lines),
                    "legacyCount": len(l_lines),
                    "onlyMongo": only_mongo,
                    "onlyLegacy": only_legacy,
                    "mongo": m_lines,
                    "legacy": l_lines,
                }
            )

    print("\n" + "=" * 72)
    print("WEIGHT COMPARISON")
    print("=" * 72)
    if not weight_mismatches:
        print(f"OK — all {len(common)} common sets have matching weights.")
    else:
        print(f"MISMATCHES: {len(weight_mismatches)} / {len(common)}")
        for row in weight_mismatches:
            print(f"\n• {row['name']} ({row['id']})")
            print(f"  Mongo:  {row['mongo']} g")
            print(f"  Legacy: {row['legacy']} g")

    print("\n" + "=" * 72)
    print("COMPOSITION COMPARISON")
    print("=" * 72)
    if missing_composition_mongo:
        print(f"\nMissing composition in Mongo ({len(missing_composition_mongo)}):")
        for pid in missing_composition_mongo:
            print(f"  - {pid}: {mongo[pid]['name']}")

    if not composition_mismatches:
        print(f"\nOK — all sets with composition data match.")
    else:
        print(f"\nMISMATCHES: {len(composition_mismatches)} / {len(common)}")
        for row in composition_mismatches:
            print(f"\n• {row['name']} ({row['id']})")
            if row["onlyLegacy"]:
                print("  Only on legacy:")
                for line in row["onlyLegacy"]:
                    print(f"    + {line}")
            if row["onlyMongo"]:
                print("  Only in Mongo:")
                for line in row["onlyMongo"]:
                    print(f"    - {line}")

    report = {
        "mongoCount": len(mongo),
        "legacyCount": len(legacy),
        "commonCount": len(common),
        "weightMismatches": weight_mismatches,
        "compositionMismatches": composition_mismatches,
        "missingCompositionMongo": missing_composition_mongo,
        "onlyMongo": sorted(set(mongo) - set(legacy)),
        "onlyLegacy": sorted(set(legacy) - set(mongo)),
    }
    out_path = SCRIPT_DIR / "compare-sets-legacy-vs-mongo.report.json"
    out_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"\nFull report: {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
