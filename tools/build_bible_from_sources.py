"""Build Sinq's Amharic (am-1980) and Ge'ez (gez) Bible assets from the local
93-book source folders, preserving the existing 150 LXX Psalms.

Reads : መጽሐፍ ቅዱስ ሰማንያ አሐዱ በአማርኛ/*.json
        መጽሐፍ ቅዱስ ሰማንያ አሐዱ በግእዝ/*.json
        app/src/main/assets/content/bible/canon.json
Writes: app/src/main/assets/content/bible/{am-1980,gez}/books/*.json
        app/src/main/assets/content/bible/{am-1980,gez}/meta.json
        app/src/main/assets/content/bible/catalog.json
"""

from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BIBLE_DIR = ROOT / "app" / "src" / "main" / "assets" / "content" / "bible"
AM_SRC = ROOT / "መጽሐፍ ቅዱስ ሰማንያ አሐዱ በአማርኛ"
GEZ_SRC = ROOT / "መጽሐፍ ቅዱስ ሰማንያ አሐዱ በግእዝ"

STRONG_TAG = re.compile(r'\|strong="[A-Za-z0-9_]+"')
LEADING_VERSE_WITH_REF = re.compile(r"^(\d+)\s+-\s+(\d+፥\d+)\s+(.+?።)\s+([፩-፼]+(?:\.[፩-፼]+)?)\s+(.*)$")
LEADING_VERSE = re.compile(r"^(\d+)\s+(?:([፩-፼]+(?:\.[፩-፼]+)?)\s+)?(.*)$")
CHAPTER_HEADER = re.compile(r"^ምዕራፍ\s+[፩-፼\d]+\s*$")
STANDALONE_REF = re.compile(r"^(?:\[\]\s*)?-\s*(\d+፥\d+)\s+(.+)$")
TRAILING_REF = re.compile(r"\s*(?:\[\]\s*)?-\s*(\d+፥\d+)\s+([^-\n]+)$")
SPACE_BEFORE_PUNCT = re.compile(r"\s+([።፤፥፣፡])")
MULTI_SPACE = re.compile(r"[ \t]{2,}")
DIVIDER_OBELUS = re.compile(r"\s*÷\s*")
STRAY_SYMBOLS = re.compile(r"[`#*=\u0306<>]")

EXACT_REPLACEMENTS: list[tuple[str, str]] = [
    ("ዕuው", "ዕሣው"),
    ("ይስጸu ሐቅ", "ይስሐቅ"),
    ("በነቃችyም", "በነቃችም"),
    ("ሰuሩባት", "ሰሩባት"),
    ("ሃf፡", "ሃ፡"),
    ("የእ፳ ስራኤል", "የእስራኤል"),
    ("ያህች እP ናት", "ይህች ናት"),
    ("በምትመሰገንflት", "በምትመሰገንበት"),
    ("እግIIአብሔርን", "እግዚአብሔርን"),
    ("ከILች", "ከዚች"),
    ("ስl", "ስለ"),
    ("ሸኘo", "ሸኘው"),
    ("አስቀD።።።;", "አስቀመጥሁት፤"),
    ("የኖባ |ሱዳን/", "የኖባ (ሱዳን)"),
    ("ብሉአት{ማዕድህም", "ብሉአት፤ ማዕድህም"),
    ("ኅeኀ", "ኀበ"),
    ("ንaሠየ", "ሠናየ"),
    ("Gንቀፅ", "አንቀፅ"),
    ("\u125fኢየሩሳሌም", "በኢየሩሳሌም"),
]

