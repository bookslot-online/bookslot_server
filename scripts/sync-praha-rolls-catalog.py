#!/usr/bin/env python3
"""Sync Prague legacy rolls (praha.sushiboss.cz) into Mongo + praha-rolls-filter-tags.json.

Usage:
  python3 scripts/sync-praha-rolls-catalog.py
  python3 scripts/sync-praha-rolls-catalog.py --apply
"""
from __future__ import annotations

import argparse
import html
import json
import re
import subprocess
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPTS = ROOT / "scripts"
RES = ROOT / "src/main/resources"
UI_ROLLS_DIR = Path("/Users/s4mdeveloper/git/sushiboss_ui/public/images/products/rolls")
MAP_PATH = SCRIPTS / "praha-rolls-legacy-id-map.json"
FILTER_TAGS_PATH = SCRIPTS / "praha-rolls-filter-tags.json"
FILTER_TAGS_RES_PATH = RES / "praha-rolls-filter-tags.json"
NAMES_PATH = RES / "shop-product-names.json"
DESC_PATH = RES / "shop-product-descriptions.json"
MONGO_URI = "mongodb://127.0.0.1:27017/sushiboss"

PRAHA_FILTER_PAGES = {
    "rolls_promo_99": "/rolly-za-99-kc-c207/",
    "rolls_philadelphia": "/rolly/rolly-filadel-fiya-c18c77/",
    "rolls_california": "/rolly/rolly-kaliforniya-c18c196/",
    "rolls_baked": "/rolly/zapechennye-rolly-c18c25/",
    "rolls_tempura": "/rolly/rolly-tempura-c18c86/",
    "rolls_maki": "/rolly/rolly-maki-c18c76/",
    "rolls_futomaki": "/rolly/rolly-futomaki-c18c197/",
}

ROLL_LEGACY_EXTRAS = [
    "extra_sushiSet",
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

LOCALES = ["uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl"]


def fetch(url: str, retries: int = 4) -> str:
    last_err: Exception | None = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=60) as resp:
                return resp.read().decode("utf-8", "replace")
        except Exception as exc:  # noqa: BLE001
            last_err = exc
    raise RuntimeError(f"GET failed for {url}: {last_err}") from last_err


def mongosh_eval(js: str) -> str:
    return subprocess.check_output(
        ["mongosh", "--quiet", MONGO_URI, "--eval", js],
        text=True,
    ).strip()


def mongo_load_rolls() -> dict[str, dict]:
    raw = mongosh_eval(
        "JSON.stringify(db.shop_products.find({category:'rolls'}).toArray())"
    )
    return {row["_id"]: row for row in json.loads(raw)}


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

    desc_cs = ""
    for m in re.finditer(r'<script type="application/ld\+json">([\s\S]*?)</script>', page):
        try:
            data = json.loads(m.group(1))
        except json.JSONDecodeError:
            continue
        if data.get("@type") == "Product":
            desc_cs = data.get("description") or desc_cs
            if not title:
                title = data.get("name") or title
    # Product pages often match unrelated "new" markup — listing cards are authoritative.
    new_flag = False
    image_url = extract_image_url(page, base_url)
    return {
        "legacyId": legacy_id,
        "title": title,
        "weightGrams": weight,
        "priceCents": price_cents,
        "compareAtCents": compare_cents,
        "descriptionCs": html.unescape(desc_cs),
        "newProduct": new_flag,
        "imageUrl": image_url,
    }


def extract_image_url(page: str, base_url: str) -> str | None:
    patterns = [
        r'class="thumbnail"[^>]*href="([^"]+image/cache/catalog[^"]+)"',
        r'"image"\s*:\s*"(https?://[^"]+image/cache/catalog[^"]+)"',
        r'src="(https?://[^"]+image/cache/catalog[^"]+\.(?:jpg|jpeg|png)[^"]*)"',
    ]
    for pattern in patterns:
        m = re.search(pattern, page, re.I)
        if m:
            url = m.group(1).replace("&amp;", "&")
            if url.startswith("/"):
                return base_url.rstrip("/") + url
            return url
    return None


def normalize_roll_image_bytes(data: bytes, dest: Path) -> bool:
    """Legacy Prague often serves PNG; Next.js image optimizer rejects PNG bytes under a .jpg path."""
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
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        data = urllib.request.urlopen(req, timeout=90).read()
        dest.parent.mkdir(parents=True, exist_ok=True)
        return normalize_roll_image_bytes(data, dest)
    except Exception as exc:  # noqa: BLE001
        print(f"    image download failed: {exc}")
        return False


