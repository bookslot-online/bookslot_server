#!/usr/bin/env python3
"""Rebuild catalog copy JSON from live Mongo + the locale patches that were loaded into it.

Runtime does not import this. Re-run after catalog copy edits, then restart the server so
ShopCatalogSeedRunner merges names/descriptions into Mongo.
"""
from __future__ import annotations

import importlib.util
import json
import re
import subprocess
import sys
from collections import defaultdict
from copy import deepcopy
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
MIG = ROOT / "scripts/migrations"
SCRIPTS = ROOT / "scripts"
UI = Path("/Users/s4mdeveloper/git/sushiboss_ui")
LOCALES = ["uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl"]
WEST = ["de", "fr", "es", "pt-BR"]
MONGO_URI = "mongodb://127.0.0.1:27017/sushiboss"

sys.path.insert(0, str(SCRIPTS))
from lib import migration_set_content as msc  # noqa: E402

spec = importlib.util.spec_from_file_location(
    "gset", SCRIPTS / "generate-structured-set-content.py"
)
gset = importlib.util.module_from_spec(spec)
assert spec.loader is not None
spec.loader.exec_module(gset)

CZECH_CHARS = re.compile(r"[áčďéěíňóřšťúůýžÁČĎÉĚÍŇÓŘŠŤÚŮÝŽ]")
EN_GRAMMAR = re.compile(
    r"\b(with|and|in|roll|rolls|baked|chicken|shrimp|salmon|tuna|fillet|lemon|"
    r"sauce|mini|hot|lazy|ginger|cheese|fish|royal|orange|red|black|sesame|"
    r"cucumber|avocado|mango|crab|mix|meat|want|go|the|sea)\b",
    re.I,
)


def as_int(value):
    if value is None:
        return None
    if isinstance(value, bool):
        return int(value)
    if isinstance(value, (int, float)):
        return int(value)
    if isinstance(value, dict) and "low" in value:
        return int(value["low"])
    return None


def mongo_products() -> list[dict]:
    js = (
        "print(JSON.stringify(db.shop_products.find({}, "
        "{fullText:0, setContentByLocale:0}).toArray()))"
    )
    raw = subprocess.check_output(
        ["mongosh", "--quiet", MONGO_URI, "--eval", js],
        text=True,
    )
    return json.loads(raw)


def extract_ts_map(text: str, name: str) -> dict[str, str]:
    marker = f"{name}:"
    idx = text.find(marker)
    if idx < 0:
        return {}
    brace = text.find("{", idx)
    depth = 0
    end = None
    for i, ch in enumerate(text[brace:], brace):
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                end = i
                break
    if end is None:
        return {}
    body = text[brace + 1 : end]
    out: dict[str, str] = {}
    for key, val in re.findall(r"(\w+)\s*:\s*\"((?:\\.|[^\"\\])*)\"", body):
        out[key] = val.replace("\\\"", '"').replace("\\n", "\n")
    return out


def git_i18n_names() -> dict[str, dict[str, str]]:
    files = {
        "de": "src/lib/i18n/translations/shopDe.ts",
        "fr": "src/lib/i18n/translations/shopFr.ts",
        "es": "src/lib/i18n/translations/shopEs.ts",
        "pt-BR": "src/lib/i18n/translations/shopPtBR.ts",
        "pl": "src/lib/i18n/translations/shopPl.ts",
        "en": "src/lib/i18n/translations/shopEn.ts",
        "ru": "src/lib/i18n/translations/shopRu.ts",
        "cs": "src/lib/i18n/translations/cs.ts",
        "uk": "src/lib/i18n/translations/uk.ts",
    }
    prefixes = {
        "setProducts": "set_",
        "rollProducts": "roll_",
        "fishDogProducts": "fishDog_",
        "sushiProducts": "sushi_",
        "burgerProducts": "burger_",
    }
    by_id: dict[str, dict[str, str]] = defaultdict(dict)
    for loc, rel in files.items():
        text = subprocess.check_output(
            ["git", "-C", str(UI), "show", f"HEAD:{rel}"],
            text=True,
        )
        for block, prefix in prefixes.items():
            for key, value in extract_ts_map(text, block).items():
                by_id[prefix + key][loc] = value
    return by_id


def mongosh_product_names() -> dict[str, dict[str, str]]:
    by_id: dict[str, dict[str, str]] = {}
    for loader in (
        msc.load_migration_names_by_product,
        lambda: {
            pid: (row.get("names") or {})
            for pid, row in msc.load_roll_migrations_by_product().items()
        },
        lambda: {
            pid: (row.get("names") or {})
            for pid, row in msc.load_fish_dog_migrations_by_product().items()
        },
        lambda: {
            pid: (row.get("names") or {})
            for pid, row in msc.load_sushi_migrations_by_product().items()
        },
        lambda: {
            pid: (row.get("names") or {})
            for pid, row in msc.load_burger_migrations_by_product().items()
        },
    ):
        for pid, names in loader().items():
            if not names:
                continue
            cur = by_id.setdefault(pid, {})
            for loc, val in names.items():
                if isinstance(val, str) and val.strip():
                    cur[loc] = val.strip()
    for path in [
        MIG / "sync-legacy-sets-catalog.mongosh.js",
        MIG / "sync-legacy-fish-dogs-catalog.mongosh.js",
        MIG / "sync-legacy-rolls-catalog.mongosh.js",
        MIG / "sync-legacy-sushi-catalog.mongosh.js",
        MIG / "sync-legacy-burgers-catalog.mongosh.js",
    ]:
        if not path.exists():
            continue
        for pid, patch in gset.extract_js_objects(path):
            names = patch.get("names") or {}
            cur = by_id.setdefault(pid, {})
            for loc, val in names.items():
                if isinstance(val, str) and val.strip():
                    cur[loc] = val.strip()
    return by_id


def is_cs_copy(names: dict[str, str], loc: str) -> bool:
    cs = (names.get("cs") or "").strip()
    west = (names.get(loc) or "").strip()
    en = (names.get("en") or "").strip()
    if not west or west != cs:
        return False
    if cs == en:
        return False
    return True


def is_en_copy(names: dict[str, str], loc: str) -> bool:
    en = (names.get("en") or "").strip()
    west = (names.get(loc) or "").strip()
    if not west or west != en:
        return False
    return bool(re.search(r"\b(with|and|baked|fillet|sauce|want|the sea| in )\b", en, re.I))


def is_stale_catalog_copy(names: dict[str, str], loc: str) -> bool:
    cs = (names.get("cs") or "").strip()
    val = (names.get(loc) or "").strip()
    if not val:
        return True
    if loc != "cs" and val == cs:
        return True
    if loc in ("uk", "ru", "en", "pl") and CZECH_CHARS.search(val):
        return True
    return False


def absorb_mongo_names(dst: dict[str, str], doc: dict) -> None:
    mn = doc.get("names") if isinstance(doc, dict) else None
    if not isinstance(mn, dict):
        return
    cs = (mn.get("cs") or "").strip()
    if cs:
        dst["cs"] = cs
    for loc in LOCALES:
        if loc == "cs":
            continue
        val = (mn.get(loc) or "").strip()
        if not val or is_stale_catalog_copy({**dst, loc: val, "cs": cs or dst.get("cs", "")}, loc):
            continue
        dst[loc] = val


