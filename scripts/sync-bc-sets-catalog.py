#!/usr/bin/env python3
"""Sync BC (Bila Tserkva) legacy OpenCart sets 1:1 into Mongo + catalog JSON.

Usage:
  python3 scripts/sync-bc-sets-catalog.py              # dry-run summary
  python3 scripts/sync-bc-sets-catalog.py --apply      # write Mongo + resources
"""
from __future__ import annotations

import argparse
import html
import json
import re
import subprocess
import urllib.request
from pathlib import Path
from urllib.parse import unquote, urlparse

ROOT = Path(__file__).resolve().parent.parent
SCRIPTS = ROOT / "scripts"
RES = ROOT / "src/main/resources"
UI_SETS_DIR = Path("/Users/s4mdeveloper/git/sushiboss_ui/public/images/products/sets")
MAP_PATH = SCRIPTS / "bc-sets-legacy-id-map.json"
FILTER_TAGS_PATH = SCRIPTS / "bc-sets-filter-tags.json"
FILTER_TAGS_RES_PATH = RES / "bc-sets-filter-tags.json"
BC_FILTER_PAGES = {
    "sets_0_5_kg": "/seti/seti-0-5-kg-c57c71/",
    "sets_1_kg": "/seti/seti-1-kg-c57c72/",
    "sets_1_5_2_kg": "/seti/seti-1-5-2-kg-c57c73/",
    "sets_baked": "/seti/seti-zapecheni-c57c74/",
}
NAMES_PATH = RES / "shop-product-names.json"
DESC_PATH = RES / "shop-product-descriptions.json"
SET_MAP_PATH = RES / "set-content-map.json"
SET_ITEM_NAMES_PATH = RES / "shop-set-item-names.json"
MONGO_URI = "mongodb://127.0.0.1:27017/sushiboss"

LOCALES = ["uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl"]

PROMO_RE = re.compile(
    r"(Акційна пропозиція|акція|Важливо:|У разі відключення).*$",
    re.I | re.S,
)
ROLL_SPLIT_RE = re.compile(r"(?=рол\s)", re.I)
QTY_RE = re.compile(r"(\d+)\s*шт\s*$", re.I)
BOGUS_KEY_RE = re.compile(r"^o[A-Z]")


def fetch(url: str, retries: int = 4) -> str:
    last_err: Exception | None = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=60) as resp:
                return resp.read().decode("utf-8", "replace")
        except Exception as exc:  # noqa: BLE001
            last_err = exc
            if attempt + 1 < retries:
                continue
    raise RuntimeError(f"GET failed for {url}: {last_err}") from last_err


def scrape_product(base_url: str, legacy_id: str) -> dict:
    url = f"{base_url}/index.php?route=product/product&product_id={legacy_id}"
    page = fetch(url)
    h1 = re.search(r"<h1[^>]*>([^<]+)", page)
    title = html.unescape(h1.group(1).strip()) if h1 else ""
    weight_m = re.search(r'"weight":"([^"]+)"', page)
    weight = int(float(weight_m.group(1))) if weight_m else None
    price_m = re.search(r'"price":"([^"]+)"', page)
    special_m = re.search(r'"special":"([^"]+)"', page)
    list_price = float(price_m.group(1)) if price_m else None
    special = float(special_m.group(1)) if special_m else None
    if special is not None and list_price is not None:
        price_cents = int(round(special * 100))
        compare_cents = int(round(list_price * 100))
    elif list_price is not None:
        price_cents = int(round(list_price * 100))
        compare_cents = None
    else:
        price_cents = compare_cents = None

    ld_desc = ""
    for m in re.finditer(r'<script type="application/ld\+json">([\s\S]*?)</script>', page):
        try:
            data = json.loads(m.group(1))
        except json.JSONDecodeError:
            continue
        if data.get("@type") == "Product":
            ld_desc = data.get("description") or ""
            if not title:
                title = data.get("name") or title
    new_flag = bool(re.search(r"\bNEW\b|us-module-sticker-new", page, re.I))

    slug_m = re.search(
        rf'href="https?://[^"]+/([^"/]+)-p{legacy_id}c\d+/"',
        page,
        re.I,
    )
    slug = slug_m.group(1) if slug_m else f"set-legacy-{legacy_id}"
    image_url = extract_image_url(page, base_url)

    return {
        "legacyId": legacy_id,
        "title": title,
        "weightGrams": weight,
        "priceCents": price_cents,
        "compareAtCents": compare_cents,
        "ldDescription": html.unescape(ld_desc),
        "slug": slug,
        "newProduct": new_flag,
        "sourceUrl": url,
        "imageUrl": image_url,
    }


