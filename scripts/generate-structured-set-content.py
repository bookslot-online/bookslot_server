#!/usr/bin/env python3
"""One-shot authoring helper: build set-content-map.json + shop-set-item-names.json from CS sources.

Runtime code does not import this. Re-run only when adding a set.
"""
from __future__ import annotations

import json
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
MIG = ROOT / "scripts/migrations"
LOCALES = ["uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl"]
QTY_RE = re.compile(
    r"[\s]*[-–—]?\s*(\d+)\s*(?:ks|шт|pcs|pc|szt|stk|uds|un)?\s*$",
    re.I,
)
GIFT_RE = re.compile(
    r"^(?:dárek(?:\s*zdarma)?\s*:|roll zdarma\s*[+:]?|free roll\s*:|бесплатн\w*\s+ролл?\s*:|безкоштовний\s+рол\s*:)\s*",
    re.I,
)
SKIP_LINE_RE = re.compile(
    r"akce platí|k setu zdarma přídavek|діє лише|акція",
    re.I,
)


def fold(s: str) -> str:
    s = s.replace("а", "a").replace("е", "e").replace("о", "o").replace("і", "i").replace("у", "y")
    s = unicodedata.normalize("NFKD", s)
    s = unicodedata.normalize("NFKD", s)
    s = "".join(ch for ch in s if not unicodedata.combining(ch))
    s = s.lower().replace("\u00a0", " ")
    s = re.sub(r"[\r\n]+", " ", s)
    s = re.sub(r"[„“”«»\"']", "", s)
    s = re.sub(r"[^a-z0-9]+", " ", s)
    return re.sub(r"\s+", " ", s).strip()


def strip_roll_prefix(s: str) -> str:
    return re.sub(r"^(?:roll|rolka|maki|california roll|philadelphia roll)\s+", "", s, flags=re.I).strip()


def parse_qty_gift(raw: str) -> tuple[str, int | None, bool]:
    line = re.sub(r"\s+", " ", raw.replace("\r", " ").replace("\n", " ")).strip()
    gift = False
    if GIFT_RE.search(line):
        gift = True
        line = GIFT_RE.sub("", line).strip()
        line = re.sub(r"^[\+]\s*", "", line).strip()
    qty = None
    m = QTY_RE.search(line)
    if m and m.group(1) and fold(line[: m.start()]):
        qty = int(m.group(1))
        line = line[: m.start()].strip(" -–—")
    return line, qty, gift


def loc(cs: str, uk: str, en: str, ru: str, pl: str | None = None, **western: str) -> dict[str, str]:
    pl = pl or en
    de = western.get("de") or en
    fr = western.get("fr") or en
    es = western.get("es") or en
    pt = western.get("pt") or en
    return {
        "cs": cs,
        "uk": uk,
        "en": en,
        "ru": ru,
        "pl": pl,
        "de": de,
        "fr": fr,
        "es": es,
        "pt-BR": pt,
    }


