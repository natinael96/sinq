"""Convert መዝሙረ ዳዊት.json (Amharic) and መዝሙረ ዳዊት (2).json (Ge'ez) into
Sinq's app/src/main/assets/content/bible/{am-1980,gez}/books/19-psalms.json
(and 19-psalms-1962.json) with LXX 1..150 numbering.
"""

from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BIBLE_DIR = ROOT / "app" / "src" / "main" / "assets" / "content" / "bible"

STRONG_TAG = re.compile(r'\|strong="[A-Za-z0-9_]+"')
LEADING_VERSE_WITH_REF = re.compile(r"^(\d+)\s+-\s+(\d+፥\d+)\s+(.+?።)\s+([፩-፼]+(?:\.[፩-፼]+)?)\s+(.*)$")
LEADING_VERSE = re.compile(r"^(\d+)\s+(?:([፩-፼]+(?:\.[፩-፼]+)?)\s+)?(.*)$")
STANDALONE_REF = re.compile(r"^(?:\[\]\s*)?-\s*(\d+፥\d+)\s+(.+)$")
TRAILING_REF = re.compile(r"\s*(?:\[\]\s*)?-\s*(\d+፥\d+)\s+([^-\n]+)$")
PSALM_HEADER_AM = re.compile(r"^መዝሙር\s+")
PSALM_HEADER_GEZ = re.compile(r"^በግእዙ\s+መዝሙር\s+")
HEBREW_PREFIX = re.compile(r"[\u0590-\u05FF]+\s*")
SPACE_BEFORE_PUNCT = re.compile(r"\s+([።፤፥፣፡])")
MULTI_SPACE = re.compile(r"[ \t]{2,}")
STRAY_SYMBOLS = re.compile(r"[`#*=\u0306<>]")


def clean_text(text: str) -> str:
    text = STRONG_TAG.sub("", text)
    text = HEBREW_PREFIX.sub("", text)
    text = text.replace("ቤት ll*", "").replace("ll*", "")
    text = STRAY_SYMBOLS.sub("", text)
    text = SPACE_BEFORE_PUNCT.sub(r"\1", text)
    text = MULTI_SPACE.sub(" ", text)
    return text.strip()


def normalize_gez_chapters(chapters: list[dict]) -> list[dict]:
    """Split ch.38 at 'በግእዙ መዝሙር ፴፱' if ch.39 was merged into it."""
    out = []
    for ch in chapters:
        if ch["number"] == 38:
            blocks = ch["blocks"]
            split_idx = next(
                (i for i, b in enumerate(blocks) if i > 0 and b.get("text", "").startswith("በግእዙ መዝሙር ፴፱")),
                None,
            )
            if split_idx is not None:
                out.append({"number": 38, "blocks": blocks[:split_idx]})
                out.append({"number": 39, "blocks": blocks[split_idx:]})
                continue
        out.append(ch)
    return out


def parse_chapter(ch: dict, is_geez: bool) -> tuple[int, list[dict], list[dict]]:
    ch_num = int(ch["number"])
    headings = []
    verses = []
    for blk in ch.get("blocks", []):
        btype = blk.get("type", "paragraph")
        btext = blk.get("text", "").strip()
        if not btext:
            continue

        if PSALM_HEADER_AM.match(btext) or PSALM_HEADER_GEZ.match(btext):
            headings.append({"style": "ms1", "kind": "major", "text": clean_text(btext), "before": len(verses) + 1})
            continue

        if btype == "heading" or (HEBREW_PREFIX.match(btext) and not LEADING_VERSE.match(btext)):
            cleaned_h = clean_text(btext)
            if cleaned_h:
                headings.append({"style": "s1", "kind": "section", "text": cleaned_h, "before": len(verses) + 1})
            continue

        if is_geez and not verses and not LEADING_VERSE.match(btext):
            cleaned_h = clean_text(btext)
            if cleaned_h:
                headings.append({"style": "d", "kind": "descriptive", "text": cleaned_h, "before": 1})
            continue

        m_ref = STANDALONE_REF.match(btext)
        if m_ref and verses:
            verses[-1].setdefault("refs", []).append({"origin": m_ref.group(1), "target": m_ref.group(2).strip()})
            continue

        refs = []
        m_vr = LEADING_VERSE_WITH_REF.match(btext)
        if m_vr:
            v_num = int(m_vr.group(1))
            refs.append({"origin": m_vr.group(2), "target": m_vr.group(3).strip()})
            body = m_vr.group(5)
        else:
            m_v = LEADING_VERSE.match(btext)
            if m_v:
                v_num = int(m_v.group(1))
                body = m_v.group(3)
                m_tail = TRAILING_REF.search(body)
                if m_tail:
                    refs.append({"origin": m_tail.group(1), "target": m_tail.group(2).strip()})
                    body = body[: m_tail.start()]
            else:
                # Continuation hemistich of the previous verse
                m_tail = TRAILING_REF.search(btext)
                if m_tail and verses:
                    verses[-1].setdefault("refs", []).append({"origin": m_tail.group(1), "target": m_tail.group(2).strip()})
                    btext = btext[: m_tail.start()]
                cleaned_cont = clean_text(btext)
                if cleaned_cont and cleaned_cont not in {".", "።"} and verses:
                    verses[-1]["t"] = f"{verses[-1]['t']} {cleaned_cont}".strip()
                continue

        cleaned = clean_text(body)
        if not cleaned or cleaned in {".", "።"}:
            continue

        v_obj = {"n": v_num, "t": cleaned}
        if refs:
            v_obj["refs"] = refs
        verses.append(v_obj)

    return ch_num, headings, verses