def prefer_overlay(dst: dict[str, str], src: dict[str, str]) -> None:
    for loc, val in src.items():
        if loc not in LOCALES or not isinstance(val, str) or not val.strip():
            continue
        cur = (dst.get(loc) or "").strip()
        incoming = val.strip()
        if is_stale_catalog_copy(dst, loc):
            dst[loc] = incoming
            continue
        if not cur:
            dst[loc] = incoming
            continue
        if loc in WEST and (is_cs_copy(dst, loc) or is_en_copy(dst, loc)):
            if incoming != (dst.get("cs") or "") or incoming != cur:
                trial = dict(dst)
                trial[loc] = incoming
                if not is_cs_copy(trial, loc):
                    dst[loc] = incoming


def roll_cs_to_en(cs: str) -> str:
    s = cs.strip()
    prefix = ""
    if s.lower().startswith("mini "):
        prefix = "Mini "
        s = s[5:].strip()
    if s.lower().startswith("roll "):
        s = s[5:].strip()
    if s.lower().startswith("rolka "):
        prefix = "Rolka "
        s = s[6:].strip()
    repl = [
        ("Pečená", "Baked"),
        ("Pečený", "Baked"),
        ("Zapečený", "Baked"),
        ("Smetanový", "cream"),
        ("s krevetou", "with shrimp"),
        ("s krevetami", "with shrimp"),
        ("s lososem", "with salmon"),
        ("s tuňákem", "with tuna"),
        ("s úhořem", "with eel"),
        ("s avokádem", "with avocado"),
        ("v okurce", "in cucumber"),
        ("v masagu", "in masago"),
        ("v sezamu", "in sesame"),
        ("v tempuře", "in tempura"),
        ("krabí mix", "crab mix"),
        ("královská kreveta", "royal shrimp"),
        ("Královská kreveta", "royal shrimp"),
        ("uzené kuřecí maso", "smoked chicken"),
        ("Dva sýry", "Two cheeses"),
        ("Líné Fish Duo", "Lazy Fish Duo"),
        ("Losos Yaki", "Salmon Yaki"),
        ("Tuňák Yaki", "Tuna Yaki"),
        ("s limetkou", "with lime"),
        ("tamago krab", "tamago crab"),
        ("Mango Teriyaki", "Mango Teriyaki"),
        ("Teriyaki Assorti", "Teriyaki assorti"),
        ("Fila Masago Teriyaki", "Fila masago teriyaki"),
        ("Filadrama", "Filadrama"),
        ("Horký roll Rolopád", "Hot roll Rolopád"),
    ]
    for a, b in repl:
        s = re.sub(re.escape(a), b, s, flags=re.I)
    s = re.sub(r"\s+", " ", s).strip()
    if prefix.lower().startswith("rolka"):
        return f"{prefix}{s}"
    if s.lower().endswith("roll"):
        return f"{prefix}{s}"
    return f"{prefix}{s} roll"


def western_from_en(en: str) -> dict[str, str]:
    def repl_de(s: str) -> str:
        s = re.sub(r"\bMini roll\b", "Mini-Rolle", s, flags=re.I)
        s = re.sub(r"\bRoll\b", "Rolle", s)
        s = re.sub(r"\broll\b", "Rolle", s)
        s = s.replace(" with ", " mit ").replace(" and ", " und ")
        s = re.sub(r"\btuna\b", "Thunfisch", s, flags=re.I)
        s = re.sub(r"\bsalmon\b", "Lachs", s, flags=re.I)
        s = re.sub(r"\bchicken\b", "Hähnchen", s, flags=re.I)
        s = re.sub(r"\bshrimp\b", "Garnelen", s, flags=re.I)
        s = re.sub(r"\blemon\b", "Zitrone", s, flags=re.I)
        s = re.sub(r"\bcucumber\b", "Gurke", s, flags=re.I)
        s = re.sub(r"\bsesame\b", "Sesam", s, flags=re.I)
        s = re.sub(r"\bavocado\b", "Avocado", s, flags=re.I)
        s = re.sub(r"\bmango\b", "Mango", s, flags=re.I)
        s = re.sub(r"\bcrab\b", "Krabbe", s, flags=re.I)
        s = re.sub(r"\bbaked\b", "gebacken", s, flags=re.I)
        s = re.sub(r"\bfillet\b", "Filet", s, flags=re.I)
        s = re.sub(r"\bginger\b", "Ingwer", s, flags=re.I)
        s = re.sub(r"\bcheese\b", "Käse", s, flags=re.I)
        s = re.sub(r"\bhot\b", "Hot", s, flags=re.I)
        s = s.replace("I want to go to the sea", "Ich will ans Meer")
        s = s.replace("1.4 kg", "1,4 kg").replace("1.3 kg", "1,3 kg")
        s = s.replace("1.2 kg", "1,2 kg").replace("1.5 kg", "1,5 kg")
        s = s.replace("1.6 kg", "1,6 kg").replace("1.9 kg", "1,9 kg")
        s = s.replace("2.1 kg", "2,1 kg").replace("2.5 kg", "2,5 kg")
        if s.startswith("Set "):
            s = "Sushi-Set " + s[4:]
        s = s.replace("Sushi set", "Sushi-Set").replace("Sushi Set", "Sushi-Set")
        return s

    def repl_fr(s: str) -> str:
        s = re.sub(r"\bMini roll\b", "Mini maki", s, flags=re.I)
        s = re.sub(r"\bRoll\b", "Maki", s)
        s = re.sub(r"\broll\b", "maki", s)
        s = s.replace(" with tuna", " au thon").replace(" with salmon", " au saumon")
        s = s.replace(" with lemon", " au citron").replace(" with mango", " à la mangue")
        s = s.replace(" with shrimp", " aux crevettes").replace(" with chicken", " au poulet")
        s = s.replace(" with ", " au ").replace(" and ", " et ")
        s = re.sub(r"\btuna\b", "thon", s, flags=re.I)
        s = re.sub(r"\bsalmon\b", "saumon", s, flags=re.I)
        s = re.sub(r"\bchicken\b", "poulet", s, flags=re.I)
        s = re.sub(r"\bshrimp\b", "crevettes", s, flags=re.I)
        s = re.sub(r"\blemon\b", "citron", s, flags=re.I)
        s = re.sub(r"\bcucumber\b", "concombre", s, flags=re.I)
        s = re.sub(r"\bsesame\b", "sésame", s, flags=re.I)
        s = re.sub(r"\bavocado\b", "avocat", s, flags=re.I)
        s = re.sub(r"\bcrab\b", "crabe", s, flags=re.I)
        s = re.sub(r"\bbaked\b", "cuit au four", s, flags=re.I)
        s = re.sub(r"\bginger\b", "gingembre", s, flags=re.I)
        s = re.sub(r"\bcheese\b", "fromage", s, flags=re.I)
        s = s.replace("I want to go to the sea", "Envie de mer")
        if s.startswith("Set "):
            s = "Set sushi " + s[4:]
        return s

    def repl_es(s: str) -> str:
        s = re.sub(r"\bMini roll\b", "Mini roll", s, flags=re.I)
        s = s.replace(" with tuna", " con atún").replace(" with salmon", " con salmón")
        s = s.replace(" with lemon", " con limón").replace(" with mango", " con mango")
        s = s.replace(" with shrimp", " con camarón").replace(" with chicken", " con pollo")
        s = s.replace(" with ", " con ").replace(" and ", " y ")
        s = re.sub(r"\btuna\b", "atún", s, flags=re.I)
        s = re.sub(r"\bsalmon\b", "salmón", s, flags=re.I)
        s = re.sub(r"\bchicken\b", "pollo", s, flags=re.I)
        s = re.sub(r"\bshrimp\b", "camarón", s, flags=re.I)
        s = re.sub(r"\blemon\b", "limón", s, flags=re.I)
        s = re.sub(r"\bcucumber\b", "pepino", s, flags=re.I)
        s = re.sub(r"\bsesame\b", "sésamo", s, flags=re.I)
        s = re.sub(r"\bavocado\b", "aguacate", s, flags=re.I)
        s = re.sub(r"\bcrab\b", "cangrejo", s, flags=re.I)
        s = re.sub(r"\bbaked\b", "horneado", s, flags=re.I)
        s = re.sub(r"\bginger\b", "jengibre", s, flags=re.I)
        s = re.sub(r"\bcheese\b", "queso", s, flags=re.I)
        s = s.replace("I want to go to the sea", "Quiero ir al mar")
        if s.startswith("Set "):
            s = "Set de sushi " + s[4:]
        return s

    def repl_pt(s: str) -> str:
        s = s.replace(" with tuna", " com atum").replace(" with salmon", " com salmão")
        s = s.replace(" with lemon", " com limão").replace(" with mango", " com manga")
        s = s.replace(" with shrimp", " com camarão").replace(" with chicken", " com frango")
        s = s.replace(" with ", " com ").replace(" and ", " e ")
        s = re.sub(r"\btuna\b", "atum", s, flags=re.I)
        s = re.sub(r"\bsalmon\b", "salmão", s, flags=re.I)
        s = re.sub(r"\bchicken\b", "frango", s, flags=re.I)
        s = re.sub(r"\bshrimp\b", "camarão", s, flags=re.I)
        s = re.sub(r"\blemon\b", "limão", s, flags=re.I)
        s = re.sub(r"\bcucumber\b", "pepino", s, flags=re.I)
        s = re.sub(r"\bsesame\b", "gergelim", s, flags=re.I)
        s = re.sub(r"\bavocado\b", "abacate", s, flags=re.I)
        s = re.sub(r"\bcrab\b", "caranguejo", s, flags=re.I)
        s = re.sub(r"\bbaked\b", "assado", s, flags=re.I)
        s = re.sub(r"\bginger\b", "gengibre", s, flags=re.I)
        s = re.sub(r"\bcheese\b", "queijo", s, flags=re.I)
        s = s.replace("I want to go to the sea", "Quero ir ao mar")
        if s.startswith("Set "):
            s = "Set de sushi " + s[4:]
        return s

    return {
        "de": repl_de(en),
        "fr": repl_fr(en),
        "es": repl_es(en),
        "pt-BR": repl_pt(en),
    }