# Normalized CS (after strip roll / qty / gift) -> productId or catalogKey
SKU = {
    "dva syry": "roll_dvaSyry",
    "se dvema syry": "roll_dvaSyry",
    "dvema syry": "roll_dvaSyry",
    "philadelphia": "roll_philadelphia",
    "philadelphia 4": "roll_philadelphia",
    "hiladelphia": "roll_philadelphia",
    "filadelfska rolka": "roll_philadelphia",
    "klasicka philadelphia": "roll_philadelphia",
    "philadelphia s tunakem": "roll_philadelphiaTuna",
    "klasicka filadelfska s tunakem": "roll_philadelphiaTunaClassic",
    "philadelphia classic s tunakem": "roll_philadelphiaTunaClassic",
    "philadelphia s tunakem classic": "roll_philadelphiaTunaClassic",
    "california v sezamu": "roll_californiaSesame",
    "alaska s krevetou": "roll_alaskaShrimp",
    "hot ayashi": "roll_hotAyashi",
    "ayashiho hot": "roll_hotAyashi",
    "hot roll ayashi": "roll_hotAyashi",
    "horka ayashi": "roll_hotAyashi",
    "v okurce s opecenym lososem a mangem": "roll_cucumberFriedSalmonMango",
    "v okurce se smazenym lososem a mangem": "roll_cucumberFriedSalmonMango",
    "lazy mango mix": "roll_lazyMangoMix",
    "lazy losos": "roll_lazyLosos",
    "liny losos": "roll_lazyLosos",
    "letni": "roll_letni",
    "letni rolka": "roll_letni",
    "kralovna": "roll_kralovna",
    "baked krab roll": "roll_bakedKrabRoll",
    "baked krab": "roll_bakedKrabRoll",
    "kreveta crunch mix roll": "roll_krevetaCrunchMix",
    "lazy mango mix roll": "roll_lazyMangoMix",
    "california roll v sezamu": "roll_californiaSesame",
    "philadelphia v mix sezamu": "catalog:philadelphiaSesameMix",
    "philadelphia v sezamu mix": "catalog:philadelphiaSesameMix",
    "philadelphia v sez": "roll_philadelphiaSesame",
    "ayashiho hot roll": "roll_hotAyashi",
    "horka ayashi": "roll_hotAyashi",
    "tunakova tempura": "roll_tunaTempura",
    "kalifornska tempurova": "roll_californiaTempura",
    "lina rolka s kuretem": "catalog:lazyChicken",
    "lina rolka s lososem": "roll_lazyLosos",
    "rozmanite teriyaki roll": "roll_teriyakiAssorti",
    "smiseny sezam": "catalog:philadelphiaSesameMix",
    "philadelphia roll smiseny sezam": "catalog:philadelphiaSesameMix",
    "kalifornska rolada s tunakem": "catalog:californiaTuna",
    "tamago se dvema syry a citronem": "catalog:dvaSyryTamagoLemon",
    "baked volcano roll s tunakem": "roll_pecenaSopkaTuna",
    "zapeceny krabik": "roll_bakedKrabRoll",
    "zapeceny roll krabik": "roll_bakedKrabRoll",
    "hot syrova": "roll_hotSyrova",
    "hot syrovy": "roll_hotSyrova",
    "kreveta crunch mix": "roll_krevetaCrunchMix",
    "baked volcano s tunakem": "roll_pecenaSopkaTuna",
    "vypalena sopka": "roll_pecenaSopkaTuna",
    "pecena ze sopky": "roll_pecenaSopkaTuna",
    "zapeceny volcano s tunakem": "roll_pecenaSopkaTuna",
    "teriyaki assorti": "roll_teriyakiAssorti",
    "rozmanite teriyaki": "roll_teriyakiAssorti",
    "mini s lososem": "roll_miniSalmon",
    "mini roll s lososem": "roll_miniSalmon",
    "mini s tunakem": "roll_miniTuna",
    "mini roll s tunakem": "roll_miniTuna",
    "mini s okurkou": "roll_miniCucumber",
    "mini roll s okurkou": "roll_miniCucumber",
    "mini rolls avokadem": "roll_miniAvocado",
    "mini s avokadem": "roll_miniAvocado",
    "mini roll s avokadem": "roll_miniAvocado",
    "mini s tunakem teriyaki": "roll_miniTeriyaki",
    "mini roll s tunakem teriyaki": "roll_miniTeriyaki",
    "mini letni": "roll_miniLetni",
    "mini roll letni": "roll_miniLetni",
    "california v tempure": "roll_californiaTempura",
    "california tempura": "roll_californiaTempura",
    "kalifornska tempura": "roll_californiaTempura",
    "california rolka tempura": "roll_californiaTempura",
    "california v masagu": "roll_californiaMasago",
    "kalifornska v masagu": "roll_californiaMasago",
    "california s masagem": "roll_californiaMasago",
    "california rolka v masagu": "roll_californiaMasago",
    "philadelphia v sezamu": "roll_philadelphiaSesame",
    "klasicka philadelphia v sezamu": "roll_philadelphiaSesame",
    "philadelphia classic": "roll_philadelphiaClassic",
    "philadelphia s uhorem": "roll_philadelphiaEel",
    "philadelphia uhor": "roll_philadelphiaEel",
    "kremovy teriyaki": "roll_kremovaRoladaTeriyaki",
    "kremova rolada teriyaki": "roll_kremovaRoladaTeriyaki",
    "fila surimi": "roll_philaSurimi",
    "sopka bila": "roll_vulkanWhite",
    "volcano s lososem": "roll_vulkanLosos",
    "tunakovy tempura": "roll_tunaTempura",
    "tunakovy v tempure": "roll_tunaTempura",
    "tuna tempura": "roll_tunaTempura",
    "liny tempura": "roll_linyTempura",
    "lina tempura": "roll_linyTempura",
    "philadelphia teriyaki": "roll_philadelphiaTeriyaki",
    "peceny cheese": "roll_pecenyCheeseRoll",
    "peceny cheese roll": "roll_pecenyCheeseRoll",
    "dva syry chicken": "roll_dvaSyryChicken",
    "aljaska s krevetou": "roll_alaskaShrimp",
    "fish dog s lososem": "fishDog_salmon",
    "fish dog s krevetou": "fishDog_shrimp",
    "fish dog s tunakem": "fishDog_tuna",
    "mini fish dog s lososem": "fishDog_miniSalmon",
    "mini fish dog s krevetou": "fishDog_miniShrimp",
    "mini fish dog s tunakem": "fishDog_miniTuna",
}