def renumber_verses(verses: list[dict], start: int = 1) -> list[dict]:
    return [{**v, "n": start + i} for i, v in enumerate(verses)]


def masoretic_to_lxx(parsed: list[tuple[int, list[dict], list[dict]]]) -> list[dict]:
    by_num = {n: (h, v) for n, h, v in parsed}
    lxx: list[dict] = []

    def add(lxx_n: int, headings: list[dict], verses: list[dict]) -> None:
        ch = {"n": lxx_n, "verses": verses}
        if headings:
            ch["headings"] = headings
        lxx.append(ch)

    for n in range(1, 9):
        add(n, *by_num[n])

    # Masoretic 9 + 10 -> LXX 9
    h9, v9 = by_num[9]
    h10, v10 = by_num[10]
    h9_merged = [h for h in h10 if h["style"] == "ms1"] or h9
    add(9, h9_merged, renumber_verses(v9 + v10))

    for n in range(11, 114):
        add(n - 1, *by_num[n])

    # Masoretic 114 + 115 -> LXX 113
    h114, v114 = by_num[114]
    h115, v115 = by_num[115]
    h113_merged = [h for h in h114 if h["style"] == "ms1"] or h115
    add(113, h113_merged, renumber_verses(v114 + v115))

    # Masoretic 116 -> LXX 114 (v.1..9) + LXX 115 (v.10..end)
    h116, v116 = by_num[116]
    split116 = next((i for i, v in enumerate(v116) if v["n"] >= 10), len(v116) // 2)
    add(114, [h for h in h116 if h["style"] == "ms1"], renumber_verses(v116[:split116]))
    add(115, [], renumber_verses(v116[split116:]))

    for n in range(117, 147):
        add(n - 1, *by_num[n])

    # Masoretic 147 -> LXX 146 (v.1..11) + LXX 147 (v.12..end)
    h147, v147 = by_num[147]
    split147 = next((i for i, v in enumerate(v147) if v["n"] >= 12), len(v147) // 2)
    add(146, [h for h in h147 if h["style"] == "ms1"], renumber_verses(v147[:split147]))
    add(147, [], renumber_verses(v147[split147:]))

    for n in range(148, 151):
        add(n, *by_num[n])

    return lxx


def convert_psalms(src_path: Path, edition: str, is_geez: bool) -> tuple[dict, int, int]:
    raw = json.loads(src_path.read_text(encoding="utf-8"))
    chapters_in = normalize_gez_chapters(raw["chapters"]) if is_geez else raw["chapters"]
    parsed = [parse_chapter(ch, is_geez) for ch in chapters_in]

    if is_geez:
        chapters_out = []
        for n, headings, verses in parsed:
            ch_out = {"n": n, "verses": verses}
            if headings:
                ch_out["headings"] = headings
            chapters_out.append(ch_out)
    else:
        chapters_out = masoretic_to_lxx(parsed)

    total_verses = sum(len(c["verses"]) for c in chapters_out)
    book_out = {
        **({"edition": edition} if edition == "am-1980" else {}),
        "book": "PSA",
        "usfm_id": "PSA",
        "order": 19,
        "chapters": chapters_out,
    }
    return book_out, len(chapters_out), total_verses


def write_minified(path: Path, data: object) -> None:
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def update_meta(edition: str, ch_count: int, v_count: int) -> tuple[int, int, int]:
    meta_path = BIBLE_DIR / edition / "meta.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    for b in meta["books"]:
        if b["id"] == "PSA":
            b["chapters"] = ch_count
            b["verses"] = v_count
            break
    total_books = len(meta["books"])
    total_chapters = sum(b["chapters"] for b in meta["books"])
    total_verses = sum(b["verses"] for b in meta["books"])
    meta["stats"] = {"books": total_books, "chapters": total_chapters, "verses": total_verses}
    write_minified(meta_path, meta)
    print(f"{edition} PSA: {ch_count} ch, {v_count} v -> total {total_books} books, {total_chapters} ch, {total_verses} v")
    return total_books, total_chapters, total_verses


def main() -> None:
    am_book, am_ch, am_v = convert_psalms(ROOT / "መዝሙረ ዳዊት.json", "am-1980", is_geez=False)
    write_minified(BIBLE_DIR / "am-1980" / "books" / "19-psalms.json", am_book)
    write_minified(BIBLE_DIR / "am-1980" / "books" / "19-psalms-1962.json", am_book)
    am_stats = update_meta("am-1980", am_ch, am_v)

    gez_book, gez_ch, gez_v = convert_psalms(ROOT / "መዝሙረ ዳዊት (2).json", "gez", is_geez=True)
    write_minified(BIBLE_DIR / "gez" / "books" / "19-psalms.json", gez_book)
    gez_stats = update_meta("gez", gez_ch, gez_v)

    catalog_path = BIBLE_DIR / "catalog.json"
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    for ed in catalog.get("editions", []):
        if ed["id"] == "am-1980":
            ed["stats"] = {"books": am_stats[0], "chapters": am_stats[1], "verses": am_stats[2]}
        elif ed["id"] == "gez":
            ed["stats"] = {"books": gez_stats[0], "chapters": gez_stats[1], "verses": gez_stats[2]}
    write_minified(catalog_path, catalog)


if __name__ == "__main__":
    main()