AM_MAP = {
    "ኦሪት ዘፍጥረት.json": "GEN", "ኦሪት ዘጸአት.json": "EXO", "ኦሪት ዘሌዋውያን.json": "LEV",
    "ኦሪት ዘኊልቊ.json": "NUM", "ኦሪት ዘዳግም.json": "DEU", "መጽሐፈ ኢያሱ ወልደ ነዌ.json": "JOS",
    "መጽሐፈ መሳፍንት.json": "JDG", "መጽሐፈ ሩት.json": "RUT", "መጽሐፈ ሳሙኤል ቀዳማዊ.json": "1SA",
    "መጽሐፈ ሳሙኤል ካልዕ.json": "2SA", "መጽሐፈ ነገሥት ቀዳማዊ.json": "1KI", "መጽሐፈ ነገሥት ካልዕ.json": "2KI",
    "መጽሐፈ ዜና መዋዕል ቀዳማዊ.json": "1CH", "መጽሐፈ ዜና መዋዕል ካልዕ.json": "2CH", "መጽሐፈ ዕዝራ.json": "EZR",
    "መጽሐፈ ነህምያ.json": "NEH", "መጽሐፈ አስቴር — ክፍል 1.json": "EST", "መጽሐፈ ኢዮብ.json": "JOB",
    "መዝሙረ ዳዊት.json": "PSA", "መጽሐፈ ምሳሌ.json": "PRO", "መጽሐፈ መክብብ.json": "ECC",
    "መኃልየ መኃልይ ዘሰሎሞን.json": "SNG", "ትንቢተ ኢሳይያስ.json": "ISA", "ትንቢተ ኤርምያስ.json": "JER",
    "ሰቆቃወ ኤርምያስ.json": "LAM", "ትንቢተ ሕዝቅኤል.json": "EZK", "ትንቢተ ዳንኤል.json": "DAN",
    "ትንቢተ ሆሴዕ.json": "HOS", "ትንቢተ ኢዩኤል.json": "JOL", "ትንቢተ አሞጽ.json": "AMO",
    "ትንቢተ አብድዩ.json": "OBA", "ትንቢተ ዮናስ.json": "JON", "ትንቢተ ሚክያስ.json": "MIC",
    "ትንቢተ ናሆም.json": "NAM", "ትንቢተ ዕንባቆም.json": "HAB", "ትንቢተ ሶፎንያስ.json": "ZEP",
    "ትንቢተ ሐጌ.json": "HAG", "ትንቢተ ዘካርያስ.json": "ZEC", "ትንቢተ ሚልክያስ.json": "MAL",
    "መጽሐፈ ጦቢት.json": "TOB", "መጽሐፈ ዮዲት.json": "JDT", "መጽሐፈ አስቴር — ክፍል 2.json": "ESG",
    "መጽሐፈ ጥበብ.json": "WIS", "መጽሐፈ ሲራክ.json": "SIR", "መጽሐፈ ባሮክ.json": "BAR",
    "ተረፈ ኤርምያስ.json": "LJE", "መጽሐፈ ሠለስቱ ደቂቅ.json": "S3Y", "መጽሐፈ ሶስና.json": "SUS",
    "መጽሐፈ መቃብያን ቀዳማዊ.json": "1MA", "መጽሐፈ መቃብያን ካልእ.json": "2MA", "መጽሐፈ ዕዝራ ሱቱኤል.json": "1ES",
    "ጸሎተ ምናሴ.json": "MAN", "መጽሐፈ መቃብያን ሣልስ.json": "3MA", "መጽሐፈ ዕዝራ ካልዕ.json": "2ES",
    "ተረፈ ዳንኤል.json": "DAG", "መጽሐፈ ኩፋሌ.json": "JUB", "መጽሐፈ ሄኖክ.json": "ENO",
    "የማቴዎስ ወንጌል.json": "MAT", "የማርቆስ ወንጌል.json": "MRK", "የሉቃስ ወንጌል.json": "LUK",
    "የዮሐንስ ወንጌል.json": "JHN", "የሐዋርያት ሥራ.json": "ACT", "ወደ ሮሜ ሰዎች.json": "ROM",
    "1ኛ ወደ ቆሮንቶስ ሰዎች.json": "1CO", "2ኛ ወደ ቆሮንቶስ ሰዎች.json": "2CO", "ወደ ገላትያ ሰዎች.json": "GAL",
    "ወደ ኤፌሶን ሰዎች.json": "EPH", "ወደ ፊልጵስዩስ ሰዎች.json": "PHP", "ወደ ቆላስይስ ሰዎች.json": "COL",
    "1ኛ ወደ ተሰሎንቄ ሰዎች.json": "1TH", "2ኛ ወደ ተሰሎንቄ ሰዎች.json": "2TH", "1ኛ ወደ ጢሞቴዎስ.json": "1TI",
    "2ኛ ወደ ጢሞቴዎስ.json": "2TI", "ወደ ቲቶ.json": "TIT", "ወደ ፊልሞና.json": "PHM",
    "ወደ ዕብራውያን.json": "HEB", "የያዕቆብ መልእክት.json": "JAS", "1ኛ የጴጥሮስ መልእክት.json": "1PE",
    "2ኛ የጴጥሮስ መልእክት.json": "2PE", "1ኛ የዮሐንስ መልእክት.json": "1JN", "2ኛ የዮሐንስ መልእክት.json": "2JN",
    "3ኛ የዮሐንስ መልእክት.json": "3JN", "የይሁዳ መልእክት.json": "JUD", "የዮሐንስ ራዕይ.json": "REV",
    "መጽሐፈ ኪዳን ቀዳማዊ.json": "OTH", "መጽሐፈ ሥርዓተ ጽዮን.json": "XXG", "መጽሐፈ ዮሴፍ ወልደ ኮርዮን.json": "XXA",
    "መጽሐፈ ዲድስቅልያ.json": "XXC", "መጽሐፈ ቀሌምንጦስ.json": "XXB", "መጽሐፈ ትእዛዝ.json": "XXD",
    "መጽሐፈ አብጥሊስ.json": "XXE", "መጽሐፈ ግጽው.json": "XXF", "መጽሐፈ ኪዳን ካልዕ.json": "LAO",
}