# More specific aliases that should win
SKU_SPECIFIC = {
    "roll s lososem": "catalog:salmonRoll",
    "roll s tunakem": "catalog:tunaRoll",
    "roll s kuretem": "catalog:chickenRoll",
    "california v sezamu a masago": "catalog:californiaSesameMasago",
}

CATALOG_NAMES: dict[str, dict[str, str]] = {
    "lazyTuna": loc("Roll Líný tuňák", "Рол Лінивий тунець", "Lazy tuna roll", "Ролл Ленивый тунец", "Rol Lazy tuńczyk", de="Lazy-Thunfisch-Rolle"),
    "lazyChicken": loc("Roll Líné kuře", "Рол Ліниве курча", "Lazy chicken roll", "Ролл Ленивая курица", "Rol Lazy kurczak", de="Lazy-Hähnchen-Rolle"),
    "californiaOrangeMasago": loc("Roll California s oranžovým kaviárem Masago", "Рол California з помаранчевою ікрою Masago", "California roll with orange Masago", "Ролл California с оранжевой икрой Masago", "Rol California z pomarańczowym kaviarem Masago"),
    "cakeCrab": loc("Roll Cake Crab", "Рол Cake Crab", "Cake Crab roll", "Ролл Cake Crab", "Rol Cake Crab"),
    "philadelphiaMasagoTeriyaki": loc("Roll Philadelphia Masago Teriyaki", "Рол Philadelphia Masago Teriyaki", "Philadelphia Masago Teriyaki roll", "Ролл Philadelphia Masago Teriyaki", "Rol Philadelphia Masago Teriyaki"),
    "mixChicken": loc("Roll Mix Chicken", "Рол Mix Chicken", "Mix Chicken roll", "Ролл Mix Chicken", "Rol Mix Chicken"),
    "philadelphiaBlackSesame": loc("Roll Philadelphia v černém sezamu", "Рол Philadelphia в чорному кунжуті", "Philadelphia roll in black sesame", "Ролл Philadelphia в чёрном кунжуте", "Rol Philadelphia w czarnym sezamie", de="Philadelphia-Rolle in schwarzem Sesam"),
    "philadelphiaLemon": loc("Roll Philadelphia s citronem", "Рол Philadelphia з лимоном", "Philadelphia roll with lemon", "Ролл Philadelphia с лимоном", "Rol Philadelphia z cytryną"),
    "californiaRedMasago": loc("California Roll v červeném masagu", "California в червоному масаго", "California roll with red masago", "California в красном масаго", "California w czerwonym masago"),
    "philadelphiaMasagoTeriyakiSauce": loc("Philadelphia Roll s masagem a teriyaki omáčkou", "Philadelphia з масаго та соусом теріякі", "Philadelphia roll with masago and teriyaki", "Philadelphia с масаго и соусом терияки", "Philadelphia z masago i sosem teriyaki"),
    "lazyMix": loc("Roll Líný mix", "Рол лінивий мікс", "Lazy mix roll", "Ролл ленивый микс", "Rol Lazy mix"),
    "philadelphiaTunaLemon": loc("Roll Philadelphia s tuňákem a citronem", "Рол Philadelphia з тунцем і лимоном", "Philadelphia roll with tuna and lemon", "Ролл Philadelphia с тунцом и лимоном", "Rol Philadelphia z tuńczykiem i cytryną"),
    "okara": loc("Roll Okara", "Рол Okara", "Okara roll", "Ролл Okara", "Rol Okara"),
    "bakedPhiladelphiaLemon": loc("Roll zapečená Philadelphia s citronem", "Рол запечена Philadelphia з лимоном", "Baked Philadelphia roll with lemon", "Ролл запечённая Philadelphia с лимоном", "Rol pieczona Philadelphia z cytryną"),
    "bakedTunaLemon": loc("Roll zapečený tuňák s citronem", "Рол запечений тунець з лимоном", "Baked tuna roll with lemon", "Ролл запечённый тунец с лимоном", "Rol pieczony tuńczyk z cytryną"),
    "philadelphiaSesameMix": loc("Roll Philadelphia v mixu sezamu", "Рол Philadelphia в міксі кунжуту", "Philadelphia roll in sesame mix", "Ролл Philadelphia в миксе кунжута", "Rol Philadelphia w mieszance sezamu"),
    "californiaCheese": loc("Roll California Cheese", "Рол California Cheese", "California Cheese roll", "Ролл California Cheese", "Rol California Cheese"),
    "dvaSyryTamagoLemon": loc("Roll Dva sýry, tamago s citronem", "Рол Два сири, тамаго з лимоном", "Two cheeses tamago with lemon roll", "Ролл два сыра, тамаго с лимоном", "Rol dwa sery, tamago z cytryną"),
    "californiaCucumberTuna": loc("Roll California v okurce s tuňákem", "Рол California в огірку з тунцем", "California roll in cucumber with tuna", "Ролл California в огурце с тунцом", "Rol California w ogórku z tuńczykiem"),
    "californiaSesameMasago": loc("Roll California v sezamu a Masago", "Рол California в кунжуті та Masago", "California roll with sesame and Masago", "Ролл California в кунжуте и Masago", "Rol California w sezamie i Masago"),
    "futomakiTamago": loc("Futomaki Tamago", "Футомакі Tamago", "Futomaki Tamago", "Футомаки Tamago", "Futomaki Tamago"),
    "californiaTuna": loc("Roll California s tuňákem", "Рол California з тунцем", "California roll with tuna", "Ролл California с тунцом", "Rol California z tuńczykiem"),
    "californiaFitness": loc("Roll California fitness", "Рол California fitness", "California fitness roll", "Ролл California fitness", "Rol California fitness"),
    "gingerShrimp": loc("Roll se zázvorovou krevetou", "Рол з імбирною креветкою", "Ginger shrimp roll", "Ролл с имбирной креветкой", "Rol z imbirem i krewetką"),
    "filaRoyalTuna": loc("Roll Fila tuňáková královská", "Рол Fila з королівським тунцем", "Fila royal tuna roll", "Ролл Fila с королевским тунцом", "Rol Fila z tuńczykiem królewskim"),
    "alaskaShrimpMasago": loc("Roll Alaska s krevetami masago", "Рол Alaska з креветками masago", "Alaska roll with shrimp and masago", "Ролл Alaska с креветками masago", "Rol Alaska z krewetkami masago"),
    "bakedPotatoPhiladelphiaShrimp": loc("Roll pečené brambory z philadelphie s krevetami", "Рол запечена Philadelphia з картоплею та креветкою", "Baked potato Philadelphia roll with shrimp", "Ролл запечённая Philadelphia с картофелем и креветкой", "Rol pieczona Philadelphia z ziemniakami i krewetką"),
    "royalTunaFillet": loc("Roll s filetem z tuňáka královského", "Рол з філе королівського тунця", "Royal tuna fillet roll", "Ролл с филе королевского тунца", "Rol z filetem tuńczyka królewskiego"),
    "chickenMix": loc("Roll s kuřecím masem mix", "Рол з курячим міксом", "Chicken mix roll", "Ролл с куриным миксом", "Rol z kurczakiem mix"),
    "bonitoFillet": loc("Roll s filetem z bonito", "Рол з філе боніто", "Bonito fillet roll", "Ролл с филе бонито", "Rol z filetem bonito"),
    "tamagoTempura": loc("Roll tamago tempura", "Рол tamago tempura", "Tamago tempura roll", "Ролл tamago tempura", "Rol tamago tempura"),
    "chciKMori": loc("Roll «Chci k moři»", "Рол «Хочу до моря»", 'Roll "I want to go to the sea"', "Ролл «Хочу к морю»", "Rol «Chcę nad morze»"),
    "crabCake": loc("Roll krabího dortu", "Рол Cake Crab", "Crab cake roll", "Ролл крабовый торт", "Rol ciasto krabowe"),
    "californiaSalmonAvocado": loc("Roll California s lososem a avokádem", "Рол California з лососем і авокадо", "California roll with salmon and avocado", "Ролл California с лососем и авокадо", "Rol California z łososiem i awokado"),
    "cheeseRoll": loc("Roll sýrový", "Рол сирний", "Cheese roll", "Сырный ролл", "Rol serowy"),
    "crabChilli": loc("Roll Líný krabí chilli", "Рол лінивий краб з чилі", "Lazy crab chilli roll", "Ролл ленивый краб с чили", "Rol Lazy krab z chili"),
    "hotSalmonCrab": loc("Roll horká s lososem a krabem", "Рол гарячий з лососем і крабом", "Hot roll with salmon and crab", "Ролл горячий с лососем и крабом", "Rol hot z łososiem i krabem"),
    "philadelphiaKansai": loc("Roll Philadelphia Kansai", "Рол Philadelphia Kansai", "Philadelphia Kansai roll", "Ролл Philadelphia Kansai", "Rol Philadelphia Kansai"),
    "philadelphiaMango": loc("Roll Philadelphia s mangem", "Рол Philadelphia з манго", "Philadelphia roll with mango", "Ролл Philadelphia с манго", "Rol Philadelphia z mango"),
    "philadelphiaTunaTamago": loc("Roll Philadelphia tuňák tamago", "Рол Philadelphia тунець tamago", "Philadelphia tuna tamago roll", "Ролл Philadelphia тунец tamago", "Rol Philadelphia tuńczyk tamago"),
    "salmonSesame": loc("Roll losos v sezamu", "Рол лосось у кунжуті", "Salmon roll in sesame", "Ролл лосось в кунжуте", "Rol łosoś w sezamie"),
    "philadelphiaAvocadoTuna": loc("Roll Philadelphia v avokádu s tuňákem", "Рол Philadelphia в авокадо з тунцем", "Philadelphia roll in avocado with tuna", "Ролл Philadelphia в авокадо с тунцом", "Rol Philadelphia w awokado z tuńczykiem"),
    "fishInNori": loc("Roll ryba v nori", "Рол риба в норі", "Fish in nori roll", "Ролл рыба в нори", "Rol ryba w nori"),
    "autumnRoll": loc("Roll podzimní", "Рол осінній", "Autumn roll", "Осенний ролл", "Rol jesienny"),
    "philadelphiaBonito": loc("Roll Philadelphia Bonito", "Рол Philadelphia Bonito", "Philadelphia Bonito roll", "Ролл Philadelphia Bonito", "Rol Philadelphia Bonito"),
    "lososYaki": loc("Roll Losos Yaki", "Рол лосось Yaki", "Salmon Yaki roll", "Ролл лосось Yaki", "Rol łosoś Yaki"),
    "californiaMasagoTuna": loc("California v masagu s tuňákem", "California в масаго з тунцем", "California roll with masago and tuna", "California в масаго с тунцом", "California w masago z tuńczykiem"),
    "chickenFutomaki": loc("Kuře futomaki", "Курча футомакі", "Chicken futomaki", "Курица футомаки", "Kurczak futomaki"),
    "bakedChicken": loc("Baked kuřecí roll", "Запечений курячий рол", "Baked chicken roll", "Запечённый куриный ролл", "Pieczony rol kurczak"),
    "bonitoClassic": loc("Roll Bonito Classic", "Рол Bonito Classic", "Bonito Classic roll", "Ролл Bonito Classic", "Rol Bonito Classic"),
    "miniCrabStick": loc("Mini roll s krabí tyčinkou", "Міні рол з крабовою паличкою", "Mini roll with crab stick", "Мини-ролл с крабовой палочкой", "Mini rol z paluszkiem krabowym"),
    "salmonRoll": loc("Roll s lososem", "Рол з лососем", "Salmon roll", "Ролл с лососем", "Rol z łososiem"),
    "tunaRoll": loc("Roll s tuňákem", "Рол з тунцем", "Tuna roll", "Ролл с тунцом", "Rol z tuńczykiem"),
    "chickenRoll": loc("Roll s kuřetem", "Рол з курчам", "Chicken roll", "Ролл с курицей", "Rol z kurczakiem"),
    "chickenAvocado": loc("Roll s kuřetem a avokádem", "Рол з курчам і авокадо", "Chicken and avocado roll", "Ролл с курицей и авокадо", "Rol z kurczakiem i awokado"),
    "filaMasagoTeriyaki": loc("Roll Fila masago teriyaki", "Рол Fila masago teriyaki", "Fila masago teriyaki roll", "Ролл Fila masago teriyaki", "Rol Fila masago teriyaki"),
    "lazyChickenMeat": loc("Roll s kuřecím masem Lazy Chicken", "Рол ліниве курча", "Lazy chicken meat roll", "Ролл ленивая курица", "Rol Lazy kurczak"),
}


