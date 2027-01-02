#!/usr/bin/env python3
"""Bootstrap the full shop menu on a new Mongo instance.

Preferred path — start Spring Boot with the dev profile. That runs:
  ShopCatalogSeedRunner  (SKUs, extras, names, descriptions)
  ShopSetContentMigrator (set-content-map.json, no setContentByLocale)

  cd sushiboss_server && mvn -o spring-boot:run -Dspring-boot.run.profiles=dev

This script is a fallback that upserts extras and additional SKUs from the same JSON
resources. It never writes setContentByLocale. Names, descriptions and set composition
are still applied on the next application boot.
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
MONGO_URI = "mongodb://127.0.0.1:27017/sushiboss"


def mongosh(js: str) -> str:
    return subprocess.check_output(
        ["mongosh", "--quiet", MONGO_URI, "--eval", js],
        text=True,
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--apply",
        action="store_true",
        help="Upsert extras and additional SKUs into local Mongo. Start Spring Boot afterwards.",
    )
    args = parser.parse_args()

    extras = json.loads((RES / "shop-extras-seed.json").read_text(encoding="utf-8"))
    additional = json.loads((RES / "shop-additional-products.json").read_text(encoding="utf-8"))
    print(
        f"Menu bootstrap resources: {len(additional)} additional SKUs, {len(extras)} extras, "
        "plus shop-product-names.json / shop-product-descriptions.json / set-content-map.json"
    )
    print("Start Spring Boot with profile=dev to load the full menu on an empty database.")
    if not args.apply:
        return 0

    payload = json.dumps({"extras": extras, "additional": additional}, ensure_ascii=False)
    js = f"""
const payload = {payload};
const col = db.getCollection("shop_products");
let inserted = 0;
for (const row of [].concat(payload.additional || [], payload.extras || [])) {{
  const id = row.id;
  if (!id || col.findOne({{ _id: id }})) continue;
  const doc = Object.assign({{}}, row);
  doc._id = id;
  delete doc.id;
  doc.names = doc.names || {{}};
  doc.descriptions = doc.descriptions || {{}};
  col.insertOne(doc);
  inserted++;
}}
print("inserted=" + inserted + " total=" + col.countDocuments());
"""
    print(mongosh(js).strip())
    print("Start Spring Boot (profile=dev) to merge names, descriptions and setContent.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