def extract_image_url(page: str, base_url: str) -> str | None:
    patterns = [
        r'class="thumbnail"[^>]*href="([^"]+image/cache/catalog[^"]+)"',
        r'"image"\s*:\s*"(https?://[^"]+image/cache/catalog[^"]+)"',
        r'data-srcset="(https?://[^"]+500x500[^"]*)"',
        r'srcset="(https?://[^"]+500x500[^"]*)"',
        r'src="(https?://[^"]+image/cache/catalog[^"]+500x500[^"]*)"',
    ]
    for pat in patterns:
        m = re.search(pat, page, re.I)
        if not m:
            continue
        raw = m.group(1).split(",")[0].strip().split(" ")[0]
        if raw.startswith("//"):
            raw = "https:" + raw
        elif raw.startswith("/"):
            raw = base_url.rstrip("/") + raw
        elif not raw.startswith("http"):
            continue
        return raw
    return None


def normalize_set_image_bytes(data: bytes, dest: Path) -> bool:
    """Legacy BC often serves PNG; Next.js image optimizer rejects PNG bytes under a .jpg path."""
    if len(data) < 500:
        return False
    is_jpeg = data[:3] == b"\xff\xd8\xff"
    is_png = data[:8] == b"\x89PNG\r\n\x1a\n"
    if is_jpeg:
        dest.write_bytes(data)
        return True
    if is_png:
        try:
            from PIL import Image
            import io

            with Image.open(io.BytesIO(data)) as img:
                rgb = img.convert("RGB")
                rgb.save(dest, format="JPEG", quality=90, optimize=True)
            return dest.stat().st_size >= 500
        except ImportError:
            pass
        try:
            tmp = dest.with_suffix(".png")
            tmp.write_bytes(data)
            import subprocess

            subprocess.run(
                ["sips", "-s", "format", "jpeg", str(tmp), "--out", str(dest)],
                check=True,
                capture_output=True,
            )
            tmp.unlink(missing_ok=True)
            return dest.stat().st_size >= 500
        except (OSError, subprocess.CalledProcessError):
            dest.write_bytes(data)
            return True
    dest.write_bytes(data)
    return True


def download_binary(url: str, dest: Path) -> bool:
    dest.parent.mkdir(parents=True, exist_ok=True)
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=90) as resp:
        data = resp.read()
    return normalize_set_image_bytes(data, dest)


def parse_composition_lines(ld_description: str) -> list[str]:
    text = PROMO_RE.sub("", ld_description or "").strip()
    text = html.unescape(text)
    text = re.sub(r"(\d\s*шт)(?=рол)", r"\1\n", text, flags=re.I)
    text = re.sub(r"([а-яіїєґ])(?=рол\s)", r"\1\n", text, flags=re.I)
    parts = ROLL_SPLIT_RE.split(text)
    lines: list[str] = []
    for part in parts:
        line = re.sub(r"\s+", " ", part).strip()
        if not line:
            continue
        if not re.match(r"^рол\b", line, re.I):
            continue
        if line[0].islower():
            line = "Р" + line[1:]
        lines.append(line)
    return lines


def sides_footer(soy: int, ginger: int, wasabi: int, chopsticks: int | None) -> str:
    chunks = [
        f"Соєвий соус — {soy} шт",
        f"Маринований імбир — {ginger} шт",
        f"Васабі — {wasabi} шт",
    ]
    extra = f"Палички — {chopsticks} шт, " if chopsticks else ""
    return f"\n\nДодатково: {extra}{', '.join(chunks)}"