def resolve_line(raw: str) -> dict | None:
    if SKIP_LINE_RE.search(raw or ""):
        return None
    name, qty, gift = parse_qty_gift(raw)
    if not name:
        return None
    folded = fold(name)
    folded_nopfx = fold(strip_roll_prefix(name))
    # gigantello split "Roll" leftover
    if folded in {"roll", "rolka"}:
        return None

    key = None
    product_id = None
    for candidate in (folded, folded_nopfx, "roll " + folded_nopfx):
        if candidate in SKU_SPECIFIC:
            val = SKU_SPECIFIC[candidate]
            if val.startswith("catalog:"):
                key = val.split(":", 1)[1]
            else:
                product_id = val
            break
        if candidate in SKU:
            val = SKU[candidate]
            if val.startswith("catalog:"):
                key = val.split(":", 1)[1]
            else:
                product_id = val
            break

    if product_id is None and key is None:
        for ck, labels in CATALOG_NAMES.items():
            label_fold = fold(labels["cs"])
            label_nopfx = fold(strip_roll_prefix(labels["cs"]))
            if folded in {label_fold, label_nopfx} or folded_nopfx in {label_fold, label_nopfx}:
                key = ck
                break
        if key is None:
            # heuristic catalog keys
            mapping = [
                ("liny tunak", "lazyTuna"),
                ("lazy tunak", "lazyTuna"),
                ("liny tunakovy", "lazyTuna"),
                ("liny s tunakem", "lazyTuna"),
                ("line kure", "lazyChicken"),
                ("lazy chicken", "lazyChicken"),
                ("line rolka s kuretem", "lazyChicken"),
                ("cake crab", "cakeCrab"),
                ("krabího dortu", "crabCake"),
                ("oranzovym kaviar", "californiaOrangeMasago"),
                ("cervenym masag", "californiaRedMasago"),
                ("cervenym kaviar", "californiaRedMasago"),
                ("mix chicken", "mixChicken"),
                ("cernem sezam", "philadelphiaBlackSesame"),
                ("sezamu black", "philadelphiaBlackSesame"),
                ("s citronem", "philadelphiaLemon") if "philadelphia" in folded else None,
                ("okara", "okara"),
                ("liny mix", "lazyMix"),
                ("valet liny mix", "lazyMix"),
                ("mix kure", "chickenMix"),
                ("fitness", "californiaFitness"),
                ("chci k mori", "chciKMori"),
                ("podzimni", "autumnRoll"),
                ("yaki", "lososYaki"),
                ("kansai", "philadelphiaKansai"),
                ("s mangem", "philadelphiaMango") if "philadelphia" in folded else None,
                ("bonito", "bonitoFillet"),
                ("tamago tempura", "tamagoTempura"),
                ("tempura tamago", "tamagoTempura"),
                ("ryba v nori", "fishInNori"),
                ("avokadu s tunakem", "philadelphiaAvocadoTuna"),
                ("crab chilli", "crabChilli"),
                ("krabem a chilli", "crabChilli"),
                ("horka s lososem", "hotSalmonCrab"),
                ("losos v sezamu", "salmonSesame"),
                ("kure futomaki", "chickenFutomaki"),
                ("baked kureci", "bakedChicken"),
                ("bonito classic", "bonitoClassic"),
                ("krabí tycinkou", "miniCrabStick"),
                ("s kuretem a avokadem", "chickenAvocado"),
                "fila masago teriyaki",
            ]
            # rewrite messy mapping list
            heuristics = [
                ("liny tunakovy", "lazyTuna"),
                ("liny tunak", "lazyTuna"),
                ("lazy tunak", "lazyTuna"),
                ("liny s tunakem", "lazyTuna"),
                ("line kure", "lazyChicken"),
                ("lazy chicken", "lazyChicken"),
                ("line rolka s kuretem", "lazyChicken"),
                ("cake crab", "cakeCrab"),
                ("oranzov", "californiaOrangeMasago"),
                ("cerven", "californiaRedMasago"),
                ("mix chicken", "mixChicken"),
                ("cernem sezam", "philadelphiaBlackSesame"),
                ("black sezam", "philadelphiaBlackSesame"),
                ("sezamu black", "philadelphiaBlackSesame"),
                ("okara", "okara"),
                ("liny mix", "lazyMix"),
                ("valet liny", "lazyMix"),
                ("fitness", "californiaFitness"),
                ("chci k mori", "chciKMori"),
                ("podzimni", "autumnRoll"),
                ("losos yaki", "lososYaki"),
                ("kansai", "philadelphiaKansai"),
                ("ryba v nori", "fishInNori"),
                ("krab chilli", "crabChilli"),
                ("krabem a chilli", "crabChilli"),
                ("tamago tempura", "tamagoTempura"),
                ("tempura tamago", "tamagoTempura"),
                ("futomaki tamago", "futomakiTamago"),
                ("futomak tamago", "futomakiTamago"),
                ("s kuretem a avokadem", "chickenAvocado"),
                ("baked kureci", "bakedChicken"),
                ("bonito classic", "bonitoClassic"),
                ("krabí tycink", "miniCrabStick"),
                ("fila masago teriyaki", "filaMasagoTeriyaki"),
                ("s masagem a teriyaki", "philadelphiaMasagoTeriyakiSauce"),
                ("philadelphia masago teriyaki", "philadelphiaMasagoTeriyaki"),
                ("v sezamu a masago", "californiaSesameMasago"),
                ("v okurce s tunakem", "californiaCucumberTuna"),
                ("california cheese", "californiaCheese"),
                ("dva syry tamago", "dvaSyryTamagoLemon"),
                ("dva syry, tamago", "dvaSyryTamagoLemon"),
                ("zapecena philadelphia", "bakedPhiladelphiaLemon"),
                ("zapeceny tunak s citronem", "bakedTunaLemon"),
                ("mixu sezamu", "philadelphiaSesameMix"),
                ("sezamovem mixu", "philadelphiaSesameMix"),
                ("sezamove smesi", "philadelphiaSesameMix"),
                ("losos yaki", "lososYaki"),
                ("zazvorovou krevet", "gingerShrimp"),
                ("tuna kralovsk", "filaRoyalTuna"),
                ("filetem z tunaka", "royalTunaFillet"),
                ("filetem z bonito", "bonitoFillet"),
                ("kurecim masem mix", "chickenMix"),
                ("mix kure", "chickenMix"),
                ("s kuretem 4", "chickenRoll"),
                ("alaska s krevetami masago", "alaskaShrimpMasago"),
                ("pecene brambory", "bakedPotatoPhiladelphiaShrimp"),
                ("california s lososem a avokadem", "californiaSalmonAvocado"),
                ("syrovy", "cheeseRoll"),
                ("horka s lososem a krabem", "hotSalmonCrab"),
                ("s mangem", "philadelphiaMango"),
                ("tunak tamago", "philadelphiaTunaTamago"),
                ("losos v sezamu", "salmonSesame"),
                ("v avokadu s tunakem", "philadelphiaAvocadoTuna"),
                ("philadelphia bonito", "philadelphiaBonito"),
                ("masagu s tunakem", "californiaMasagoTuna"),
                ("kure futomaki", "chickenFutomaki"),
                ("s kurecim masem lazy", "lazyChickenMeat"),
                ("tunakem a citronem", "philadelphiaTunaLemon"),
                ("s citronem", "philadelphiaLemon"),
                ("krabího dortu", "crabCake"),
                ("cake crab", "cakeCrab"),
                ("s lososem 4", "salmonRoll"),
                ("s tunakem 4", "tunaRoll"),
            ]
            for needle, ck in heuristics:
                if needle in folded or needle in folded_nopfx:
                    key = ck
                    break

    if product_id:
        item: dict = {"productId": product_id}
    elif key:
        item = {"catalogKey": key}
    else:
        slug = re.sub(r"[^a-z0-9]+", " ", folded_nopfx or folded).strip()
        slug = "".join(w.capitalize() if i else w for i, w in enumerate(slug.split()))
        slug = slug[0].lower() + slug[1:] if slug else "unknownLine"
        item = {"catalogKey": slug}
        if slug not in CATALOG_NAMES:
            CATALOG_NAMES[slug] = loc(name, name, name, name, name)

    if qty is not None:
        item["quantity"] = qty
    if gift:
        item["gift"] = True
    return item