def listing_novinka_legacy_ids(base: str) -> set[str]:
    """OpenCart «Новинка» sticker on category cards only (not sitewide NEW noise)."""
    novinka: set[str] = set()
    for page in (1, 2, 3):
        url = f"{base}/rolly-c18/" if page == 1 else f"{base}/rolly-c18/?page={page}"
        html_body = fetch(url)
        positions = [
            (m.start(), m.group(1)) for m in re.finditer(r"ee_product\.click\('(\d+)'", html_body)
        ]
        for i, (pos, legacy_id) in enumerate(positions):
            start = positions[i - 1][0] if i > 0 else max(0, pos - 8000)
            chunk = html_body[start : pos + 300]
            if "Новинка" in chunk or "sticker-new" in chunk:
                novinka.add(legacy_id)
    return novinka


def listing_order(base: str) -> list[str]:
    order: list[str] = []
    seen: set[str] = set()
    for page in (1, 2, 3):
        url = f"{base}/rolly-c18/" if page == 1 else f"{base}/rolly-c18/?page={page}"
        html_body = fetch(url)
        for m in re.finditer(r"ee_product\.click\('(\d+)'", html_body):
            lid = m.group(1)
            if lid not in seen:
                seen.add(lid)
                order.append(lid)
    return order


def legacy_ids_from_html(html_body: str) -> set[str]:
    ids = set(re.findall(r"ee_product\.click\('(\d+)'", html_body))
    ids.update(re.findall(r"-p(\d+)c(?:18|207)", html_body))
    return ids


def scrape_roll_filter_tags(
    base_url: str, legacy_to_mongo: dict[str, str]
) -> dict[str, list[str]]:
    catalog_ids = sorted(set(legacy_to_mongo.values()))
    by_mongo: dict[str, list[str]] = {mid: [] for mid in catalog_ids}
    base = base_url.rstrip("/")
    for tag, path in PRAHA_FILTER_PAGES.items():
        for page in range(1, 6):
            url = f"{base}{path}" if page == 1 else f"{base}{path}?page={page}"
            try:
                html_body = fetch(url)
            except Exception:
                break
            found = legacy_ids_from_html(html_body)
            if not found and page > 1:
                break
            for legacy_id in found:
                mongo_id = legacy_to_mongo.get(legacy_id)
                if not mongo_id:
                    continue
                tags = by_mongo[mongo_id]
                if tag not in tags:
                    tags.append(tag)
    return by_mongo


def write_filter_tags_file(by_mongo: dict[str, list[str]], catalog_ids: list[str]) -> None:
    doc = {
        "source": "https://praha.sushiboss.cz/rolly-c18/",
        "catalogProductIds": catalog_ids,
        "filterTagsByProductId": {mid: by_mongo.get(mid, []) for mid in catalog_ids},
    }
    text = json.dumps(doc, ensure_ascii=False, indent=2) + "\n"
    FILTER_TAGS_PATH.write_text(text, encoding="utf-8")
    FILTER_TAGS_RES_PATH.write_text(text, encoding="utf-8")
    for tag in PRAHA_FILTER_PAGES:
        count = sum(1 for tags in by_mongo.values() if tag in tags)
        print(f"  filter {tag}: {count} rolls")


def load_roll_image_paths() -> dict[str, str]:
    """Stable /public paths from migrate-create-roll*.mongosh.js (survives next start without rebuild)."""
    out: dict[str, str] = {}
    for f in SCRIPTS.joinpath("migrations").glob("migrate-create-roll*.mongosh.js"):
        text = f.read_text(encoding="utf-8", errors="ignore")
        pid = re.search(r'const productId = "([^"]+)"', text)
        img = re.search(r'imagePath:\s*"([^"]+)"', text) or re.search(r'"imagePath": "([^"]+)"', text)
        if pid and img and pid.group(1).startswith("roll_"):
            out[pid.group(1)] = img.group(1)
    sync = SCRIPTS.joinpath("migrations/sync-legacy-rolls-catalog.mongosh.js").read_text(
        encoding="utf-8", errors="ignore"
    )
    for m in re.finditer(r'const id = "(roll_[^"]+)";[\s\S]*?"imagePath": "([^"]+)"', sync):
        out.setdefault(m.group(1), m.group(2))
    return out


def roll_image_path(mongo_id: str, legacy_paths: dict[str, str]) -> str:
    if mongo_id in legacy_paths:
        return legacy_paths[mongo_id]
    tail = mongo_id[5:] if mongo_id.startswith("roll_") else mongo_id
    snake = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", tail)
    snake = re.sub(r"[^a-z0-9]+", "_", snake.lower()).strip("_")
    name = f"roll_{snake}.jpg" if not snake.startswith("roll_") else f"{snake}.jpg"
    return f"/images/products/rolls/{name}"


def merge_names(names: dict, product_id: str, title_cs: str, existing: dict | None) -> None:
    prev = names.get(product_id) or (existing or {}).get("names") or {}
    row = dict(prev)
    row["cs"] = title_cs or prev.get("cs") or product_id
    names[product_id] = {loc: row.get(loc) or row["cs"] for loc in LOCALES}