PRODUCT_WEST_FIX = {
    "set_horkySet": {
        "de": "Hot-Set",
        "fr": "Set chaud",
        "es": "Set caliente",
        "pt-BR": "Set quente",
        "pl": "Zestaw Hot",
    },
    "set_horkyHot": {
        "de": "Hot-Set Horký Hot",
        "fr": "Set Hot Horký",
        "es": "Set Hot Horký",
        "pt-BR": "Set Hot Horký",
        "pl": "Zestaw Horký Hot",
    },
    "set_proPar": {
        "de": "Sushi-Set für Zwei",
        "fr": "Set sushi pour deux",
        "es": "Set de sushi para dos",
        "pt-BR": "Set de sushi para dois",
    },
    "set_rodinnyCas19kg": {
        "de": "Familienzeit-Set 1,9 kg",
        "fr": "Set moment en famille 1,9 kg",
        "es": "Set tiempo en familia 1,9 kg",
        "pt-BR": "Set tempo em família 1,9 kg",
    },
    "set_bombastickyVecer21kg": {
        "de": "Bombastischer Abend 2,1 kg",
        "fr": "Soirée bombastique 2,1 kg",
        "es": "Noche bombástica 2,1 kg",
        "pt-BR": "Noite bombástica 2,1 kg",
    },
    "set_slunecniPhiladelphia13kg": {
        "de": "Sonnen-Philadelphia-Set 1,3 kg",
        "fr": "Set Philadelphia soleil 1,3 kg",
        "es": "Set Philadelphia soleado 1,3 kg",
        "pt-BR": "Set Philadelphia ensolarado 1,3 kg",
    },
    "set_pekelny": {
        "de": "Sushi-Set Inferno",
        "fr": "Set sushi Enfer",
        "es": "Set sushi Infierno",
        "pt-BR": "Set sushi Inferno",
    },
    "set_vyhodnaNabidka2kg": {
        "de": "Sushi-Set Vorteilsangebot 2 kg",
        "fr": "Set sushi offre avantageuse 2 kg",
        "es": "Set sushi oferta 2 kg",
        "pt-BR": "Set sushi oferta 2 kg",
    },
    "set_sushiSigma": {
        "de": "Sushi-Set Sigma 1,3 kg",
        "fr": "Set sushi Sigma 1,3 kg",
        "es": "Set de sushi Sigma 1,3 kg",
        "pt-BR": "Set de sushi Sigma 1,3 kg",
    },
    "roll_hotSyrova": {
        "de": "Hot-Käse-Rolle",
        "fr": "Maki Hot fromage",
        "es": "Roll Hot de queso",
        "pt-BR": "Roll Hot de queijo",
    },
    "roll_krevetaCrunchMix": {
        "es": "Roll Crunch Mix de camarón",
        "pt-BR": "Roll Crunch Mix de camarão",
    },
    "roll_aljasky": {
        "es": "Roll Alaska",
        "pt-BR": "Roll Alaska",
    },
    "roll_kralovna": {
        "de": "Königin-Rolle",
        "fr": "Maki Reine",
        "es": "Roll Reina",
        "pt-BR": "Roll Rainha",
    },
    "roll_lazyLosos": {
        "es": "Roll Lazy salmón",
        "pt-BR": "Roll Lazy salmão",
    },
    "roll_vulkanLosos": {
        "es": "Roll Vulkan salmón",
        "pt-BR": "Roll Vulkan salmão",
    },
    "roll_dvaSyryChicken": {
        "de": "Zwei-Käse-Rolle mit Hähnchen",
        "fr": "Maki deux fromages poulet",
        "es": "Roll dos quesos con pollo",
        "pt-BR": "Roll dois queijos com frango",
        "pl": "Rol dwa sery z kurczakiem",
    },
    "roll_pecenySmetanovyRoll": {
        "de": "Gebackene Frischkäse-Rolle",
        "fr": "Maki cream cheese cuit au four",
        "es": "Roll de queso crema horneado",
        "pt-BR": "Roll de cream cheese assado",
        "pl": "Pieczony rol śmietankowy",
    },
    "roll_tunaTeriyakiLosos": {
        "de": "Thunfisch-Teriyaki-Rolle mit Lachs",
        "fr": "Maki thon teriyaki au saumon",
        "es": "Roll atún teriyaki con salmón",
        "pt-BR": "Roll atum teriyaki com salmão",
        "pl": "Rol tuńczyk teriyaki z łososiem",
    },
    "roll_teriyakiAssorti": {
        "de": "Teriyaki-Assorti-Rolle",
        "fr": "Maki Teriyaki assorti",
        "es": "Roll Teriyaki surtido",
        "pt-BR": "Roll Teriyaki sortido",
    },
    "set_mafian2MiniRollsZdarma": {
        "de": "Mafian-Set + 2 Mini-Rollen gratis",
        "fr": "Set Mafian + 2 mini makis offerts",
        "es": "Set Mafian + 2 mini rolls gratis",
        "pt-BR": "Set Mafian + 2 mini rolls grátis",
        "pl": "Zestaw Mafian + 2 mini role gratis",
        "ru": "Сет «Мафиан» + 2 мини-ролла в подарок",
    },
    "roll_philadelphia": {
        "es": "Roll Philadelphia",
        "pt-BR": "Roll Philadelphia",
    },
    "set_fishFila1kg": {
        "de": "Sushi-Set Fish Fila 1 kg",
        "fr": "Set sushi Fish Fila 1 kg",
        "es": "Set de sushi Fish Fila 1 kg",
        "pt-BR": "Set de sushi Fish Fila 1 kg",
    },
    "set_hotFila": {
        "de": "Sushi-Set Hot Fila",
        "fr": "Set sushi Hot Fila",
        "es": "Set de sushi Hot Fila",
        "pt-BR": "Set de sushi Hot Fila",
    },
    "set_philadelphiaMini": {
        "de": "Sushi-Set Philadelphia Mini",
        "fr": "Set sushi Philadelphia Mini",
        "es": "Set de sushi Philadelphia Mini",
        "pt-BR": "Set de sushi Philadelphia Mini",
    },
    "set_hotRollParty13kg": {
        "es": "Set de sushi Hot Roll Party 1,3 kg",
        "pt-BR": "Set de sushi Hot Roll Party 1,3 kg",
    },
    "roll_philadelphiaClassic": {
        "es": "Roll Philadelphia classic",
        "pt-BR": "Roll Philadelphia classic",
    },
    "roll_philadelphiaLux": {
        "es": "Roll Philadelphia Lux",
        "pt-BR": "Roll Philadelphia Lux",
    },
    "roll_philadelphiaTeriyaki": {
        "de": "Philadelphia-Teriyaki-Rolle",
        "fr": "Maki Philadelphia Teriyaki",
        "es": "Roll Philadelphia Teriyaki",
        "pt-BR": "Roll Philadelphia Teriyaki",
    },
    "roll_hotAyashi": {
        "es": "Roll Hot Ayashi",
        "pt-BR": "Roll Hot Ayashi",
    },
    "roll_hotItaliano": {
        "es": "Roll Hot Italiano",
        "pt-BR": "Roll Hot Italiano",
    },
    "roll_lazyMangoMix": {
        "es": "Roll Lazy mango mix",
        "pt-BR": "Roll Lazy mango mix",
    },
    "roll_lazyTeriyaki": {
        "es": "Roll Lazy Teriyaki",
        "pt-BR": "Roll Lazy Teriyaki",
    },
    "roll_vulkanWhite": {
        "es": "Roll Vulkan White",
        "pt-BR": "Roll Vulkan White",
    },
    "roll_filaMasagoTeriyaki": {
        "de": "Fila-Masago-Teriyaki-Rolle",
        "fr": "Maki Fila masago teriyaki",
        "es": "Roll Fila masago teriyaki",
        "pt-BR": "Roll Fila masago teriyaki",
    },
    "roll_hotRolopad": {
        "de": "Hot-Rolopád-Rolle",
        "fr": "Maki Rolopád chaud",
        "es": "Roll Rolopád caliente",
        "pt-BR": "Roll Rolopád quente",
    },
    "roll_californiaCucumberSalmon": {
        "de": "California-Rolle in Gurke mit Lachs",
        "fr": "Maki California au concombre et saumon",
        "es": "Roll California en pepino con salmón",
        "pt-BR": "Roll California em pepino com salmão",
    },
    "roll_mangoTeriyaki": {
        "de": "Mango-Teriyaki-Rolle",
        "fr": "Maki mangue teriyaki",
        "es": "Roll mango teriyaki",
        "pt-BR": "Roll manga teriyaki",
    },
    "roll_teriyakiTamagoKrab": {
        "de": "Teriyaki-Tamago-Krabben-Rolle",
        "fr": "Maki teriyaki tamago crabe",
        "es": "Roll teriyaki tamago cangrejo",
        "pt-BR": "Roll teriyaki tamago caranguejo",
    },
    "roll_filadrama": {
        "de": "Filadrama-Rolle",
        "fr": "Maki Filadrama",
        "es": "Roll Filadrama",
        "pt-BR": "Roll Filadrama",
    },
    "roll_pecenyVesuvius": {
        "de": "Gebackene Vesuvius-Rolle",
        "fr": "Maki Vesuvius cuit au four",
        "es": "Roll Vesuvius horneado",
        "pt-BR": "Roll Vesuvius assado",
    },
    "roll_pecenyKus": {
        "de": "Gebackene Kus-Rolle",
        "fr": "Maki Kus cuit au four",
        "es": "Roll Kus horneado",
        "pt-BR": "Roll Kus assado",
    },
    "roll_pecenyChrum": {
        "de": "Gebackene Chrum-Rolle",
        "fr": "Maki Chrum cuit au four",
        "es": "Roll Chrum horneado",
        "pt-BR": "Roll Chrum assado",
    },
    "roll_pecenaKralovskaKreveta": {
        "de": "Gebackene königliche Garnelen-Rolle",
        "fr": "Maki crevettes royales cuit au four",
        "es": "Roll creveta real horneado",
        "pt-BR": "Roll camarão real assado",
    },
    "roll_lazyFishDuo": {
        "de": "Lazy Fish Duo Rolle",
        "fr": "Maki Lazy Fish Duo",
        "es": "Roll Lazy Fish Duo",
        "pt-BR": "Roll Lazy Fish Duo",
    },
    "roll_lososYaki": {
        "de": "Lachs-Yaki-Rolle",
        "fr": "Maki saumon yaki",
        "es": "Roll salmón yaki",
        "pt-BR": "Roll salmão yaki",
    },
    "roll_origami": {
        "de": "Origami-Rolle",
        "fr": "Maki Origami",
        "es": "Roll Origami",
        "pt-BR": "Roll Origami",
    },
    "roll_tunaYaki": {
        "de": "Thunfisch-Yaki-Rolle",
        "fr": "Maki thon yaki",
        "es": "Roll atún yaki",
        "pt-BR": "Roll atum yaki",
    },
    "roll_pecenyCheeseLime": {
        "de": "Gebackene Käse-Limetten-Rolle",
        "fr": "Maki fromage citron vert cuit au four",
        "es": "Roll queso con lima horneado",
        "pt-BR": "Roll queijo com limão assado",
    },
    "roll_teriyakiMangoTempura": {
        "de": "Teriyaki-Mango-Tempura-Rolle",
        "fr": "Maki teriyaki mangue tempura",
        "es": "Roll teriyaki mango tempura",
        "pt-BR": "Roll teriyaki manga tempura",
    },
}