def build_description_uk(comp_lines: list[str], existing_doc: dict | None) -> str:
    body = "\n".join(comp_lines)
    sides = {"soy": 2, "ginger": 2, "wasabi": 2}
    chopsticks = None
    if existing_doc:
        sc = existing_doc.get("setContent") or {}
        if sc.get("sides"):
            sides = sc["sides"]
        chopsticks = sc.get("chopsticksCount")
    return body + sides_footer(sides["soy"], sides["ginger"], sides["wasabi"], chopsticks)


def image_path(mongo_id: str, slug: str) -> str:
    tail = mongo_id[4:] if mongo_id.startswith("set_") else mongo_id
    snake = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", tail)
    snake = re.sub(r"[^a-z0-9]+", "_", snake.lower()).strip("_")
    if not snake:
        snake = re.sub(r"[^a-z0-9]+", "_", slug.lower()).strip("_")
    return f"/images/products/sets/{snake}.jpg"


def mongosh_eval(js: str) -> str:
    return subprocess.check_output(
        ["mongosh", "--quiet", MONGO_URI, "--eval", js],
        text=True,
    ).strip()


def mongo_load_sets() -> dict[str, dict]:
    raw = mongosh_eval(
        "JSON.stringify(db.shop_products.find({category:'sets'}).toArray())"
    )
    return {row["_id"]: row for row in json.loads(raw)}


def update_names(names: dict, product_id: str, title_uk: str, existing: dict | None) -> None:
    prev = names.get(product_id) or (existing or {}).get("names") or {}
    entry = dict(prev)
    entry["uk"] = title_uk
    if not entry.get("ru"):
        entry["ru"] = title_uk
    for loc in LOCALES:
        entry.setdefault(loc, entry.get("en") or entry.get("cs") or title_uk)
    names[product_id] = entry


def update_descriptions(desc: dict, product_id: str, text_uk: str, existing: dict | None) -> None:
    prev = desc.get(product_id) or (existing or {}).get("descriptions") or {}
    entry = dict(prev)
    entry["uk"] = text_uk
    entry.setdefault("ru", text_uk)
    for loc in LOCALES:
        if loc not in ("uk", "ru"):
            entry.setdefault(loc, entry.get("en") or entry.get("cs") or text_uk)
    desc[product_id] = entry


def parse_line_qty(line: str) -> tuple[str, int | None]:
    line = line.strip()
    m = QTY_RE.search(line)
    if m:
        return line[: m.start()].strip(), int(m.group(1))
    return line, None


def bc_catalog_key(legacy_id: str, index: int) -> str:
    return f"bc{legacy_id}_{index}"


def map_needs_bc_rebuild(existing_map: dict | None) -> bool:
    if not existing_map or not existing_map.get("items"):
        return True
    for item in existing_map["items"]:
        key = item.get("catalogKey") or ""
        if BOGUS_KEY_RE.match(key):
            return True
    return False


def build_set_map_from_bc(
    legacy_id: str,
    comp_lines: list[str],
    existing_map: dict | None,
    set_item_names: dict,
) -> dict | None:
    if not comp_lines:
        return None
    prev = existing_map or {}
    items: list[dict] = []
    for index, line in enumerate(comp_lines):
        label, qty = parse_line_qty(line)
        key = bc_catalog_key(legacy_id, index)
        item: dict = {"catalogKey": key}
        if qty is not None:
            item["quantity"] = qty
        items.append(item)
        names = dict(set_item_names.get(key) or {})
        names["uk"] = label
        names.setdefault("ru", label)
        for loc in LOCALES:
            names.setdefault(loc, names.get("en") or names.get("cs") or label)
        set_item_names[key] = names

    rec: dict = {
        "items": items,
        "sides": prev.get("sides") or {"soy": 2, "ginger": 2, "wasabi": 2},
    }
    if prev.get("chopsticksCount") is not None:
        rec["chopsticksCount"] = prev["chopsticksCount"]
    if prev.get("pieceCount") is not None:
        rec["pieceCount"] = prev["pieceCount"]
    return rec


def legacy_product_ids_from_listing_html(html: str) -> set[str]:
    ids = set(re.findall(r"-p(\d+)c57c\d+/", html))
    for m in re.finditer(r'"product_id"\s*:\s*"?(\d+)"?', html):
        ids.add(m.group(1))
    return ids


