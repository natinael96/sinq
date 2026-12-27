#!/usr/bin/env python3
"""Build the bundled ስንክሳር, Amharic and Ge'ez, from sources/sinksar/{am,ge}/.

Each edition is built from its own scan and nothing else. For a while the two
were merged line by line first, which put Ge'ez paragraphs in the Amharic book
and Amharic ones in the Ge'ez, cut sentences in half and printed hymns twice.

The scans carry the book's own structure, so it is written out, not guessed:

    header    the ስንክሳር ዘወርኀ … / አመ … ለ… line
    entries   one per commemoration: numbered paragraphs, closed by its አርኬ
    feasts    the saints named for the day
    monthly   the ወርኀዊ በዓላት
    readings  the scripture the day closes on, each with its citation

Words are mended only from the list in sources/text-corrections.json. The
English edition is not built here and is left as it is.

    python3 tools/build_sinksar.py
"""
from __future__ import annotations

import hashlib
import json
import re
import sys
from collections import Counter
from difflib import SequenceMatcher
from pathlib import Path

from ethiopic import GEEZ_VALUE, Mender, geez_int, tidy

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "sources/sinksar"
OUT = ROOT / "app/src/main/assets/content/sinksar"
# <edition>:<month>-<day>:<hash of the scan> -> the ids the app already shipped
# for it, the lasting one first, so a bookmark made before the book was rebuilt
# still opens its commemoration.
IDS = SRC / "ids.json"

MONTHS = ["መስከረም", "ጥቅምት", "ኅዳር", "ታኅሣሥ", "ጥር", "የካቲት", "መጋቢት",
          "ሚያዝያ", "ግንቦት", "ሰኔ", "ሐምሌ", "ነሐሴ", "ጳጉሜን"]
SCAN_NAME = {"ጳጉሜን": "ጳጒሜን"}
EDITIONS = {"am": "አማርኛ", "ge": "ግእዝ", "en": "English"}

NUMBER = re.compile(r"^(\d+)\s*([፩-፼]*)\s*")
DAY_HEAD = re.compile(r"^(?:ስንክሳር\s+ዘወር[ኀኃ]\b|ወ?[አኣ][መም]\s)")
ANNUAL_HEAD = re.compile(r"^\S+\s+[፩-፼]+\s*ቀን\s+የሚከበሩ|^\S{2,8}\s\S+\s.{0,12}የሚከበሩ ዓመታዊ")
MONTHLY_HEAD = re.compile(r"^ወር[ኀኅኃ]ዊ\s+በዓላት")
CITATION = re.compile(r"\(([^()]*[፩-፼][^()]*)\)?[።\s]*$")
SALAM = re.compile(r"^(?:ጋ )?ሰላ?ለ?[ምመ]ም?\s|^ሰላ ለ")


def language(text: str) -> str:
    """Which of the two a block is in, by the words only one of them uses."""
    words = re.findall(r"[ሀ-ፚ]+", text)
    am = sum(w in AM_WORDS or w.endswith(("ናቸው", "ቸው", "ነው", "ችው")) for w in words)
    ge = sum(w in GE_WORDS or w.endswith(("ሆሙ", "ሆን")) for w in words)
    return "ge" if ge > am else "am" if am > ge else ""


AM_WORDS = set("ነው ናት ነበር ሆነ አለ ወደ እንደ ስለ ዘንድ በኋላ ውስጥ ሁሉ ከእኛ ጋራ ጋር ይህ ይህም ነገር አሉ "
               "ግን እጅግ ላይ በዚች በዚችም ትሁን ሲሆን ይክፈለን ይላክልን".split())
GE_WORDS = set("ውእቱ ወእቱ ዘ ውስተ ኀበ እምዘ ወእምዝ ምስለ ለዝ ኵሉ እስመ አመ ሶበ ይቤ ወይቤ ወኮነ ኮነ ከመ እም ሎቱ "
               "ዘኮነ እንበለ እንዘ ዲበ እንተ እለ ኪያከ ለኪ ለከ ዘምስለ ድኅረ ዛቲ".split())


