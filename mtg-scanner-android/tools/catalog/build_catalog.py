#!/usr/bin/env python3
"""Build the offline card catalog database from Scryfall bulk JSONL.

Usage:
    build_catalog.py <all-cards.jsonl.gz> <out.db> [--sets code1,code2,...]

Streams the bulk file, keeps only the minimal fields the scanner needs
(see project.md: Card Catalog), and creates the indexes the matching
engine relies on: (set_code, number_norm), (number_norm), (name_norm),
and card_aliases (alias_norm).
"""
import argparse
import gzip
import json
import re
import sqlite3
import sys
import unicodedata

PUNCT_RE = re.compile(r"[^0-9a-z ]+")
SPACE_RE = re.compile(r"\s+")
LEADING_ZEROS_RE = re.compile(r"^0+(\d)")
STAR_RE = re.compile(r"[★†☆*]+")
NUM_PREFIX_RE = re.compile(r"^(\d+)")

PROMO_SETS = {
    "plst", "ptc", "prm", "sld", "slc", "slu", "slp",
    "cmb1", "cmb2", "mb1", "mb2", "me1", "me2", "me3", "me4",
    "vma", "tpr", "pz1", "pz2", "td0", "td2", "30a",
}
PROMO_SET_TYPES = {
    "promo", "memorabilia", "token", "minigame", "vanguard", "box",
    "masterpiece", "from_the_vault", "spellbook", "treasure_chest",
    "arsenal", "funny",
}
REGULAR_SET_TYPES = {
    "core", "expansion", "masters", "commander", "draft_innovation",
}
WC_SET_RE = re.compile(r"^wc\d{2}$")


def norm_name(name: str) -> str:
    s = unicodedata.normalize("NFD", name.lower())
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    s = PUNCT_RE.sub(" ", s)
    s = SPACE_RE.sub(" ", s).strip()
    return s


def norm_number(number: str) -> str:
    s = STAR_RE.sub("", number.strip().lower())
    return LEADING_ZEROS_RE.sub(r"\1", s)


def is_variant(card: dict) -> int:
    if card.get("frame_effects"):
        return 1
    if card.get("stamps"):
        return 1
    if card.get("variation"):
        return 1
    if card.get("full_art"):
        return 1
    if card.get("textless"):
        return 1
    if (card.get("border_color") or "").lower() in ("gold", "borderless"):
        return 1
    if (card.get("layout") or "").lower() == "art_series":
        return 1
    if (card.get("security_stamp") or "").lower() == "acorn":
        return 1
    return 0


def is_promo(card: dict, code: str) -> int:
    if card.get("promo") or card.get("is_promo"):
        return 1
    if card.get("digital") or card.get("oversized"):
        return 1
    if (card.get("set_type") or "").lower() in PROMO_SET_TYPES:
        return 1
    if code in PROMO_SETS or WC_SET_RE.match(code):
        return 1
    return 0


def _released_key(released_at: str) -> int:
    # Convert "YYYY-MM-DD" into negative YYYYMM integer so newer sets sort first.
    parts = (released_at or "").split("-")
    if len(parts) >= 2 and parts[0].isdigit() and parts[1].isdigit():
        return -(int(parts[0]) * 100 + int(parts[1]))
    if parts and parts[0].isdigit():
        return -(int(parts[0]) * 100)
    return 0


def _number_sort_key(num_norm: str) -> tuple:
    m = NUM_PREFIX_RE.match(num_norm)
    return (0, int(m.group(1)), num_norm) if m else (1, 0, num_norm)