def merge_descriptions(desc: dict, product_id: str, cs_text: str, existing: dict | None) -> None:
    if not cs_text.strip():
        return
    prev = desc.get(product_id) or (existing or {}).get("descriptions") or {}
    row = dict(prev)
    row["cs"] = cs_text.strip()
    for loc in LOCALES:
        if loc not in row or not row[loc]:
            row[loc] = row["cs"]
    desc[product_id] = row


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()

    cfg = json.loads(MAP_PATH.read_text(encoding="utf-8"))
    base = cfg["baseUrl"].rstrip("/")
    legacy_to_mongo: dict[str, str] = cfg["mongoByLegacyId"]

    order = listing_order(base)
    novinka_legacy_ids = listing_novinka_legacy_ids(base)
    cfg["listingOrder"] = order
    MAP_PATH.write_text(json.dumps(cfg, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    mongo_by_id = mongo_load_rolls()
    legacy_image_paths = load_roll_image_paths()
    names = json.loads(NAMES_PATH.read_text(encoding="utf-8"))
    descriptions = json.loads(DESC_PATH.read_text(encoding="utf-8"))

    catalog_legacy = [lid for lid in order if lid in legacy_to_mongo]
    missing_map = [lid for lid in order if lid not in legacy_to_mongo]
    if missing_map:
        print("ERROR: unmapped legacy ids on listing:", missing_map)
        return 1

    mongo_ids_in_catalog = {legacy_to_mongo[lid] for lid in catalog_legacy}
    patches: list[dict] = []

    cache_path = SCRIPTS / "praha-rolls-scrape-cache.json"
    scraped: dict[str, dict] = {}
    if cache_path.exists():
        scraped = json.loads(cache_path.read_text(encoding="utf-8"))

    for sort_idx, legacy_id in enumerate(catalog_legacy):
        if legacy_id not in scraped:
            row = scrape_product(base, legacy_id)
            scraped[legacy_id] = row
            cache_path.write_text(
                json.dumps(scraped, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
            )
        else:
            row = scraped[legacy_id]
        row["newProduct"] = legacy_id in novinka_legacy_ids
        scraped[legacy_id] = row
        mongo_id = legacy_to_mongo[legacy_id]
        existing = mongo_by_id.get(mongo_id)
        merge_names(names, mongo_id, row["title"], existing)
        merge_descriptions(descriptions, mongo_id, row.get("descriptionCs") or "", existing)

        image_path = roll_image_path(mongo_id, legacy_image_paths)
        img_file = Path(image_path).name
        if args.apply and row.get("imageUrl"):
            dest = UI_ROLLS_DIR / img_file
            if download_binary(row["imageUrl"], dest):
                print(f"    image -> {dest.name}")

        patch = {
            "_id": mongo_id,
            "category": "rolls",
            "allCities": True,
            "cityIds": [],
            "names": names[mongo_id],
            "descriptions": descriptions.get(mongo_id, {}),
            "ingredients": (existing or {}).get("ingredients") or {},
            "allowedExtraOptionProductIds": (existing or {}).get("allowedExtraOptionProductIds")
            or ROLL_LEGACY_EXTRAS,
            "weightGrams": row["weightGrams"],
            "priceCents": row["priceCents"],
            "compareAtCents": row.get("compareAtCents"),
            "imagePath": image_path,
            "active": True,
            "newProduct": row.get("newProduct", False),
            "sortOrder": sort_idx,
            "legacyOpenCartId": legacy_id,
            "_class": "com.panasiuk.pidkati.model.shop.ShopProduct",
        }
        patches.append(patch)
        print(f"  [{legacy_id}] {mongo_id} {row['title']} {row.get('weightGrams')}g")

    deactivated: list[str] = []
    for pid, doc in mongo_by_id.items():
        if pid not in mongo_ids_in_catalog and doc.get("active"):
            deactivated.append(pid)

    catalog_ids = sorted(mongo_ids_in_catalog)
    filter_tags = scrape_roll_filter_tags(base, legacy_to_mongo)
    print(f"\nPrague rolls: {len(patches)} active, deactivate {len(deactivated)}")
    print(f"Filter tags for {len(catalog_ids)} catalog SKUs")

    if not args.apply:
        write_filter_tags_file(filter_tags, catalog_ids)
        print("\nDry run — pass --apply to write Mongo + JSON resources")
        return 0

    write_filter_tags_file(filter_tags, catalog_ids)

    payload = json.dumps({"patches": patches, "deactivate": deactivated}, ensure_ascii=False)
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
print("upserted=" + upserted + " deactivated=" + off);
"""
    print(mongosh_eval(js))

    NAMES_PATH.write_text(json.dumps(names, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    DESC_PATH.write_text(json.dumps(descriptions, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Updated {NAMES_PATH.name}, {DESC_PATH.name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
