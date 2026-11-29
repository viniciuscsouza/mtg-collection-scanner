#!/usr/bin/env python3
"""Pick diverse test cards from the built catalog and download their Scryfall scans.

Usage: fetch_test_photos.py <all-cards.jsonl.gz> <catalog.db> <out_dir>

Images come from the bulk's own image_uris, so every photo is guaranteed to match a
catalog row. File names are "<set>_<collector>.<ext>" which CorePipelineTest parses.
"""
import json
import os
import random
import sqlite3
import sys
import urllib.request
import gzip

PREFERRED_NAMES = [
    "Lightning Bolt",          # short single word
    "Counterspell",            # classic footer
    "Ghalta, Primal Hunger",   # comma in name
    "Dack's Duplicate",        # apostrophe in name
    "Tarmogoyf",               # modern footer with symbol letters
    "Path to Exile",           # name with spaces
]

random.seed(100)


def pick_rows(db_path):
    con = sqlite3.connect(db_path)
    con.row_factory = sqlite3.Row
    picked = {}

    for name in PREFERRED_NAMES:
        row = con.execute(
            "SELECT * FROM cards WHERE name = ? AND lang = 'en' AND is_variant = 0 LIMIT 1",
            (name,),
        ).fetchone()
        if row:
            picked[row["scryfall_id"]] = dict(row)

    # English commons/uncommons spread over many sets, small and long collector numbers
    for row in con.execute(
        """
        SELECT * FROM cards
        WHERE lang = 'en' AND is_variant = 0 AND rarity IN ('common','uncommon')
          AND LENGTH(collector_number) <= 3
          AND set_code NOT IN (SELECT set_code FROM cards WHERE 0)
        GROUP BY set_code
        HAVING COUNT(*) > 50
        ORDER BY RANDOM() LIMIT 12
        """
    ):
        picked[row["scryfall_id"]] = dict(row)

    # long / 4-digit collector numbers (recent sets)
    for row in con.execute(
        "SELECT * FROM cards WHERE lang='en' AND is_variant=0 AND LENGTH(collector_number) >= 4 ORDER BY RANDOM() LIMIT 3"
    ):
        picked[row["scryfall_id"]] = dict(row)

    # cards with letter suffixes (showcase/extended variants have numbers like 12a)
    for row in con.execute(
        "SELECT * FROM cards WHERE lang='en' AND collector_number GLOB '[0-9][0-9][0-9][a-z]' ORDER BY RANDOM() LIMIT 2"
    ):
        picked[row["scryfall_id"]] = dict(row)

    # Portuguese prints: exact number match + PT name fuzzy exercise
    for row in con.execute(
        "SELECT * FROM cards WHERE lang='pt' AND is_variant=0 AND rarity IN ('common','uncommon') ORDER BY RANDOM() LIMIT 4"
    ):
        picked[row["scryfall_id"]] = dict(row)

    con.close()
    return list(picked.values())


def main():
    bulk, db, out_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    os.makedirs(out_dir, exist_ok=True)
    rows = pick_rows(db)
    wanted = {r["scryfall_id"]: r for r in rows}
    print(f"picked {len(wanted)} cards")

    # stream the bulk to recover image_uris for the picked ids
    found = {}
    with gzip.open(bulk, "rt", encoding="utf-8") as src:
        for line in src:
            if not wanted:
                break
            card = json.loads(line)
            cid = card.get("id")
            if cid in wanted:
                uri = (card.get("image_uris") or {}).get("large")
                if uri:
                    found[cid] = (wanted.pop(cid), uri)

    manifest = []
    for cid, (row, uri) in found.items():
        ext = ".png" if ".png" in uri else ".jpg"
        fname = f"{row['set_code']}_{row['collector_number']}{ext}"
        fpath = os.path.join(out_dir, fname)
        if not os.path.exists(fpath):
            print(f"downloading {fname}")
            urllib.request.urlretrieve(uri, fpath)
        manifest.append(
            {
                "file": fname,
                "scryfall_id": row["scryfall_id"],
                "name": row["name"],
                "set_code": row["set_code"],
                "collector_number": row["collector_number"],
                "lang": row["lang"],
            }
        )

    with open(os.path.join(out_dir, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=1)
    print(f"done: {len(manifest)} photos in {out_dir}")
    missing = len(rows) - len(found)
    if missing:
        print(f"warning: {missing} picked cards had no image in bulk")


if __name__ == "__main__":
    main()