# Full-locale overrides when Prague sync clobbered Ukrainian/Russian titles.
ROLL_NAME_FIX: dict[str, dict[str, str]] = {}

ITEM_FIX = {
    "philadelphiaBonito": {
        "cs": "Roll Philadelphia Bonito",
        "es": "Roll Philadelphia Bonito",
        "pt-BR": "Roll Philadelphia Bonito",
    },
    "philadelphiaKansai": {
        "es": "Roll Philadelphia Kansai",
        "pt-BR": "Roll Philadelphia Kansai",
    },
    "philadelphiaMasagoTeriyaki": {
        "es": "Roll Philadelphia Masago Teriyaki",
        "pt-BR": "Roll Philadelphia Masago Teriyaki",
    },
    "bonitoClassic": {
        "es": "Roll Bonito Classic",
        "pt-BR": "Roll Bonito Classic",
    },
    "chciKMori": {
        "cs": "Roll «Chci k moři»",
        "en": 'Roll "I want to go to the sea"',
        "de": "Rolle „Ich will ans Meer“",
        "fr": "Maki « Envie de mer »",
        "es": "Roll « Quiero ir al mar »",
        "pt-BR": "Roll « Quero ir ao mar »",
        "uk": "Рол «Хочу до моря»",
        "pl": "Rol «Chcę nad morze»",
        "ru": "Ролл «Хочу к морю»",
    },
    "futomakiTamago": {
        "cs": "Futomaki Tamago",
        "en": "Futomaki Tamago",
        "de": "Futomaki Tamago",
        "fr": "Futomaki Tamago",
        "es": "Futomaki Tamago",
        "pt-BR": "Futomaki Tamago",
        "uk": "Футомакі Tamago",
        "pl": "Futomaki Tamago",
        "ru": "Футомаки Tamago",
    },
    "lazyTuna": {
        "uk": "Рол Лінивий тунець",
        "cs": "Roll Líný tuňák",
        "ru": "Ролл Ленивый тунец",
        "pl": "Rol Lazy tuńczyk",
    },
    "lazyChicken": {
        "uk": "Рол Ліниве курча",
        "cs": "Roll Líné kuře",
    },
}