def parse_included(details: list[dict]) -> dict:
    chopsticks = None
    piece = None
    soy = ginger = wasabi = None
    for row in details or []:
        kind = (row.get("kind") or "").upper()
        detail = row.get("detail") or ""
        nums = [int(x) for x in re.findall(r"(\d+)", detail)]
        if kind == "CHOPSTICKS" and nums:
            chopsticks = nums[0]
        elif kind == "ROLLS" and nums:
            piece = nums[0]
        elif kind == "SIDES" and len(nums) >= 3:
            soy, ginger, wasabi = nums[0], nums[1], nums[2]
        elif kind == "SIDES" and len(nums) == 1:
            soy = ginger = wasabi = nums[0]
    out: dict = {}
    if chopsticks is not None:
        out["chopsticksCount"] = chopsticks
    if soy is not None:
        out["sides"] = {"soy": soy, "ginger": ginger, "wasabi": wasabi}
    if piece is not None:
        out["pieceCount"] = piece
    return out


def extract_js_objects(path: Path) -> list[tuple[str, dict]]:
    text = path.read_text(encoding="utf-8")
    found = []
    for m in re.finditer(r'const id = "([^"]+)";\s*const existing = col.findOne\(\{ _id: id \}\);\s*const patch = (\{.*?\});', text, re.S):
        pid, raw = m.group(1), m.group(2)
        try:
            obj = json.loads(raw)
        except json.JSONDecodeError:
            continue
        found.append((pid, obj))
    return found


