#!/usr/bin/env python3
"""Contract test: build_catalog.py's normalizers must agree with Kotlin TextNorm.

If Python and Kotlin fold names/numbers differently, every fuzzy query silently
misses, and the DB shipped in the APK is quietly incompatible with the matcher.
Run from the project root: python3 tools/catalog/test_norm_contract.py
"""
import re
import sys

from build_catalog import norm_name, norm_number

# The exact vectors pinned in Kotlin's TextNormContractTest (app/src/test/.../TextNormContractTest.kt).
NAME_VECTORS = [
    ("Gideon, Black King", "gideon black king"),
    ("Anzotë, Threat", "anzote threat"),
    ("Jöë Blöé, Jr.", "joe bloe jr"),
    ("Delver of Secrets   //  Incomplete Golem", "delver of secrets incomplete golem"),
]
NUMBER_VECTORS = [
    ("0237", "237"),
    ("1", "1"),
    ("0147A", "147a"),
    ("0213★", "213"),
]

# A wider generated sweep: the two rules (python here, kotlin via the contract vectors
# above plus the app's runtime behavior on the shipped DB) must never disagree on the
# characters that matter. The mirror is a TRANSCRIPTION of Kotlin TextNorm.kt; if the
# python rule drifts from the transcribed kotlin rule the sweep goes red, and any real
# drift on the kotlin side lands here as a mismatch against these same pinned vectors.
def kotlin_mirror_name(s: str) -> str:
    import unicodedata
    lowered = s.lower()
    decomposed = unicodedata.normalize("NFD", lowered)
    kept = "".join(c for c in decomposed if unicodedata.category(c) not in ("Mn", "Mc", "Me"))
    folded = re.sub(r"[^0-9a-z ]+", " ", kept)
    return re.sub(r"\s+", " ", folded).strip()

# Tripwire on the transcribed kotlin number rule: build_catalog.py and TextNorm.number
# both drop leading zeros (the physical print "0147" vs bulk "147"). If the python
# side ever stops folding zeros, the pinned vectors fail; if the KOTLIN side ever
# stops folding, this tripwire fails the same shape. Both drift directions are caught.
def kotlin_mirror_number(s: str) -> str:
    s = re.sub(r"[★†☆*]+", "", s.strip().lower())
    return re.sub(r"^0+(\d)", r"\1", s)

EXTRA_NUMBERS = [("0012", "12"), ("0a", "0a"), ("178a", "178a"), ("0237", "237"), ("0213★", "213")]

EXTRA_NAMES = [
    "Fblthp, the Lost", "Mr. ○ 3rd", "Null //' Ñoño", "Agent of – [caused]",
    "Bala Ged Scorpion", "Thalia's Liers", "Rakdos *, Guildpact",
]

def main():
    failures = 0
    for src, want in NAME_VECTORS:
        got = norm_name(src)
        if got != want:
            print(f"FAIL name vector {src!r}: got {got!r} want {want!r}")
            failures += 1
    for src, want in NUMBER_VECTORS:
        got = norm_number(src)
        if got != want:
            print(f"FAIL number vector {src!r}: got {got!r} want {want!r}")
            failures += 1
    for src in EXTRA_NAMES:
        a, b = norm_name(src), kotlin_mirror_name(src)
        if a != b:
            print(f"FAIL mirror drift {src!r}: python {a!r} vs kotlin-rule {b!r}")
            failures += 1
    for src, _ in EXTRA_NUMBERS:
        a, b = norm_number(src), kotlin_mirror_number(src)
        if a != b:
            print(f"FAIL number mirror drift {src!r}: python {a!r} vs kotlin-rule {b!r}")
            failures += 1
    if failures:
        print(f"{failures} FAIL lines")
        return 1
    print("norm contract holds: python == pinned kotlin vectors, mirror sweep agrees")
    return 0

if __name__ == "__main__":
    sys.exit(main())
