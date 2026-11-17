"""Extract localized product copy from migrate-*.mongosh.js files."""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

MIGRATIONS_DIR = Path(__file__).resolve().parent.parent / "migrations"


def _extract_named_object_block(text: str, marker: str) -> str | None:
    name = marker.rstrip(":=").strip()
    idx = -1
    for pattern in (f"{name}:", f"{name} ="):
        idx = text.find(pattern)
        if idx >= 0:
            break
    if idx < 0:
        return None
    idx = text.find("{", idx)
    depth = 0
    for i, ch in enumerate(text[idx:], idx):
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                return text[idx : i + 1]
    return None


def _extract_set_content_block(text: str) -> str | None:
    return _extract_named_object_block(text, "setContentByLocale")


def _extract_detail_text_block(text: str) -> str | None:
    return _extract_named_object_block(text, "detailTextByLocale")


def _js_object_to_json(js: str) -> str:
    js = re.sub(r'NumberLong\("(\d+)"\)', r"\1", js)
    js = re.sub(r",(\s*[}\]])", r"\1", js)
    js = re.sub(
        r'^(\s*)((?:pt-BR)|[a-zA-Z][\w]*)(\s*:)',
        lambda m: f"{m.group(1)}{json.dumps(m.group(2))}{m.group(3)}",
        js,
        flags=re.M,
    )
    js = re.sub(r'([\{,]\s*)(kind|detail)(\s*:)', r'\1"\2"\3', js)
    return js


def load_migration_set_content_by_product() -> dict[str, dict[str, Any]]:
    by_product: dict[str, dict[str, Any]] = {}
    for path in sorted(MIGRATIONS_DIR.glob("migrate-create-set-*.mongosh.js")):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        block = _extract_set_content_block(text)
        if not pid_match or not block:
            continue
        try:
            by_product[pid_match.group(1)] = json.loads(_js_object_to_json(block))
        except json.JSONDecodeError:
            continue
    return by_product


def _parse_names_block(text: str) -> dict[str, str] | None:
    names_match = re.search(r"names:\s*\{", text)
    if not names_match:
        return None
    start = text.find("{", names_match.start())
    depth = 0
    end = None
    for i, ch in enumerate(text[start:], start):
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                end = i + 1
                break
    if end is None:
        return None
    try:
        names = json.loads(_js_object_to_json(text[start:end]))
        return names if isinstance(names, dict) else None
    except json.JSONDecodeError:
        return None


def _parse_extras_list(text: str) -> list[str] | None:
    match = re.search(r"const FISH_DOG_LEGACY_EXTRAS = \[([\s\S]*?)\];", text)
    if not match:
        return None
    return re.findall(r'"([^"]+)"', match.group(1))


def load_migration_names_by_product() -> dict[str, dict[str, str]]:
    by_product: dict[str, dict[str, str]] = {}
    for path in sorted(MIGRATIONS_DIR.glob("migrate-create-set-*.mongosh.js")):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        if not pid_match:
            continue
        names = _parse_names_block(text)
        if names:
            by_product[pid_match.group(1)] = names
    return by_product


def load_fish_dog_migrations_by_product() -> dict[str, dict[str, Any]]:
    """Load descriptions, setContentByLocale, names, extras from fish-dog migrations."""
    by_product: dict[str, dict[str, Any]] = {}
    patterns = (
        "migrate-create-fish-dog-*.mongosh.js",
        "migrate-update-fish-dog-*.mongosh.js",
    )
    paths: list[Path] = []
    for pattern in patterns:
        paths.extend(MIGRATIONS_DIR.glob(pattern))
    for path in sorted(paths):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        if not pid_match:
            continue
        product_id = pid_match.group(1)
        entry = by_product.setdefault(product_id, {})

        detail_block = _extract_detail_text_block(text)
        if detail_block:
            try:
                entry["descriptions"] = json.loads(_js_object_to_json(detail_block))
            except json.JSONDecodeError:
                pass

        set_block = _extract_set_content_block(text)
        if set_block:
            try:
                entry["setContentByLocale"] = json.loads(_js_object_to_json(set_block))
            except json.JSONDecodeError:
                pass

        names = _parse_names_block(text)
        if names:
            entry["names"] = names

        extras = _parse_extras_list(text)
        if extras:
            entry["allowedExtraOptionProductIds"] = extras
    return by_product


def _parse_roll_extras_list(text: str) -> list[str] | None:
    match = re.search(r"const ROLL_LEGACY_EXTRAS = \[([\s\S]*?)\];", text)
    if not match:
        return None
    return re.findall(r'"([^"]+)"', match.group(1))


def _parse_legacy_product_id(text: str) -> str | None:
    for pattern in (
        r'legacyUrl\s*=\s*"[^"]*-p(\d+)',
        r"Source:\s*https?://[^\n\"']+-p(\d+)",
    ):
        legacy_match = re.search(pattern, text)
        if legacy_match:
            return legacy_match.group(1)
    return None


def _parse_image_path(text: str) -> str | None:
    match = re.search(r'imagePath:\s*"([^"]+)"', text)
    return match.group(1) if match else None


def load_roll_legacy_id_mapping() -> dict[str, str]:
    mapping: dict[str, str] = {}
    patterns = (
        "migrate-create-roll-*.mongosh.js",
        "migrate-update-roll-*.mongosh.js",
    )
    paths: list[Path] = []
    for pattern in patterns:
        paths.extend(MIGRATIONS_DIR.glob(pattern))
    for path in sorted(paths):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        legacy_id = _parse_legacy_product_id(text)
        if pid_match and legacy_id:
            mapping[legacy_id] = pid_match.group(1)
    return mapping


