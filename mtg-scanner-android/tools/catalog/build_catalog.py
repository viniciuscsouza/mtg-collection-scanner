#!/usr/bin/env python3
"""Build the offline card catalog database from Scryfall bulk JSONL.

Usage:
    build_catalog.py <all-cards.jsonl.gz> <out.db> [--sets code1,code2,...]

Streams the bulk file, keeps only the minimal fields the scanner needs
(see project.md: Card Catalog), and creates the indexes the matching
engine relies on: (set_code, number_norm) and (name_norm).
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


def norm_name(name: str) -> str:
    s = unicodedata.normalize("NFD", name.lower())
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    s = PUNCT_RE.sub(" ", s)
    s = SPACE_RE.sub(" ", s).strip()
    return s


def norm_number(number: str) -> str:
    return LEADING_ZEROS_RE.sub(r"\1", number.strip().lower())


def is_variant(card: dict) -> int:
    if card.get("frame_effects"):
        return 1
    if card.get("stamps"):
        return 1
    return 0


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
    con = sqlite3.connect(args.out)
    cur = con.cursor()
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

    total = 0
    kept = 0
    batch = []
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
            finishes = card.get("finishes") or ["nonfoil"]
            row = (
                card["id"],
                card["name"],
                code,
                number,
                norm_number(number),
                lang,
                card.get("rarity"),
                ",".join(finishes),
                is_variant(card),
                1 if card.get("is_promo") else 0,
                norm_name(card["name"]),
            )
            batch.append(row)
            kept += 1
            if len(batch) >= 5000:
                cur.executemany(
                    "INSERT OR REPLACE INTO cards (scryfall_id, name, set_code, collector_number,"
                    " number_norm, lang, rarity, finishes, is_variant, is_promo, name_norm)"
                    " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                    batch,
                )
                batch.clear()
    if batch:
        cur.executemany(
            "INSERT OR REPLACE INTO cards (scryfall_id, name, set_code, collector_number,"
            " number_norm, lang, rarity, finishes, is_variant, is_promo, name_norm)"
            " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
            batch,
        )

    cur.execute("CREATE INDEX idx_set_number ON cards(set_code, number_norm)")
    cur.execute("CREATE INDEX idx_name ON cards(name_norm)")
    cur.execute("CREATE INDEX idx_name_tokens ON cards(name)")
    con.commit()
    cur.execute("VACUUM")
    con.commit()
    con.close()
    print(json.dumps({"bulk_rows": total, "catalog_rows": kept, "out": args.out}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