GEZ_MAP = {
    **AM_MAP,
    "ወንጌል ዘማቴዎስ.json": "MAT", "ወንጌል ዘማርቆስ.json": "MRK", "ወንጌል ዘሉቃስ.json": "LUK",
    "ወንጌል ዘዮሐንስ.json": "JHN", "ግብረ ሐዋርያት.json": "ACT", "ኀበ ሰብአ ሮሜ.json": "ROM",
    "ኀበ ሰብአ ቆሮንቶስ ፩.json": "1CO", "ኀበ ሰብአ ቆሮንቶስ ፪.json": "2CO", "ኀበ ሰብአ ገላትያ.json": "GAL",
    "ኀበ ሰብአ ኤፌሶን.json": "EPH", "ኀበ ሰብአ ፊልጵስዩስ.json": "PHP", "ኀበ ሰብአ ቈላስይስ.json": "COL",
    "ኀበ ሰብአ ተሰሎንቄ ፩.json": "1TH", "ኀበ ሰብአ ተሰሎንቄ ፪.json": "2TH", "ኀበ ጢሞቴዎስ ፩.json": "1TI",
    "ኀበ ጢሞቴዎስ ፪.json": "2TI", "ኀበ ቲቶ.json": "TIT", "ኀበ ፊልሞና.json": "PHM",
    "ኀበ ሰብእ ዕብራውያን.json": "HEB", "መልእክተ ያዕቆብ ሐዋርያ.json": "JAS", "መልእክተ ጴጥሮስ ፩.json": "1PE",
    "መልእክተ ጴጥሮስ ፪.json": "2PE", "መልእክተ ዮሐንስ ሐዋርያ ፩.json": "1JN", "መልእክተ ዮሐንስ ፪.json": "2JN",
    "መልእክተ ዮሐንስ ፫.json": "3JN", "መልእክተ ይሁዳ.json": "JUD", "ራእዩ ለዮሐንስ.json": "REV",
}


def clean_text(text: str) -> str:
    text = STRONG_TAG.sub("", text)
    for old, new in EXACT_REPLACEMENTS:
        if old in text:
            text = text.replace(old, new)
    text = DIVIDER_OBELUS.sub("፤ ", text)
    text = text.replace("{", " ").replace("|", " ")
    text = STRAY_SYMBOLS.sub("", text)
    text = SPACE_BEFORE_PUNCT.sub(r"\1", text)
    text = MULTI_SPACE.sub(" ", text)
    return text.strip()