PROSE = re.compile(r"^(?:ወበዛቲ|ወበዝንቱ|ተፈጸመ|በስመ አብ|ዘአቅረብኩ ማኅሌተ በል|ለለኵሉ)")
# A blessing the scan sets after the hymn; it belongs to the saint before it.
BLESSING = re.compile(r"ከእኛ|ከኛ|ከሁላችን|ይደርብን|ይክፈለን|ትደርብን|ያድለን|ይላክልን|አይለየን|ያጽናን|ያብዛልን|ይማረን|ያሳድርብን|ይቅር ይበለን|ይይደር|ያሳትፈን")
CAPTION = re.compile(r"^(?:ቅዱስ|ቅድስት|ቅዱሳን|አባ|አቡነ)\s[^።፤፣]{3,30}።?$")


def is_hymn(text: str, before: str) -> bool:
    """An አርኬ: unnumbered, short lines, in Ge'ez whichever book it is in."""
    if SALAM.match(text) or text.startswith("ዘአቅረብኩ ማኅሌተ አዘኪር"):
        return True
    lines = [x for x in re.split(r"[።፤፣]", text) if x.strip()]
    if PROSE.match(text) or len(text) > 400:
        return False
    if len(lines) < 3:
        return before == "hymn" and len(text) > 60 and language(text) == "ge"
    return before in ("hymn", "text") and language(text) != "am" and max(map(len, lines)) <= 110


# Hymns the scan runs on from the paragraph before them, by their first words.
TRAPPED = {
    "ge:1-13": "በዛቲ ዕለት እግዚአብሔር ገብረ፤",
    "ge:3-25": "በእንተ ዝንቱ ሥጋከ በመልዕልተ መስቀል",
    "ge:4-23": "ሰላም ለአቦሊ እንተ ጸለየ",
    "ge:7-30": "ዘአቅረብኩ ማኅሌተ አዘኪርየ",
    "ge:11-25": "ሰላም ለዘኢየሱስ ተጋድሎ",
    "ge:11-27": "ዘይሀውርዎ እንስሳ",
    "ge:12-30": "ዘአቅረብኩ ማኅሌተ አዘኪርየ",
}
# And one paragraph it runs on from a hymn.
NOT_SUNG = {"ge:6-29": "ወበዛቲ ዕለት ተዝካረ በዓለ ልደቱ"}


def same_hymn(a: str, b: str) -> bool:
    """One stanza printed twice, spelled or worded a little differently."""
    return SequenceMatcher(None, key(a), key(b), autojunk=False).ratio() > 0.72


def key(text: str) -> str:
    """The letters alone, with the ones that sound alike made one."""
    return re.sub(r"[^ሀ-ፚ]", "", text).translate(ALIKE)


ALIKE = str.maketrans("ሐሑሒሓሔሕሖኀኁኂኃኄኅኆሠሡሢሣሤሥሦዐዑዒዓዔዕዖፀፁፂፃፄፅፆ",
                      "ሀሁሂሃሄህሆሀሁሂሃሄህሆሰሱሲሳሴስሶአኡኢኣኤእኦጸጹጺጻጼጽጾ")


def spaced(text: str) -> str:
    """Words parted by ፡ as the book prints them; the reader can turn it off."""
    return re.sub(r"(?<![።፣፤፥፦?!…]) ", "፡", text)