def scrape_bc_set_filter_tags(
    base_url: str, legacy_to_mongo: dict[str, str]
) -> dict[str, list[str]]:
    """Membership of bc.sushiboss.od.ua set subcategory pages (c57c71–c74)."""
    catalog_ids = sorted(set(legacy_to_mongo.values()))
    by_mongo: dict[str, list[str]] = {mid: [] for mid in catalog_ids}
    base = base_url.rstrip("/")
    for tag, path in BC_FILTER_PAGES.items():
        html = fetch(f"{base}{path}")
        for legacy_id in legacy_product_ids_from_listing_html(html):
            mongo_id = legacy_to_mongo.get(legacy_id)
            if not mongo_id:
                continue
            tags = by_mongo[mongo_id]
            if tag not in tags:
                tags.append(tag)
    return by_mongo


def write_bc_filter_tags_file(
    by_mongo: dict[str, list[str]], catalog_ids: list[str]
) -> None:
    doc = {
        "source": f"{MAP_PATH.parent.name}/bc.sushiboss.od.ua/seti/",
        "catalogProductIds": catalog_ids,
        "filterTagsByProductId": {mid: by_mongo.get(mid, []) for mid in catalog_ids},
    }
    text = json.dumps(doc, ensure_ascii=False, indent=2) + "\n"
    FILTER_TAGS_PATH.write_text(text, encoding="utf-8")
    FILTER_TAGS_RES_PATH.write_text(text, encoding="utf-8")
    for tag in BC_FILTER_PAGES:
        count = sum(1 for tags in by_mongo.values() if tag in tags)
        print(f"  filter {tag}: {count} sets")