def merge_lines(lines: list[str]) -> list[str]:
    out = []
    buf = ""
    for raw in lines:
        for part in re.split(r"[\n\r]+", raw):
            s = part.strip()
            if not s:
                continue
            if fold(s) in {"roll", "rolka"}:
                buf = s
                continue
            if buf:
                s = f"{buf} {s}"
                buf = ""
            out.append(s)
    return out


def ingest_patch(acc: dict, pid: str, patch: dict) -> None:
    sc = (patch.get("setContentByLocale") or {}).get("cs") or {}
    lines = merge_lines(sc.get("compositionLines") or [])
    if not lines:
        return
    items = []
    for line in lines:
        item = resolve_line(line)
        if item:
            items.append(item)
    if not items:
        return
    rec = acc.get(pid, {"items": items})
    rec["items"] = items
    rec.update(parse_included(sc.get("included") or []))
    acc[pid] = rec


def ingest_migrate_cs(acc: dict) -> None:
    for path in sorted(MIG.glob("migrate-create-set-*.mongosh.js")):
        text = path.read_text(encoding="utf-8")
        pid_m = re.search(r'const productId = "([^"]+)"', text)
        if not pid_m:
            continue
        pid = pid_m.group(1)
        if pid in acc:
            continue
        # first compositionLines array
        m = re.search(r"compositionLines:\s*\[(.*?)\]", text, re.S)
        if not m:
            continue
        lines = merge_lines(re.findall(r'"([^"]*)"', m.group(1)))
        items = [x for x in (resolve_line(l) for l in lines) if x]
        if not items:
            continue
        rec = {"items": items}
        inc = re.search(r"kind:\s*\"SIDES\".*?detail:\s*\"([^\"]+)\"", text, re.S)
        chops = re.search(r"kind:\s*\"CHOPSTICKS\".*?detail:\s*\"([^\"]+)\"", text, re.S)
        rolls = re.search(r"kind:\s*\"ROLLS\".*?detail:\s*\"([^\"]+)\"", text, re.S)
        rec.update(parse_included([
            {"kind": "CHOPSTICKS", "detail": chops.group(1) if chops else ""},
            {"kind": "SIDES", "detail": inc.group(1) if inc else ""},
            {"kind": "ROLLS", "detail": rolls.group(1) if rolls else ""},
        ]))
        acc[pid] = rec