def complete_names(names: dict[str, str]) -> dict[str, str]:
    out = {loc: (names.get(loc) or "").strip() for loc in LOCALES}
    en = out.get("en") or out.get("cs") or next((v for v in out.values() if v), "")
    for loc in LOCALES:
        if not out[loc]:
            if loc == "ru" and out.get("uk"):
                out[loc] = out["uk"]
            elif loc == "pl" and out.get("cs"):
                out[loc] = out["cs"]
            else:
                out[loc] = en
    west = western_from_en(out["en"] or out["cs"])
    for loc in WEST:
        if is_cs_copy(out, loc) or is_en_copy(out, loc):
            out[loc] = west[loc]
    return out


def apply_product_fixes(pid: str, names: dict[str, str]) -> dict[str, str]:
    cs = (names.get("cs") or "").strip()
    if pid.startswith("roll_") and cs:
        if is_stale_catalog_copy(names, "en"):
            names["en"] = roll_cs_to_en(cs)
    names = complete_names(names)
    for loc, val in PRODUCT_WEST_FIX.get(pid, {}).items():
        names[loc] = val
    for loc, val in ROLL_NAME_FIX.get(pid, {}).items():
        names[loc] = val
    names = complete_names(names)
    return {loc: names[loc] for loc in LOCALES}


def ingest_set_item_locale(acc: dict[str, dict[str, str]], sc: dict) -> None:
    cs_block = sc.get("cs") or {}
    cs_lines = gset.merge_lines(cs_block.get("compositionLines") or [])
    if not cs_lines:
        return
    keys: list[str | None] = []
    for line in cs_lines:
        item = gset.resolve_line(line)
        keys.append((item or {}).get("catalogKey"))
    for loc in LOCALES:
        block = sc.get(loc) or {}
        loc_lines = gset.merge_lines(block.get("compositionLines") or [])
        if len(loc_lines) != len(cs_lines):
            continue
        for key, loc_line in zip(keys, loc_lines):
            if not key:
                continue
            name, _, _ = gset.parse_qty_gift(loc_line)
            name = re.sub(r"\s+", " ", name).strip(" -–—")
            if not name:
                continue
            slot = acc.setdefault(key, {})
            if loc in WEST or loc not in slot:
                slot[loc] = name


def collect_set_item_names(used_keys: set[str]) -> dict[str, dict[str, str]]:
    acc: dict[str, dict[str, str]] = defaultdict(dict)
    current = json.loads((RES / "shop-set-item-names.json").read_text(encoding="utf-8"))
    for key, names in current.items():
        acc[key].update({k: v for k, v in names.items() if isinstance(v, str) and v.strip()})

    for path in [
        MIG / "sync-legacy-sets-catalog.mongosh.js",
        MIG / "sync-legacy-fish-dogs-catalog.mongosh.js",
    ]:
        if path.exists():
            for _, patch in gset.extract_js_objects(path):
                sc = patch.get("setContentByLocale") or {}
                ingest_set_item_locale(acc, sc)

    for pid, sc in msc.load_migration_set_content_by_product().items():
        ingest_set_item_locale(acc, sc)

    for pid, row in msc.load_fish_dog_migrations_by_product().items():
        ingest_set_item_locale(acc, row.get("setContentByLocale") or {})

    out: dict[str, dict[str, str]] = {}
    for key in sorted(used_keys):
        names = dict(acc.get(key) or {})
        if key in gset.CATALOG_NAMES:
            for loc, val in gset.CATALOG_NAMES[key].items():
                if loc not in WEST and val:
                    names[loc] = val
                elif loc not in names or not names[loc]:
                    names[loc] = val
        names = complete_names(names)
        west = western_from_en(names["en"] or names["cs"])
        for loc in WEST:
            if is_cs_copy(names, loc) or is_en_copy(names, loc):
                names[loc] = west[loc]
        for loc, val in ITEM_FIX.get(key, {}).items():
            names[loc] = val
        names = complete_names(names)
        out[key] = {loc: names[loc] for loc in LOCALES}
    return out


