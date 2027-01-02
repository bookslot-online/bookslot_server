#!/usr/bin/env python3
"""Validate locale-independent catalog copy: 9 names, structured setContent, extras complete."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
LOCALES = ["uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl"]
WEST = ["de", "fr", "es", "pt-BR"]
EN_BLIND_COPY = re.compile(r"\b(with|and|baked|fillet|sauce|want|the sea| in )\b", re.I)
REQUIRED_EXTRAS = [
    "extra_unagiSauce20g",
    "extra_sushiSet",
    "extra_chopsticks",
    "extra_pickledGinger",
    "extra_wasabi10g",
    "extra_soySauce40ml",
    "extra_sushiSetSidesCombo",
    "extra_holders",
    "extra_wasabi1",
    "extra_pickledGinger1",
    "extra_soySauce1",
    "extra_unagiSauce20gPlus",
    "extra_salmon20g",
    "extra_salmonTeriyaki20g",
    "extra_tuna20g",
    "extra_eel20g",
    "extra_shrimp20g",
    "extra_avocado20g",
    "extra_creamCheese20g",
    "extra_packaging",
]


def require_locales(label: str, names: dict, errors: list[str]) -> None:
    if not isinstance(names, dict):
        errors.append(f"{label}: names is not an object")
        return
    for loc in LOCALES:
        value = names.get(loc)
        if not isinstance(value, str) or not value.strip():
            errors.append(f"{label}: missing names.{loc}")


def reject_locale_copies(label: str, names: dict, errors: list[str], *, ban_en_copy: bool) -> None:
    if not isinstance(names, dict):
        return
    cs = (names.get("cs") or "").strip()
    en = (names.get("en") or "").strip()
    for loc in WEST:
        west = (names.get(loc) or "").strip()
        if not west:
            continue
        if west == cs and cs != en:
            errors.append(f"{label}: names.{loc} is a copy of Czech")
        if ban_en_copy and west == en and EN_BLIND_COPY.search(en):
            errors.append(f"{label}: names.{loc} is a blind copy of English")


def main() -> int:
    product_names = json.loads((RES / "shop-product-names.json").read_text(encoding="utf-8"))
    item_names = json.loads((RES / "shop-set-item-names.json").read_text(encoding="utf-8"))
    set_map = json.loads((RES / "set-content-map.json").read_text(encoding="utf-8"))
    descriptions = json.loads((RES / "shop-product-descriptions.json").read_text(encoding="utf-8"))
    errors: list[str] = []

    for pid, names in product_names.items():
        require_locales(pid, names, errors)
        reject_locale_copies(pid, names, errors, ban_en_copy=False)

    for extra_id in REQUIRED_EXTRAS:
        if extra_id not in product_names:
            errors.append(f"missing extra in shop-product-names.json: {extra_id}")

    set_ids = [pid for pid in product_names if pid.startswith("set_")]
    set_ids += [pid for pid in ("fishDog_fishDogSet", "fishDog_miniFishDogSet") if pid in product_names]
    for pid in set_ids:
        if pid not in set_map:
            errors.append(f"{pid}: missing setContent map entry")

    for pid, content in set_map.items():
        if pid not in product_names:
            errors.append(f"{pid}: set-content-map product is not in shop-product-names.json")
            continue
        items = content.get("items") or []
        if not items:
            errors.append(f"{pid}: empty setContent.items")
        for i, item in enumerate(items):
            sku = item.get("productId")
            key = item.get("catalogKey")
            if bool(sku) == bool(key):
                errors.append(f"{pid} item[{i}]: need exactly one of productId/catalogKey")
            if sku and sku not in product_names:
                errors.append(f"{pid} item[{i}]: unknown productId {sku}")
            if key and key not in item_names:
                errors.append(f"{pid} item[{i}]: unknown catalogKey {key}")

    for key, names in item_names.items():
        require_locales(f"set-item:{key}", names, errors)
        reject_locale_copies(f"set-item:{key}", names, errors, ban_en_copy=True)

    for pid, desc in descriptions.items():
        require_locales(f"descriptions:{pid}", desc, errors)

    if errors:
        print(f"FAIL: {len(errors)} catalog locale issue(s)", file=sys.stderr)
        for e in errors[:80]:
            print(e, file=sys.stderr)
        if len(errors) > 80:
            print(f"... and {len(errors) - 80} more", file=sys.stderr)
        return 1
    print(
        f"OK: {len(product_names)} products have 9 names; "
        f"{len(set_map)} sets have structured content; {len(item_names)} catalog keys; "
        f"{len(descriptions)} description maps"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