def _collect_aliases(card: dict, primary_norm: str) -> set[str]:
    aliases: set[str] = set()
    layout = (card.get("layout") or "").lower()
    is_art_series = layout == "art_series"

    def add_alias(raw: str | None) -> None:
        if not raw:
            return
        n = norm_name(raw)
        if n and len(n) >= 2 and n != primary_norm:
            aliases.add(n)

    def add_faces_from_title(raw_title: str | None) -> None:
        if not raw_title or " // " not in raw_title:
            return
        parts = [p.strip() for p in raw_title.split(" // ")]
        if is_art_series and len(parts) == 2 and parts[0] == parts[1]:
            return
        for part in parts:
            if len(part) >= 3:
                add_alias(part)

    printed = card.get("printed_name")
    add_alias(printed)
    add_faces_from_title(card.get("name"))
    add_faces_from_title(printed)

    for face in card.get("card_faces") or []:
        face_name = face.get("name")
        face_printed = face.get("printed_name")
        if is_art_series and face_name and face_name in (card.get("name") or "").split(" // "):
            continue
        if face_name and len(face_name) >= 3:
            add_alias(face_name)
        if face_printed and len(face_printed) >= 3:
            add_alias(face_printed)

    return aliases


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("bulk")
    ap.add_argument("out")
    ap.add_argument("--sets", default=None, help="comma separated set codes to keep")
    ap.add_argument("--langs", default=None, help="comma separated langs to keep (e.g. en,pt)")
    args = ap.parse_args()

    keep_sets = set(s.strip().lower() for s in args.sets.split(",")) if args.sets else None
    keep_langs = set(s.strip().lower() for s in args.langs.split(",")) if args.langs else None

    src = gzip.open(args.bulk, "rt", encoding="utf-8")
    total = 0
    records = []
    with src:
        for line in src:
            line = line.strip()
            if not line:
                continue
            total += 1
            card = json.loads(line)
            code = (card.get("set") or "").lower()
            if keep_sets and code not in keep_sets:
                continue
            lang = (card.get("lang") or "en").lower()
            if keep_langs and lang not in keep_langs:
                continue
            number = str(card.get("collector_number") or "")
            num_norm = norm_number(number)
            finishes = card.get("finishes") or ["nonfoil"]
            variant_flag = is_variant(card)
            promo_flag = is_promo(card, code)
            set_type = (card.get("set_type") or "").lower()
            set_type_rank = 0 if set_type in REGULAR_SET_TYPES else 1
            primary_norm = norm_name(card["name"])
            aliases = _collect_aliases(card, primary_norm)
            sort_key = (
                variant_flag,
                promo_flag,
                set_type_rank,
                _released_key(card.get("released_at") or ""),
                0 if lang == "en" else 1,
                _number_sort_key(num_norm),
            )
            row = (
                card["id"],
                card["name"],
                code,
                number,
                num_norm,
                lang,
                card.get("rarity"),
                ",".join(finishes),
                variant_flag,
                promo_flag,
                primary_norm,
            )
            records.append((sort_key, row, aliases))

    # Canonical priority ordering ensures lower row IDs belong to standard regular printings.
    records.sort(key=lambda item: item[0])

    con = sqlite3.connect(args.out)
    cur = con.cursor()
    cur.execute("DROP TABLE IF EXISTS card_aliases")
    cur.execute("DROP TABLE IF EXISTS cards")
    cur.execute(
        """
        CREATE TABLE cards (
            id INTEGER PRIMARY KEY,
            scryfall_id TEXT NOT NULL UNIQUE,
            name TEXT NOT NULL,
            set_code TEXT NOT NULL,
            collector_number TEXT NOT NULL,
            number_norm TEXT NOT NULL,
            lang TEXT NOT NULL DEFAULT 'en',
            rarity TEXT,
            finishes TEXT NOT NULL,
            is_variant INTEGER NOT NULL DEFAULT 0,
            is_promo INTEGER NOT NULL DEFAULT 0,
            name_norm TEXT NOT NULL
        )
        """
    )
    cur.execute(
        """
        CREATE TABLE card_aliases (
            alias_norm TEXT NOT NULL,
            card_id INTEGER NOT NULL
        )
        """
    )

    card_rows = [rec[1] for rec in records]
    cur.executemany(
        "INSERT OR REPLACE INTO cards (scryfall_id, name, set_code, collector_number,"
        " number_norm, lang, rarity, finishes, is_variant, is_promo, name_norm)"
        " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
        card_rows,
    )

    alias_rows = []
    for idx, (_, _, aliases) in enumerate(records, start=1):
        for alias_norm in aliases:
            alias_rows.append((alias_norm, idx))
    if alias_rows:
        cur.executemany(
            "INSERT INTO card_aliases (alias_norm, card_id) VALUES (?,?)",
            alias_rows,
        )

    cur.execute("CREATE INDEX idx_set_number ON cards(set_code, number_norm)")
    cur.execute("CREATE INDEX idx_number_norm ON cards(number_norm)")
    cur.execute("CREATE INDEX idx_name ON cards(name_norm)")
    cur.execute("CREATE INDEX idx_alias_norm ON card_aliases(alias_norm)")
    cur.execute("CREATE INDEX idx_alias_card ON card_aliases(card_id)")
    con.commit()
    cur.execute("VACUUM")
    con.commit()
    con.close()
    print(
        json.dumps(
            {
                "bulk_rows": total,
                "catalog_rows": len(card_rows),
                "alias_rows": len(alias_rows),
                "out": args.out,
            }
        )
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