def load_sync_legacy_roll_names() -> dict[str, dict[str, str]]:
    """Parse names from sync-legacy-rolls-catalog.mongosh.js patches."""
    path = MIGRATIONS_DIR / "sync-legacy-rolls-catalog.mongosh.js"
    if not path.exists():
        return {}
    text = path.read_text(encoding="utf-8")
    out: dict[str, dict[str, str]] = {}
    for m in re.finditer(
        r'const id = "(roll_[^"]+)";[\s\S]*?"names": (\{[^}]+\})',
        text,
    ):
        product_id = m.group(1)
        try:
            names = json.loads(_js_object_to_json(m.group(2)))
        except json.JSONDecodeError:
            continue
        if isinstance(names, dict):
            out[product_id] = {
                k: v.strip() for k, v in names.items() if isinstance(v, str) and v.strip()
            }
    return out


def load_roll_migrations_by_product() -> dict[str, dict[str, Any]]:
    """Load descriptions, names, extras, imagePath from roll migrations."""
    by_product: dict[str, dict[str, Any]] = {}
    patterns = (
        "migrate-create-roll-*.mongosh.js",
        "migrate-update-roll-*.mongosh.js",
    )
    paths: list[Path] = []
    for pattern in patterns:
        paths.extend(MIGRATIONS_DIR.glob(pattern))
    for path in sorted(paths):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        if not pid_match:
            continue
        product_id = pid_match.group(1)
        entry = by_product.setdefault(product_id, {})

        detail_block = _extract_detail_text_block(text)
        if detail_block:
            try:
                entry["descriptions"] = json.loads(_js_object_to_json(detail_block))
            except json.JSONDecodeError:
                pass

        names = _parse_names_block(text)
        if names:
            entry["names"] = names

        extras = _parse_roll_extras_list(text)
        if extras:
            entry["allowedExtraOptionProductIds"] = extras

        image_path = _parse_image_path(text)
        if image_path:
            entry["imagePath"] = image_path
    return by_product


def _extract_sushi_catalog_block(text: str) -> str | None:
    return _extract_named_object_block(text, "SUSHI_CATALOG_BY_PRODUCT")


def load_sushi_legacy_id_mapping() -> dict[str, str]:
    return {
        "972": "sushi_tuna",
        "119": "sushi_salmon",
        "606": "sushi_tigerShrimp",
        "123": "sushi_eel",
    }


def load_sushi_migrations_by_product() -> dict[str, dict[str, Any]]:
    by_product: dict[str, dict[str, Any]] = {}
    catalog_path = MIGRATIONS_DIR / "migrate-update-sushi-catalog.mongosh.js"
    if catalog_path.exists():
        text = catalog_path.read_text(encoding="utf-8")
        block = _extract_sushi_catalog_block(text)
        if block:
            try:
                catalog = json.loads(_js_object_to_json(block))
                if isinstance(catalog, dict):
                    for product_id, entry in catalog.items():
                        if isinstance(entry, dict):
                            by_product[product_id] = {
                                "names": entry.get("names", {}),
                                "descriptions": entry.get("descriptions", {}),
                                "weightGrams": entry.get("weightGrams"),
                                "priceCents": entry.get("priceCents"),
                                "imagePath": entry.get("imagePath"),
                                "allowedExtraOptionProductIds": [],
                            }
            except json.JSONDecodeError:
                pass
    return by_product


def _parse_burger_extras_list(text: str) -> list[str] | None:
    match = re.search(r"const BURGER_LEGACY_EXTRAS = \[([\s\S]*?)\];", text)
    if not match:
        return None
    return re.findall(r'"([^"]+)"', match.group(1))


def load_burger_legacy_id_mapping() -> dict[str, str]:
    mapping: dict[str, str] = {}
    for path in sorted(MIGRATIONS_DIR.glob("migrate-update-burger-*.mongosh.js")):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        legacy_id = _parse_legacy_product_id(text)
        if pid_match and legacy_id:
            mapping[legacy_id] = pid_match.group(1)
    return mapping


def load_burger_migrations_by_product() -> dict[str, dict[str, Any]]:
    """Load descriptions, names, extras, imagePath from burger migrations."""
    by_product: dict[str, dict[str, Any]] = {}
    for path in sorted(MIGRATIONS_DIR.glob("migrate-update-burger-*.mongosh.js")):
        text = path.read_text(encoding="utf-8")
        pid_match = re.search(r'const productId = "([^"]+)"', text)
        if not pid_match:
            continue
        product_id = pid_match.group(1)
        entry = by_product.setdefault(product_id, {})

        detail_block = _extract_detail_text_block(text)
        if detail_block:
            try:
                entry["descriptions"] = json.loads(_js_object_to_json(detail_block))
            except json.JSONDecodeError:
                pass

        names = _parse_names_block(text)
        if names:
            entry["names"] = names

        extras = _parse_burger_extras_list(text)
        if extras:
            entry["allowedExtraOptionProductIds"] = extras

        image_path = _parse_image_path(text)
        if image_path:
            entry["imagePath"] = image_path

        weight_match = re.search(r"weightGrams:\s*(\d+)", text)
        if weight_match:
            entry["weightGrams"] = int(weight_match.group(1))

        price_match = re.search(r'priceCents:\s*NumberLong\("(\d+)"\)', text)
        if price_match:
            entry["priceCents"] = int(price_match.group(1))
    return by_product