def local_image_file(mongo_id: str) -> str:
    tail = mongo_id[4:] if mongo_id.startswith("set_") else mongo_id
    snake = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", tail)
    snake = re.sub(r"[^a-z0-9]+", "_", snake.lower()).strip("_")
    return f"{snake}.jpg"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply", action="store_true")
    parser.add_argument(
        "--skip-scrape",
        action="store_true",
        help="Use bc-sets-scrape-cache.json only (still fetches images on --apply)",
    )
    args = parser.parse_args()

    cfg = json.loads(MAP_PATH.read_text(encoding="utf-8"))
    base = cfg["baseUrl"].rstrip("/")
    order: list[str] = cfg["listingOrder"]
    legacy_to_mongo: dict[str, str] = cfg["mongoByLegacyId"]

    mongo_by_id = mongo_load_sets()
    names = json.loads(NAMES_PATH.read_text(encoding="utf-8"))
    descriptions = json.loads(DESC_PATH.read_text(encoding="utf-8"))
    set_map = json.loads(SET_MAP_PATH.read_text(encoding="utf-8"))
    set_item_names = json.loads(SET_ITEM_NAMES_PATH.read_text(encoding="utf-8"))

    cache_path = SCRIPTS / "bc-sets-scrape-cache.json"
    scraped: dict[str, dict] = {}
    if cache_path.exists():
        scraped = json.loads(cache_path.read_text(encoding="utf-8"))
    for legacy_id in order:
        if args.skip_scrape and legacy_id in scraped:
            row = scraped[legacy_id]
        else:
            row = scrape_product(base, legacy_id)
            scraped[legacy_id] = row
            cache_path.write_text(
                json.dumps(scraped, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
            )
        print(f"  [{legacy_id}] {row['title']} {row.get('weightGrams')}g")

    mongo_ids_in_catalog = {legacy_to_mongo[lid] for lid in order}
    patches: list[dict] = []

    for sort_idx, legacy_id in enumerate(order):
        mongo_id = legacy_to_mongo[legacy_id]
        row = scraped[legacy_id]
        existing = mongo_by_id.get(mongo_id)
        comp = parse_composition_lines(row["ldDescription"])
        desc_uk = build_description_uk(comp, existing)

        update_names(names, mongo_id, row["title"], existing)
        update_descriptions(descriptions, mongo_id, desc_uk, existing)

        prev_map = set_map.get(mongo_id)
        map_entry = (
            build_set_map_from_bc(legacy_id, comp, prev_map, set_item_names)
            if comp
            else prev_map
        )
        if map_entry:
            set_map[mongo_id] = map_entry

        img_file = local_image_file(mongo_id)
        image_path_value = f"/images/products/sets/{img_file}"
        if args.apply:
            image_url = row.get("imageUrl")
            if not image_url:
                page = fetch(
                    f"{base}/index.php?route=product/product&product_id={legacy_id}"
                )
                image_url = extract_image_url(page, base)
            if image_url:
                dest = UI_SETS_DIR / img_file
                if download_binary(image_url, dest):
                    print(f"    image -> {dest.name}")

        patch = {
            "_id": mongo_id,
            "category": "sets",
            "allCities": True,
            "cityIds": [],
            "names": names[mongo_id],
            "descriptions": descriptions[mongo_id],
            "ingredients": (existing or {}).get("ingredients") or {},
            "allowedExtraOptionProductIds": (existing or {}).get("allowedExtraOptionProductIds")
            or ["*"],
            "weightGrams": row["weightGrams"],
            "priceCents": row["priceCents"],
            "compareAtCents": row["compareAtCents"],
            "imagePath": image_path_value,
            "active": True,
            "newProduct": row["newProduct"],
            "sortOrder": sort_idx,
            "legacyOpenCartId": legacy_id,
            "_class": "com.panasiuk.pidkati.model.shop.ShopProduct",
        }
        patches.append(patch)

    deactivated = []
    for pid, doc in mongo_by_id.items():
        if pid not in mongo_ids_in_catalog and doc.get("active"):
            deactivated.append(pid)

    print(f"\nCatalog sets: {len(patches)} active (BC legacy)")
    print(f"Deactivate {len(deactivated)} sets not on BC menu")

    catalog_ids = sorted(mongo_ids_in_catalog)
    filter_tags = scrape_bc_set_filter_tags(base, legacy_to_mongo)
    print(f"\nBC filter tags for {len(catalog_ids)} catalog SKUs")
    for tag in BC_FILTER_PAGES:
        count = sum(1 for tags in filter_tags.values() if tag in tags)
        print(f"  filter {tag}: {count} sets (BC legacy)")

    if not args.apply:
        print("\nDry run — pass --apply to write Mongo + JSON resources")
        return 0

    write_bc_filter_tags_file(filter_tags, catalog_ids)

    content_payload = {
        mid: set_map[mid] for mid in mongo_ids_in_catalog if mid in set_map
    }
    payload = json.dumps(
        {
            "patches": patches,
            "deactivate": deactivated,
            "setContent": content_payload,
        },
        ensure_ascii=False,
    )
    js = f"""
const payload = {payload};
const col = db.getCollection("shop_products");
let upserted = 0;
for (const patch of payload.patches) {{
  const id = patch._id;
  const {{ _id, ...fields }} = patch;
  const existing = col.findOne({{ _id: id }});
  if (existing) {{
    col.updateOne({{ _id: id }}, {{ $set: fields }});
  }} else {{
    col.insertOne(Object.assign({{ _id: id }}, fields));
  }}
  upserted++;
}}
let off = 0;
for (const id of payload.deactivate) {{
  col.updateOne({{ _id: id }}, {{ $set: {{ active: false }} }});
  off++;
}}
let content = 0;
for (const [id, body] of Object.entries(payload.setContent || {{}})) {{
  col.updateOne({{ _id: id }}, {{ $set: {{ setContent: body }} }});
  content++;
}}
print("upserted=" + upserted + " deactivated=" + off + " setContent=" + content);
"""
    print(mongosh_eval(js))

    NAMES_PATH.write_text(json.dumps(names, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    DESC_PATH.write_text(
        json.dumps(descriptions, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    SET_MAP_PATH.write_text(
        json.dumps(set_map, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    SET_ITEM_NAMES_PATH.write_text(
        json.dumps(set_item_names, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(
        f"Updated {NAMES_PATH.name}, {DESC_PATH.name}, {SET_MAP_PATH.name}, "
        f"{SET_ITEM_NAMES_PATH.name}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