class Edition:
    def __init__(self, code: str, ids: dict[str, list[str]]):
        self.code, self.ids = code, ids
        self.mend = Mender(code)
        self.count: Counter = Counter()

    def clean(self, text: str) -> str:
        # One scan writes ኵ with a letter from another block, and sets speech
        # between pairs of single quotes. Mended here and not in tidy(), whose
        # result is what the lasting ids are taken from.
        text = text.replace("ⷈ", "ኵ").replace("‘’", "“").replace("’’", "”").replace("''", "").replace("᎐", "")
        text = tidy(self.mend(tidy(text)))
        text = re.sub(r"^(?:\d+[፤፣,]|[፣፤፥,])\s*", "", text)
        text = re.sub(r"።[\s.]*\.|(?<=[?…])[።.]", lambda m: m.group()[0].strip("."), text)
        text = re.sub(r"(?<=[ሀ-ፚ])\.", "", text)
        text = re.sub(r"\d+", lambda m: geez(int(m.group())), text)
        return re.sub(r"[A-Za-z]", "", text)

    def hymn(self, text: str) -> str:
        text = re.sub(r"^ጋ ", "", self.clean(text))
        lines = [x.strip(" ፡“”") for x in re.split(r"[።፤፣]", text) if x.strip(" ፡“”")]
        # Two stanzas the scan ran together part again at the second ሰላም.
        stanzas: list[list[str]] = [[]]
        for line in lines:
            if len(stanzas[-1]) >= 5 and re.match(r"ሰላ[ምመ] ", line):
                stanzas.append([])
            stanzas[-1].append(spaced(line))
        return "\n".join("፤ ".join(x) + "።" for x in stanzas)

    def month(self, num: int, name: str) -> dict:
        path = next(p for p in (SRC / self.code).glob("*.json")
                    if p.stem.split()[-1] == SCAN_NAME.get(name, name))
        chapters = json.loads(path.read_text(encoding="utf-8"))["chapters"]
        days = [self.day(num, name, c["number"], c["blocks"]) for c in chapters]
        if [d["day"] for d in days] != list(range(1, (6 if num == 13 else 30) + 1)):
            sys.exit(f"{path.name}: the days do not run in order")
        return {"month": num, "name": name, "edition": self.code,
                "days": days}

    def day(self, month: int, name: str, day: int, blocks: list[dict]) -> dict:
        texts = [(b, tidy(b.get("text", ""))) for b in blocks]
        texts = [(b, t) for b, t in texts if re.search(r"[ሀ-ፚ]", t)]
        header = (f"ስንክሳር ዘወርኀ {name} {geez(day)}" if self.code == "am"
                  else f"አመ {geez(day)} ለ{name}")
        if texts and len(texts[0][1]) <= 40 and DAY_HEAD.match(texts[0][1]):
            texts.pop(0)
        split = next((i for i, (_, t) in enumerate(texts)
                      if ANNUAL_HEAD.match(t) or MONTHLY_HEAD.match(t)), len(texts))
        out = {"day": day, "header": spaced(header),
               "entries": self.entries(f"{month}-{day}", [t for _, t in texts[:split]])}
        out.update(self.closing(texts[split:]))
        return out

    def entries(self, date: str, texts: list[str]) -> list[dict]:
        entries: list[dict] = []
        entry = None
        texts = self.whole_stanzas(texts)
        before, last_n, seen = "", 0, set()

        def begin(raw: str, title: str = "") -> dict:
            digest = hashlib.sha1(re.sub(r"\s+", "", raw)[:80].encode()).hexdigest()[:8]
            shipped = self.ids.get(f"{self.code}:{date}:{digest}", [digest])
            made = {"id": shipped[0], "raw": digest}
            if shipped[1:]:
                made["was"] = shipped[1:]
            if title:
                made["title"] = spaced(re.sub(r"[“”።]", "", self.clean(title)))
            made["paragraphs"] = []
            entries.append(made)
            return made

        for i, raw in enumerate(texts):
            number = NUMBER.match(raw)
            body = raw[number.end():] if number else raw
            if not number and is_hymn(raw, before):
                stanza = self.hymn(raw)
                # The scan prints some hymns twice, a few words apart.
                if key(stanza)[:60] in seen:
                    self.count["hymn repeated in the scan"] += 1
                    continue
                seen.add(key(stanza)[:60])
                if entry is None:
                    entry = begin(raw)
                entry["arke"] = entry["arke"] + "\n" + stanza if "arke" in entry else stanza
                before = "hymn"
                continue
            follows = texts[i + 1] if i + 1 < len(texts) else ""
            if (not number and len(raw) <= 50 and NUMBER.match(follows)
                    and (CAPTION.match(raw) or not re.search(r"[።፤፣፥]$", raw))):
                entry = begin(raw, title=raw)
                before = "title"
                continue
            if (not number and before == "hymn" and len(raw) <= 160 and BLESSING.search(raw)
                    and not re.match(r"ዳግመኛ|በዚች|ወበዛቲ|በ\S+ ወር", raw)):
                entry["paragraphs"].append({"n": 0, "text": self.clean(raw)})
                continue
            if entry is None or before == "hymn":
                entry = begin(raw)
            text = self.clean(body)
            paragraphs = entry["paragraphs"]
            if (not number and paragraphs and before == "text"
                    and not re.search(r"[።?!”]$", paragraphs[-1]["text"])):
                paragraphs[-1]["text"] += " " + text
                self.count["sentence rejoined"] += 1
            else:
                n = 0
                if number:
                    n = int(number.group(1))
                    if number.group(2) and geez_int(number.group(2)) != n:
                        sys.exit(f"{self.code} {date}: paragraph {number.group(0)!r} disagrees with itself")
                    if n <= last_n:
                        self.count["paragraph out of order"] += 1
                    last_n = n
                paragraphs.append({"n": n, "text": text})
            before = "text"
        self.part_hymns(f"{self.code}:{date}", entries)
        # A shipped id always wins over a fresh hash that happens to equal it.
        held = {e["id"] for e in entries if f"{self.code}:{date}:{e['raw']}" in self.ids}
        for e in entries:
            if e["id"] in held and f"{self.code}:{date}:{e['raw']}" not in self.ids:
                e["id"] = hashlib.sha1((e["raw"] + "+").encode()).hexdigest()[:8]
        taken = {e["id"] for e in entries}
        for e in entries:
            if "was" in e:
                was = [x for x in e.pop("was") if x not in taken]
                if was:
                    e["was"] = was
            for p in e["paragraphs"]:
                if re.search(r"[ሀ-ፚ፩-፼]$", p["text"]):
                    p["text"] += "።"
                p["text"] = spaced(p["text"])
        return entries

    def part_hymns(self, day: str, entries: list[dict]) -> None:
        """Set hymn and prose apart where the scan ran one into the other."""
        if first := TRAPPED.get(day):
            entry, p = next((e, p) for e in entries for p in e["paragraphs"] if first in p["text"])
            prose, verse = p["text"].split(first, 1)
            p["text"] = prose.strip()
            stanza = self.hymn(first + verse)
            entry["arke"] = entry["arke"] + "\n" + stanza if "arke" in entry else stanza
            self.count["hymn parted from prose"] += 1
        if first := NOT_SUNG.get(day):
            entry = next(e for e in entries if spaced(first) in e.get("arke", ""))
            stanzas = []
            for stanza in entry["arke"].split("\n"):
                verse, _, prose = stanza.partition(spaced(first))
                stanzas.append(re.sub(r"[፤\s]+$", "።", verse) if prose else stanza)
                if prose:
                    entry["paragraphs"].append({"n": 0, "text": first + prose.replace("፤ ሣህሉ", "። ሣህሉ").replace("፤ ", "፡").replace("፡", " ")})
            entry["arke"] = "\n".join(stanzas)
            self.count["prose parted from hymn"] += 1

    @staticmethod
    def whole_stanzas(texts: list[str]) -> list[str]:
        """Rejoin a stanza the scan broke over two blocks."""
        out: list[str] = []
        for t in texts:
            if out and is_hymn(out[-1], "text") and not NUMBER.match(t):
                lines = len([x for x in re.split(r"[።፤፣]", out[-1]) if x.strip()])
                cut = not re.search(r"[።፤፣]$", out[-1])
                if lines <= 3 and (cut and is_hymn(t, "hymn") or not SALAM.match(t) and is_hymn(t, "hymn")):
                    out[-1] += " " + t
                    continue
            out.append(t)
        return out

    def closing(self, texts: list[tuple[dict, str]]) -> dict:
        feasts, monthly, readings = [], [], []
        into = feasts
        monthly_at = next((i for i, (_, t) in enumerate(texts) if MONTHLY_HEAD.match(t)), -1)
        passage: list[str] = []
        for i, (block, raw) in enumerate(texts):
            if ANNUAL_HEAD.match(raw):
                continue
            if MONTHLY_HEAD.match(raw):
                into = monthly
                # መጋቢት ፳፰ runs its list into the heading.
                into += [self.clean(x) for x in MONTHLY_HEAD.sub("", raw).split(".") if x.strip()]
                continue
            number = NUMBER.match(raw)
            if block.get("type") == "numbered_paragraph" or number:
                into.append(self.clean(raw[number.end():] if number else raw))
            elif i < monthly_at:
                if raw.startswith("(") and into:
                    into[-1] += " " + self.clean(raw)
                else:
                    into.append(self.clean(raw))
            else:
                cite = CITATION.search(raw)
                if cite:
                    passage.append(raw[: cite.start()])
                    self.reading(readings, passage, cite.group(1))
                    passage = []
                else:
                    passage.append(raw)
        if passage:
            self.reading(readings, passage, None)
        out = {}
        for name, items in (("feasts", feasts), ("monthly", monthly)):
            items = [spaced(x.replace("“", "").replace("”", "").replace("/ማር/", "ማር").strip("።፤ "))
                     for x in items]
            items = list(dict.fromkeys(x for x in items if x))
            if items:
                out[name] = items
        if readings:
            out["readings"] = readings
        return out

    def reading(self, readings: list[dict], passage: list[str], cite: str | None) -> None:
        text = self.clean(" ".join(passage)).replace(". . .", "…").replace(" - ", " ").strip(" -'")
        text = re.sub(r"(^|\s)['‘]|['’](\s|$)", r"\1\2", text)
        text = tidy(text)
        if not text:
            if readings and cite and "cite" not in readings[-1]:
                readings[-1]["cite"] = tidy(cite)
            return
        made = {"text": spaced(text)}
        if cite:
            c = self.clean(re.sub(r"\s*፥\s*", "፥", cite))
            made["cite"] = re.sub(r"፥\s+", "፥", re.sub(r"([ሀ-ፚ])\.(?=\S)", r"\1. ", c))
        readings.append(made)