DESC_REPLACEMENTS = {
    "uk": [
        ("Přílohy:", "Додатково:"),
        ("Rýže", "Рис"),
        ("smetanový sýr", "вершковий сир"),
        ("sýrová směs", "сирна суміш"),
        ("sýr čedar", "сир чеддер"),
        ("okurka", "огірок"),
        ("omáčka unagi", "соус унагі"),
        ("omáčka Ayashi", "соус Ayashi"),
        ("mix sezamu", "мікс кунжуту"),
        ("černý sezam", "чорний кунжут"),
        ("černé Masago", "чорне Masago"),
        ("červené Masago", "червоне Masago"),
        ("opečený losos", "смажений лосось"),
        ("uzené kuřecí maso", "копчене куряче м'ясо"),
        ("krabí mix", "крабовий мікс"),
        ("tuňák", "тунець"),
        ("losos", "лосось"),
        ("mango", "манго"),
        ("nori", "норі"),
        ("sója - 1 ks", "соєвий соус — 1 шт"),
        ("zázvor - 1 ks", "імбир — 1 шт"),
        ("wasabi - 1 ks", "васабі — 1 шт"),
        ("ks", "шт"),
    ],
    "en": [
        ("Přílohy:", "Sides:"),
        ("Rýže", "Rice"),
        ("smetanový sýr", "cream cheese"),
        ("sýrová směs", "cheese mix"),
        ("sýr čedar", "cheddar"),
        ("okurka", "cucumber"),
        ("omáčka unagi", "unagi sauce"),
        ("omáčka Ayashi", "Ayashi sauce"),
        ("mix sezamu", "sesame mix"),
        ("černý sezam", "black sesame"),
        ("černé Masago", "black Masago"),
        ("červené Masago", "red Masago"),
        ("opečený losos", "seared salmon"),
        ("uzené kuřecí maso", "smoked chicken"),
        ("krabí mix", "crab mix"),
        ("tuňák", "tuna"),
        ("losos", "salmon"),
        ("sója - 1 ks", "soy sauce - 1 pc"),
        ("zázvor - 1 ks", "ginger - 1 pc"),
        ("wasabi - 1 ks", "wasabi - 1 pc"),
        (" ks", " pcs"),
    ],
    "de": [
        ("Přílohy:", "Beilagen:"),
        ("Rýže", "Reis"),
        ("smetanový sýr", "Frischkäse"),
        ("sýrová směs", "Käsemischung"),
        ("sýr čedar", "Cheddar"),
        ("okurka", "Gurke"),
        ("omáčka unagi", "Unagi-Sauce"),
        ("omáčka Ayashi", "Ayashi-Sauce"),
        ("mix sezamu", "Sesammischung"),
        ("černý sezam", "schwarzer Sesam"),
        ("černé Masago", "schwarzes Masago"),
        ("červené Masago", "rotes Masago"),
        ("opečený losos", "gebratener Lachs"),
        ("uzené kuřecí maso", "geräuchertes Hähnchen"),
        ("krabí mix", "Krabbenmix"),
        ("tuňák", "Thunfisch"),
        ("losos", "Lachs"),
        ("sója - 1 ks", "Sojasauce - 1 Stk"),
        ("zázvor - 1 ks", "Ingwer - 1 Stk"),
        ("wasabi - 1 ks", "Wasabi - 1 Stk"),
        (" ks", " Stk"),
    ],
    "fr": [
        ("Přílohy:", "Accompagnements :"),
        ("Rýže", "Riz"),
        ("smetanový sýr", "fromage frais"),
        ("sýrová směs", "mélange de fromages"),
        ("sýr čedar", "cheddar"),
        ("okurka", "concombre"),
        ("omáčka unagi", "sauce unagi"),
        ("omáčka Ayashi", "sauce Ayashi"),
        ("mix sezamu", "mélange de sésame"),
        ("černý sezam", "sésame noir"),
        ("černé Masago", "Masago noir"),
        ("červené Masago", "Masago rouge"),
        ("opečený losos", "saumon grillé"),
        ("uzené kuřecí maso", "poulet fumé"),
        ("krabí mix", "mix crabe"),
        ("tuňák", "thon"),
        ("losos", "saumon"),
        ("sója - 1 ks", "sauce soja - 1 pc"),
        ("zázvor - 1 ks", "gingembre - 1 pc"),
        ("wasabi - 1 ks", "wasabi - 1 pc"),
        (" ks", " pcs"),
    ],
    "es": [
        ("Přílohy:", "Acompañamientos:"),
        ("Rýže", "Arroz"),
        ("smetanový sýr", "queso crema"),
        ("sýrová směs", "mezcla de quesos"),
        ("sýr čedar", "cheddar"),
        ("okurka", "pepino"),
        ("omáčka unagi", "salsa unagi"),
        ("omáčka Ayashi", "salsa Ayashi"),
        ("mix sezamu", "mezcla de sésamo"),
        ("černý sezam", "sésamo negro"),
        ("černé Masago", "Masago negro"),
        ("červené Masago", "Masago rojo"),
        ("opečený losos", "salmón sellado"),
        ("uzené kuřecí maso", "pollo ahumado"),
        ("krabí mix", "mix de cangrejo"),
        ("tuňák", "atún"),
        ("losos", "salmón"),
        ("sója - 1 ks", "salsa de soja - 1 ud"),
        ("zázvor - 1 ks", "jengibre - 1 ud"),
        ("wasabi - 1 ks", "wasabi - 1 ud"),
        (" ks", " uds"),
    ],
    "pt-BR": [
        ("Přílohy:", "Acompanhamentos:"),
        ("Rýže", "Arroz"),
        ("smetanový sýr", "cream cheese"),
        ("sýrová směs", "mix de queijos"),
        ("sýr čedar", "cheddar"),
        ("okurka", "pepino"),
        ("omáčka unagi", "molho unagi"),
        ("omáčka Ayashi", "molho Ayashi"),
        ("mix sezamu", "mix de gergelim"),
        ("černý sezam", "gergelim preto"),
        ("černé Masago", "Masago preto"),
        ("červené Masago", "Masago vermelho"),
        ("opečený losos", "salmão grelhado"),
        ("uzené kuřecí maso", "frango defumado"),
        ("krabí mix", "mix de caranguejo"),
        ("tuňák", "atum"),
        ("losos", "salmão"),
        ("sója - 1 ks", "shoyu - 1 un"),
        ("zázvor - 1 ks", "gengibre - 1 un"),
        ("wasabi - 1 ks", "wasabi - 1 un"),
        (" ks", " un"),
    ],
    "pl": [
        ("Přílohy:", "Dodatki:"),
        ("nakládaný zázvor", "marynowany imbir"),
        ("Sojová omáčka", "sos sojowy"),
        ("sójová omáčka", "sos sojowy"),
        ("sezamová směs", "mieszanka sezamu"),
        ("omeleta tamago", "omlet tamago"),
        ("smetanový sýr", "serek śmietankowy"),
        ("Sides:", "Dodatki:"),
        ("Beilagen:", "Dodatki:"),
        ("Accompagnements :", "Dodatki:"),
        ("Acompañamientos:", "Dodatki:"),
        ("Acompanhamentos:", "Dodatki:"),
        ("Додатково:", "Dodatki:"),
        ("rýže", "Ryż"),
        ("Rýže", "Ryż"),
        ("avokádo", "awokado"),
        ("yaki omáčka", "sos yaki"),
        ("těsto", "ciasto"),
        ("těstíčko", "ciasto"),
        ("krevety", "krewetki"),
        ("kreveta", "krewetka"),
        ("omáčka Kewpie", "sos Kewpie"),
        ("Rice", "Ryż"),
        ("Reis", "Ryż"),
        ("Riz", "Ryż"),
        ("Arroz", "Ryż"),
        ("Рис", "Ryż"),
        ("smetanový sýr", "serek śmietankowy"),
        ("cream cheese", "serek śmietankowy"),
        ("Frischkäse", "serek śmietankowy"),
        ("fromage frais", "serek śmietankowy"),
        ("queso crema", "serek śmietankowy"),
        ("вершковий сир", "serek śmietankowy"),
        ("sýrová směs", "mieszanka serów"),
        ("sýr čedar", "cheddar"),
        ("okurka", "ogórek"),
        ("cucumber", "ogórek"),
        ("Gurke", "ogórek"),
        ("concombre", "ogórek"),
        ("pepino", "ogórek"),
        ("огірок", "ogórek"),
        ("omáčka unagi", "sos unagi"),
        ("unagi sauce", "sos unagi"),
        ("omáčka Ayashi", "sos Ayashi"),
        ("Ayashi sauce", "sos Ayashi"),
        ("mix sezamu", "mieszanka sezamu"),
        ("sesame mix", "mieszanka sezamu"),
        ("Sesammischung", "mieszanka sezamu"),
        ("černý sezam", "czarny sezam"),
        ("black sesame", "czarny sezam"),
        ("schwarzer Sesam", "czarny sezam"),
        ("sésame noir", "czarny sezam"),
        ("sésamo negro", "czarny sezam"),
        ("gergelim preto", "czarny sezam"),
        ("чорний кунжут", "czarny sezam"),
        ("černé Masago", "czarne Masago"),
        ("black Masago", "czarne Masago"),
        ("červené Masago", "czerwone Masago"),
        ("red Masago", "czerwone Masago"),
        ("opečený losos", "smażony łosoś"),
        ("seared salmon", "smażony łosoś"),
        ("gebratener Lachs", "smażony łosoś"),
        ("uzené kuřecí maso", "wędzony kurczak"),
        ("smoked chicken", "wędzony kurczak"),
        ("krabí mix", "mix krabowy"),
        ("crab mix", "mix krabowy"),
        ("tuňák", "tuńczyk"),
        ("tuna", "tuńczyk"),
        ("Thunfisch", "tuńczyk"),
        ("thon", "tuńczyk"),
        ("atún", "tuńczyk"),
        ("atum", "tuńczyk"),
        ("тунець", "tuńczyk"),
        ("losos", "łosoś"),
        ("salmon", "łosoś"),
        ("Lachs", "łosoś"),
        ("saumon", "łosoś"),
        ("salmón", "łosoś"),
        ("salmão", "łosoś"),
        ("лосось", "łosoś"),
        ("nori", "nori"),
        ("норі", "nori"),
        ("sója - 1 ks", "sos sojowy - 1 szt"),
        ("soy sauce - 1 pc", "sos sojowy - 1 szt"),
        ("Sojasauce - 1 Stk", "sos sojowy - 1 szt"),
        ("zázvor - 1 ks", "imbir - 1 szt"),
        ("ginger - 1 pc", "imbir - 1 szt"),
        ("Ingwer - 1 Stk", "imbir - 1 szt"),
        ("wasabi - 1 ks", "wasabi - 1 szt"),
        ("wasabi - 1 pc", "wasabi - 1 szt"),
        ("wasabi - 1 Stk", "wasabi - 1 szt"),
        (" pcs", " szt"),
        (" Stk", " szt"),
        (" шт", " szt"),
        (" ks", " szt"),
        (" uds", " szt"),
        (" un", " szt"),
    ],
    "ru": [
        ("Přílohy:", "К сету:"),
        ("sójová omáčka", "соевый соус"),
        ("panko strouhanka", "панировка панко"),
        ("omeleta tamago", "омлет tamago"),
        ("sezamová směs", "кунжутная смесь"),
        ("těstíčko", "кляр"),
        ("omáčka Kewpie", "соус Kewpie"),
        ("yaki omáčka", "соус yaki"),
        ("krevety", "креветки"),
        ("kreveta", "креветка"),
        ("smetanový sýr", "сливочный сыр"),
        ("sýrová směs", "сырная смесь"),
        ("sýr čedar", "чеддер"),
        ("avokádo", "авокадо"),
        ("rýže", "рис"),
        ("Rýže", "Рис"),
        ("okurka", "огурец"),
        ("omáčka unagi", "соус унаги"),
        ("omáčka Ayashi", "соус Ayashi"),
        ("mix sezamu", "микс кунжута"),
        ("černý sezam", "чёрный кунжут"),
        ("černé Masago", "чёрное Masago"),
        ("červené Masago", "красное Masago"),
        ("opečený losos", "обжаренный лосось"),
        ("uzené kuřecí maso", "копченая курица"),
        ("krabí mix", "крабовый микс"),
        ("tuňák", "тунец"),
        ("losos", "лосось"),
        ("sezam", "кунжут"),
        ("těsto", "тесто"),
        ("zázvor", "имбирь"),
        ("wasabi", "васаби"),
        ("nori", "нори"),
        ("sója - 1 ks", "соевый соус — 1 шт"),
        ("zázvor - 1 ks", "имбирь — 1 шт"),
        ("wasabi - 1 ks", "васаби — 1 шт"),
        (" ks", " шт"),
    ],
}


