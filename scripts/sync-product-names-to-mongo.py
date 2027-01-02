#!/usr/bin/env python3
"""Merge shop-product-names.json into MongoDB names for every catalog product."""

from __future__ import annotations

import json
import subprocess
from pathlib import Path

MONGO_URI = "mongodb://localhost:27017/sushiboss"
NAMES_PATH = Path(__file__).resolve().parents[1] / "src/main/resources/shop-product-names.json"


def main() -> int:
    names_by_id: dict[str, dict[str, str]] = json.loads(NAMES_PATH.read_text(encoding="utf-8"))
    updated = 0
    for product_id, names in names_by_id.items():
        result = subprocess.run(
            [
                "mongosh",
                MONGO_URI,
                "--quiet",
                "--eval",
                f'db.shop_products.updateOne({{_id:"{product_id}"}}, {{$set: {{names: {json.dumps(names)}}}}})',
            ],
            capture_output=True,
            text=True,
            check=True,
        )
        if '"matchedCount":1' in result.stdout or '"matchedCount": 1' in result.stdout:
            updated += 1
    print(f"synced names for {updated} products from {NAMES_PATH.name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