def geez(n: int) -> str:
    if n >= 100:
        return (geez(n // 100) if n >= 200 else "") + "፻" + (geez(n % 100) if n % 100 else "")
    tens, ones = divmod(n, 10)
    glyph = {v: k for k, v in GEEZ_VALUE.items()}
    return (glyph[tens * 10] if tens else "") + (glyph[ones] if ones else "")


def share_hymns(am: list[dict], ge: list[dict]) -> int:
    """Give a commemoration that lost its አርኬ the one the other book prints.

    The hymns are Ge'ez in both books, so this mixes no language. It is done
    only where the two books hold the day's commemorations one for one, and
    never with a hymn the day already prints in other spelling.
    """
    shared = 0
    for m_am, m_ge in zip(am, ge):
        for d_am, d_ge in zip(m_am["days"], m_ge["days"]):
            if len(d_am["entries"]) != len(d_ge["entries"]):
                continue
            printed = [[s for e in d["entries"] for s in e.get("arke", "").split("\n") if s]
                       for d in (d_am, d_ge)]
            for a, g in zip(d_am["entries"], d_ge["entries"]):
                for to, source, there in ((a, g, printed[0]), (g, a, printed[1])):
                    if "arke" not in to and "arke" in source:
                        fresh = [s for s in source["arke"].split("\n")
                                 if not any(same_hymn(s, x) for x in there)]
                        if fresh:
                            to["arke"] = "\n".join(fresh)
                            there += fresh
                            shared += 1
    return shared


def main() -> None:
    ids = json.loads(IDS.read_text(encoding="utf-8")) if IDS.exists() else {}
    books = {}
    for code in ("am", "ge"):
        edition = Edition(code, ids)
        books[code] = [edition.month(i, n) for i, n in enumerate(MONTHS, 1)]
        print(code, dict(edition.count))
        if edition.mend.unused():
            print("   corrections this book did not need:", len(edition.mend.unused()))
    print("hymns taken from the sister edition:", share_hymns(books["am"], books["ge"]))

    raw_ids = {}
    for code, months in books.items():
        totals: Counter = Counter()
        for m in months:
            for d in m["days"]:
                for e in d["entries"]:
                    raw_ids.setdefault(f"{code}:{m['month']}-{d['day']}", []).append(e.pop("raw"))
                    totals["entries"] += 1
                    totals["titles"] += "title" in e
                    totals["paragraphs"] += len(e["paragraphs"])
                    totals["hymns"] += len(e.get("arke", "").split("\n")) if "arke" in e else 0
                    totals["without a hymn"] += "arke" not in e
                for k in ("feasts", "monthly", "readings"):
                    totals[k] += len(d.get(k, []))
                if len({e["id"] for e in d["entries"]}) != len(d["entries"]):
                    sys.exit(f"{code} {m['month']}-{d['day']}: two entries share an id")
            (OUT / f"{code}-{m['month']}.json").write_text(
                json.dumps(m, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        print(code, dict(totals))
    if "--raw-ids" in sys.argv:
        print(json.dumps(raw_ids))
    manifest = {
        "editions": [{"code": c, "name": n} for c, n in EDITIONS.items()],
        "months": [{"month": m["month"], "name": m["name"], "days": len(m["days"])} for m in books["am"]],
    }
    (OUT / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


if __name__ == "__main__":
    main()