def apply_pairs(text: str, pairs: list[tuple[str, str]]) -> str:
    out = text
    for src, dst in sorted(pairs, key=lambda p: len(p[0]), reverse=True):
        out = out.replace(src, dst)
    return out


SIDE_LINE_RE = re.compile(
    r"^((?:Sides|Přílohy|Beilagen|Додатково|Accompagnements|Acompañamientos|Acompanhamentos|Guarniciones|Dodatki|К сету)\s*:\s*)(.+)$",
    re.I,
)


def capitalize_sides_in_text(text: str) -> str:
    lines: list[str] = []
    for line in text.split("\n"):
        match = SIDE_LINE_RE.match(line.strip())
        if not match:
            lines.append(line)
            continue
        items = [part.strip() for part in match.group(2).split(",") if part.strip()]
        capped = [item[0].upper() + item[1:] if item else item for item in items]
        lines.append(match.group(1) + ", ".join(capped))
    return "\n".join(lines)


def fill_descriptions(desc: dict[str, str]) -> dict[str, str]:
    out = {loc: (desc.get(loc) or "").strip() for loc in LOCALES}
    cs = out.get("cs") or ""
    if not cs:
        return {k: capitalize_sides_in_text(v) for k, v in out.items() if v}
    for loc in LOCALES:
        if loc in ("ru", "pl") and loc in DESC_REPLACEMENTS:
            out[loc] = apply_pairs(cs, DESC_REPLACEMENTS[loc])
            continue
        if out[loc]:
            continue
        if loc in DESC_REPLACEMENTS:
            out[loc] = apply_pairs(cs, DESC_REPLACEMENTS[loc])
        else:
            out[loc] = out.get("en") or cs
    return {loc: capitalize_sides_in_text(out[loc]) for loc in LOCALES if out[loc]}