def ingest_happiness_and_fixes(acc: dict) -> None:
    # pohodicka / cervencovy from fix-sets-weights
    text = (MIG / "fix-sets-weights-and-composition-from-legacy.mongosh.js").read_text(encoding="utf-8")
    for pid, block in re.findall(r"(set_\w+):\s*\{(.*?)\n  \},", text, re.S):
        m = re.search(r"compositionLines:\s*\[(.*?)\]", block, re.S)
        if not m:
            continue
        lines = merge_lines(re.findall(r'"([^"]*)"', m.group(1)))
        items = [x for x in (resolve_line(l) for l in lines) if x]
        if items:
            rec = acc.get(pid, {})
            rec["items"] = items
            acc[pid] = rec

    hap = MIG / "migrate-set-sushi2kg-happiness.mongosh.js"
    if hap.exists():
        text = hap.read_text(encoding="utf-8")
        m = re.search(r"compositionLines:\s*\[(.*?)\]", text, re.S)
        if m:
            lines = merge_lines(re.findall(r'"([^"]*)"', m.group(1)))
            items = [x for x in (resolve_line(l) for l in lines) if x]
            if items:
                acc["set_sushi2kgHappiness"] = {"items": items, "chopsticksCount": 4, "sides": {"soy": 3, "ginger": 3, "wasabi": 3}, "pieceCount": 64}


def main() -> None:
    names_json = json.loads((RES / "shop-product-names.json").read_text(encoding="utf-8"))
    acc: dict = {}
    for path in [MIG / "sync-legacy-sets-catalog.mongosh.js", MIG / "sync-legacy-fish-dogs-catalog.mongosh.js"]:
        if path.exists():
            for pid, patch in extract_js_objects(path):
                ingest_patch(acc, pid, patch)
    ingest_migrate_cs(acc)
    ingest_happiness_and_fixes(acc)

    # drop unknown products
    acc = {k: v for k, v in acc.items() if k in names_json}

    used_keys = sorted({item["catalogKey"] for rec in acc.values() for item in rec["items"] if item.get("catalogKey")})
    item_names = {k: CATALOG_NAMES[k] for k in used_keys if k in CATALOG_NAMES}
    missing = [k for k in used_keys if k not in CATALOG_NAMES]
    if missing:
        raise SystemExit(f"Missing catalog names for keys: {missing}")

    (RES / "set-content-map.json").write_text(json.dumps(acc, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (RES / "shop-set-item-names.json").write_text(json.dumps(item_names, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {len(acc)} sets, {len(item_names)} catalog keys")


if __name__ == "__main__":
    main()