def convert_book(src_path: Path, canon_entry: dict, edition: str) -> tuple[dict, int, int, str]:
    raw = json.loads(src_path.read_text(encoding="utf-8"))
    book_id = canon_entry["id"]
    order = canon_entry["order"]
    title = raw.get("title", "").strip()

    chapters_out = []
    total_verses = 0
    for ch in raw.get("chapters", []):
        ch_num = int(ch["number"])
        headings = []
        verses = []
        for blk in ch.get("blocks", []):
            btype = blk.get("type", "paragraph")
            btext = blk.get("text", "").strip()
            if not btext:
                continue

            if CHAPTER_HEADER.match(btext):
                headings.append({"style": "ms1", "kind": "major", "text": btext, "before": len(verses) + 1})
                continue

            if btype == "heading":
                cleaned_h = clean_text(btext)
                if cleaned_h:
                    headings.append({"style": "s1", "kind": "section", "text": cleaned_h, "before": len(verses) + 1})
                continue

            # Standalone cross-reference block attached to previous verse
            m_ref = STANDALONE_REF.match(btext)
            if m_ref and verses:
                verses[-1].setdefault("refs", []).append({"origin": m_ref.group(1), "target": m_ref.group(2).strip()})
                continue

            v_num = None
            body = btext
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
                elif btype == "numbered_paragraph" and blk.get("number"):
                    try:
                        v_num = int(blk["number"])
                    except ValueError:
                        v_num = len(verses) + 1
                else:
                    v_num = len(verses) + 1

                m_tail = TRAILING_REF.search(body)
                if m_tail:
                    refs.append({"origin": m_tail.group(1), "target": m_tail.group(2).strip()})
                    body = body[: m_tail.start()]

            cleaned = clean_text(body)
            if not cleaned or cleaned in {".", "።", "... .።"}:
                continue

            v_obj = {"n": v_num, "t": cleaned}
            if refs:
                v_obj["refs"] = refs
            verses.append(v_obj)

        if not verses:
            raise ValueError(f"{edition}/{book_id} ({src_path.name}) ch.{ch_num} has 0 verses")

        ch_out = {"n": ch_num, "verses": verses}
        if headings:
            ch_out["headings"] = headings
        chapters_out.append(ch_out)
        total_verses += len(verses)

    book_out = {
        **({"edition": edition} if edition == "am-1980" else {}),
        "book": book_id,
        "usfm_id": book_id,
        "order": order,
        "chapters": chapters_out,
    }
    return book_out, len(chapters_out), total_verses, title


def write_minified(path: Path, data: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def rebuild_edition(src_dir: Path, file_map: dict[str, str], target_edition: str, canon_by_id: dict[str, dict]) -> tuple[int, int, int]:
    dst_dir = BIBLE_DIR / target_edition
    meta = json.loads((dst_dir / "meta.json").read_text(encoding="utf-8"))
    existing_by_id = {b["id"]: b for b in meta["books"]}

    id_to_file = {bid: src_dir / fname for fname, bid in file_map.items()}
    new_books_meta = []

    for bid, c_entry in sorted(canon_by_id.items(), key=lambda kv: kv[1]["order"]):
        if bid not in id_to_file:
            continue
        rel_file = f"books/{c_entry['file']}"
        if bid == "PSA":
            # Preserve existing 150 LXX Psalms
            ps_meta = existing_by_id["PSA"]
            new_books_meta.append(ps_meta)
            continue

        book_out, ch_count, v_count, title = convert_book(id_to_file[bid], c_entry, target_edition)
        write_minified(dst_dir / rel_file, book_out)

        if bid in existing_by_id:
            bmeta = dict(existing_by_id[bid])
            bmeta["chapters"] = ch_count
            bmeta["verses"] = v_count
            if target_edition == "gez":
                bmeta["name"] = title
        else:
            if target_edition == "am-1980":
                bmeta = {
                    "id": bid,
                    "usfm_id": bid,
                    "order": c_entry["order"],
                    "name": title,
                    "abbr": title[:6],
                    "file": rel_file,
                    "chapters": ch_count,
                    "verses": v_count,
                    "position": c_entry["order"],
                }
            else:
                bmeta = {
                    "id": bid,
                    "name": title,
                    "file": rel_file,
                    "chapters": ch_count,
                    "verses": v_count,
                    "order": c_entry["order"],
                    "testament": c_entry["testament"],
                    "section": c_entry.get("section") or "",
                }
        new_books_meta.append(bmeta)

    new_books_meta.sort(key=lambda b: b["order"])
    total_books = len(new_books_meta)
    total_chapters = sum(b["chapters"] for b in new_books_meta)
    total_verses = sum(b["verses"] for b in new_books_meta)
    meta["books"] = new_books_meta
    meta["stats"] = {"books": total_books, "chapters": total_chapters, "verses": total_verses}
    write_minified(dst_dir / "meta.json", meta)
    print(f"{target_edition}: {total_books} books, {total_chapters} chapters, {total_verses} verses")
    return total_books, total_chapters, total_verses


def main() -> None:
    canon = json.loads((BIBLE_DIR / "canon.json").read_text(encoding="utf-8"))
    canon_by_id = {b["id"]: b for b in canon}

    am_stats = rebuild_edition(AM_SRC, AM_MAP, "am-1980", canon_by_id)
    gez_stats = rebuild_edition(GEZ_SRC, GEZ_MAP, "gez", canon_by_id)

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