SET_BLURB = {
    "uk": "Суші-сет із добірних ролів. Склад — у блоці комплектації.",
    "ru": "Суши-сет из отборных роллов. Состав — в блоке комплектации.",
    "cs": "Sushi set z vybraných rolí. Složení najdete v obsahu setu.",
    "en": "A sushi set of selected rolls. See the set contents for the full lineup.",
    "de": "Sushi-Set aus ausgewählten Rollen. Die genaue Zusammenstellung steht im Setinhalt.",
    "fr": "Set sushi de makis sélectionnés. La composition complète est dans le détail du set.",
    "es": "Set de sushi con rolls seleccionados. El contenido completo está en la composición.",
    "pt-BR": "Set de sushi com rolls selecionados. A composição completa está no conteúdo do set.",
    "pl": "Zestaw sushi z wybranych rolek. Skład znajdziesz w zawartości zestawu.",
}


def build_all_ids() -> set[str]:
    java = (ROOT / "src/main/java/com/panasiuk/pidkati/config/shop/ShopCatalogSeedRunner.java").read_text(
        encoding="utf-8"
    )
    ids = set(re.findall(r'p\("([^"]+)"', java))
    ids.update(re.findall(r'drink\(\s*\n?\s*"([^"]+)"', java))
    ids.update(re.findall(r'"drink_[^"]+"', java))
    ids = {i.strip('"') for i in ids}
    ids.update(
        [
            "drink_cocaCola033",
            "drink_cocaCola05",
            "drink_cocaColaZero033",
            "drink_cocaColaZero05",
            "drink_fanta033",
            "drink_fanta05",
            "drink_sprite033",
            "drink_sprite05",
        ]
    )
    return ids


def dump_seed_docs(docs: list[dict], build_ids: set[str]) -> tuple[list[dict], list[dict]]:
    additional = []
    extras = []
    for d in docs:
        pid = d["_id"]
        category = d.get("category")
        shell = {
            "id": pid,
            "category": category,
            "allCities": bool(d.get("allCities", True)),
            "cityIds": d.get("cityIds") or [],
            "allowedExtraOptionProductIds": d.get("allowedExtraOptionProductIds") or [],
            "weightGrams": as_int(d.get("weightGrams")),
            "priceCents": as_int(d.get("priceCents")) or 0,
            "compareAtCents": as_int(d.get("compareAtCents")),
            "imagePath": d.get("imagePath"),
            "iikoProductId": d.get("iikoProductId"),
            "active": bool(d.get("active", True)),
            "newProduct": bool(d.get("newProduct", False)),
            "sortOrder": as_int(d.get("sortOrder")) or 0,
        }
        if category == "extras":
            extras.append(shell)
        elif pid not in build_ids and category != "drinks":
            additional.append(shell)
    additional.sort(key=lambda x: (x["category"] or "", x["sortOrder"], x["id"]))
    extras.sort(key=lambda x: (x["sortOrder"], x["id"]))
    return additional, extras


def write_json(path: Path, data) -> None:
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def load_praha_roll_display_names() -> dict[str, dict[str, str]]:
    path = SCRIPTS / "praha-roll-display-names.json"
    if not path.exists():
        return {}
    root = json.loads(path.read_text(encoding="utf-8"))
    block = root.get("namesByProductId") or {}
    return {
        pid: {k: v.strip() for k, v in row.items() if isinstance(v, str) and v.strip()}
        for pid, row in block.items()
        if isinstance(row, dict)
    }


def main() -> int:
    docs = mongo_products()
    existing_names = json.loads((RES / "shop-product-names.json").read_text(encoding="utf-8"))
    i18n = git_i18n_names()
    from_mig = mongosh_product_names()
    sync_roll_names = msc.load_sync_legacy_roll_names()
    praha_roll_names = load_praha_roll_display_names()
    set_map = json.loads((RES / "set-content-map.json").read_text(encoding="utf-8"))

    names_out: dict[str, dict[str, str]] = {}
    desc_out: dict[str, dict[str, str]] = {}

    mongo_by_id = {d["_id"]: d for d in docs}
    all_ids = sorted(set(existing_names) | set(mongo_by_id) | set(from_mig) | set(set_map))

    for pid in all_ids:
        names = deepcopy(existing_names.get(pid) or {})
        doc = mongo_by_id.get(pid) or {}
        absorb_mongo_names(names, doc)
        prefer_overlay(names, from_mig.get(pid) or {})
        if pid.startswith("roll_"):
            prefer_overlay(names, sync_roll_names.get(pid) or {})
            prefer_overlay(names, praha_roll_names.get(pid) or {})
        prefer_overlay(names, i18n.get(pid) or {})
        names_out[pid] = apply_product_fixes(pid, names)

        raw_desc = doc.get("descriptions") or {}
        if not any(isinstance(v, str) and v.strip() for v in raw_desc.values()):
            for loader in (
                msc.load_roll_migrations_by_product,
                msc.load_fish_dog_migrations_by_product,
                msc.load_sushi_migrations_by_product,
                msc.load_burger_migrations_by_product,
            ):
                mig_desc = (loader().get(pid) or {}).get("descriptions") or {}
                if mig_desc:
                    raw_desc = mig_desc
                    break
        filled = fill_descriptions(raw_desc if isinstance(raw_desc, dict) else {})
        if not filled and pid.startswith("set_"):
            filled = dict(SET_BLURB)
        if filled:
            desc_out[pid] = filled

    used_keys = {
        item["catalogKey"]
        for rec in set_map.values()
        for item in rec.get("items") or []
        if item.get("catalogKey")
    }
    item_names = collect_set_item_names(used_keys)

    build_ids = build_all_ids()
    additional, extras = dump_seed_docs(docs, build_ids)

    write_json(RES / "shop-product-names.json", names_out)
    write_json(RES / "shop-set-item-names.json", item_names)
    write_json(RES / "shop-product-descriptions.json", desc_out)
    write_json(RES / "shop-additional-products.json", additional)
    write_json(RES / "shop-extras-seed.json", extras)

    cs_copies = []
    en_copies = []
    for pid, names in names_out.items():
        for loc in WEST:
            if is_cs_copy(names, loc):
                cs_copies.append(f"{pid} {loc}")
            if is_en_copy(names, loc):
                en_copies.append(f"{pid} {loc}")
    item_cs = []
    item_en = []
    for key, names in item_names.items():
        for loc in WEST:
            if is_cs_copy(names, loc):
                item_cs.append(f"{key} {loc}")
            if is_en_copy(names, loc):
                item_en.append(f"{key} {loc}")

    print(
        f"Wrote {len(names_out)} product names, {len(item_names)} set-item names, "
        f"{len(desc_out)} descriptions, {len(additional)} additional SKUs, {len(extras)} extras"
    )
    print(f"remaining product west==cs: {len(cs_copies)} west==en: {len(en_copies)}")
    print(f"remaining set-item west==cs: {len(item_cs)} west==en: {len(item_en)}")
    for row in (cs_copies + en_copies + item_cs + item_en)[:40]:
        print(" ", row)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
