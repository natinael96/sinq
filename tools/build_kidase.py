#!/usr/bin/env python3
"""Build the bundled መጽሐፈ ቅዳሴ, Amharic and Ge'ez, from sources/kidase/{am,ge}/.

The scans are a flat run of paragraphs with everything written into the text:
who is speaking ("ይ.ካ."), how often, the paragraph number twice over, what the
priest does with his hands, and "see the Anaphora of the Apostles, 34". Here
each of those becomes a field, so the page can set it instead of printing it:

    text      one service or prayer, in one edition
      sections    a heading the book prints, and the lines under it
        lines       n      the book's own number, where it has one
                    who    priest, deacon or people; absent for a direction
                    assist said by the assisting priest or deacon
                    times  how often it is said
                    text   the words
                    red    [start, end] pairs in text that are not said aloud:
                           directions, and the ዕገሌ where a name is put
                    see    a passage the book sends the reader to

Words are mended only from two lists: sources/text-corrections.json, shared with
ስንክሳር, and sources/kidase/corrections.json, made by reading both editions line by
line. The second also names the directions no rule below can recognise.

    python3 tools/build_kidase.py
"""
from __future__ import annotations

import json
import re
import sys
from collections import Counter
from pathlib import Path

from ethiopic import Mender, geez_int, tidy

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "sources/kidase"
OUT = ROOT / "app/src/main/assets/content/kidase"
CORRECTIONS = json.loads((SRC / "corrections.json").read_text(encoding="utf-8"))

# id, then the scan and the title in each edition. Ids are what bookmarks and
# links point at: add to this list, never rename in it.
GROUPS = [
    ("order", "ሥርዓተ ቅዳሴ", "ሥርዓተ ቅዳሴ", [
        ("vessels", "ምዕራፍ ፩", "ምዕራፍ ፩", "የንዋያተ ቅድሳት ጸሎት", "ጸሎት ላዕለ ንዋያት"),
        ("preparation", "ምዕራፍ ፪", "ምዕራፍ ፪", "የቅዳሴ ዝግጅት", "ጸሎተ ግብአት"),
        ("entrance", "ምዕራፍ ፫", "ምዕራፍ ፫", "ከመግቢያ እስከ ወንጌል", "እምግብአት እስከ ወንጌል"),
        ("faithful", "ምዕራፍ ፬", "ምዕራፍ ፬", "ከወንጌል እስከ አምኃ", "እምወንጌል እስከ አምኃ"),
    ]),
    ("anaphora", "አኰቴተ ቍርባን", "አኰቴተ ቍርባን", [
        ("apostles", "የሐዋርያት ቅዳሴ", "ቅዳሴ ሐዋርያት"),
        ("lord", "የጌታ ቅዳሴ", "ቅዳሴ እግዚእ"),
        ("john-son-of-thunder", "የዮሐንስ ወልደ ነጐድጓድ ቅዳሴ", "ቅዳሴ ዮሐንስ ወልደ ነጐድጓድ"),
        ("mary", "የማርያም ቅዳሴ", "ቅዳሴ ማርያም"),
        ("three-hundred", "የሠለስቱ ምእት ቅዳሴ", "ቅዳሴ ሠለስቱ ምእት"),
        ("athanasius", "የአትናቴዎስ ቅዳሴ", "ቅዳሴ አትናቴዎስ"),
        ("basil", "የባስልዮስ ቅዳሴ", "ቅዳሴ ባስልዮስ"),
        ("gregory", "የጎርጎርዮስ ቅዳሴ", "ቅዳሴ ጎርጎርዮስ"),
        ("epiphanius", "የኤጲፋንዮስ ቅዳሴ", "ቅዳሴ ኤጲፋንዮስ"),
        ("john-chrysostom", "የዮሐንስ አፈ ወርቅ ቅዳሴ", "ቅዳሴ ዮሐንስ አፈ ወርቅ"),
        ("cyril", "የቄርሎስ ቅዳሴ", "ቅዳሴ ቄርሎስ"),
        ("jacob-of-serugh", "የያዕቆብ ዘሥሩግ ቅዳሴ", "ቅዳሴ ያዕቆብ ዘሥሩግ"),
        ("dioscorus", "የዲዮስቆሮስ ቅዳሴ", "ቅዳሴ ዲዮስቆሮስ"),
        ("gregory-second", "የሁለተኛ ጎርጎርዮስ ቅዳሴ", "ቅዳሴ ጎርጎርዮስ ካልዕ"),
    ]),
    ("prayers", "ጸሎቶች", "ጸሎታት", [
        ("kidan", "የኪዳን ጸሎት", "ጸሎተ ኪዳን"),
        ("litanies", None, "ሊጦን"),
        ("supplications", None, "መስተብቍዓት"),
        ("supplications-other", None, "ካልዓት መስተብቍዓት"),
        ("zeyneges", None, "ዘይነግሥ"),
    ]),
]
# Headings the scan cut short or misnumbered.
TITLES = {
    "ቅዳሴ የመጀመሪያው ክፍል": "የመጀመሪያው ክፍል", "መዝሙር ፰": "መዝሙር ፷", "መዝሙር": "መዝሙር ፻፳፱",
    "በማፈድ ላይ የሚጸለይ ጸሎት": "በማኅፈድ ላይ የሚጸለይ ጸሎት",
    "ወደ መንጦላዕት ከመግባት አስቀድሞ የሚጸለይ የጎርጎርዮስ ጸሎት ይህ ነው": "ወደ መንጦላዕት ከመግባት አስቀድሞ የሚጸለይ የጎርጎርዮስ ጸሎት",
    "ጸሎት ዘጎርጎርዮስ ቅድመ ግብአተ መንጦላዕተ": "ጸሎት ዘጎርጎርዮስ ቅድመ ግብአተ መንጦላዕት",
    "ጸሎተ ላዕለ ኵሉ ንዋየ ቤተ ክርስቲያን": "ጸሎት ላዕለ ኵሉ ንዋየ ቤተ ክርስቲያን",
}
# Where the scan lost too many digits to repair: the last numbers of a text, in
# order, read against the other edition, which is numbered the same.
NUMBERS = {("am", "gregory-second"): [54, 55, 58, 59, 60, 61, 62, 63, 64, 65, 66, 68, 69, 71, 72, 73, 74, 75, 76]}
# Whole paragraphs of canon law: how the service is to be kept, read by no one aloud.
RUBRICS = {"entrance": range(217, 220), "preparation": range(62, 73), "faithful": (51, 62), "apostles": (141, 166)}
FIRST_SECTION = {"am": "የቍርባን ምስጋና", "ge": "አኰቴተ ቍርባን"}

SPEAKER = {"ካ": "priest", "ክ": "priest", "ሕ": "people", "ህ": "people", "ዲ": "deacon", "ዳ": "deacon"}
# The mark needs a gap or a stop inside it: ይህ on its own is the word "this".
MARK = r"ይ(?:\s*[.።፡]\s*|\s+)(ካ|ክ|ሕ|ህ|ዲ|ዳ)(?=[\s.።፡፤])\s*[.።፡፤]?\s*"
NUMBERED = re.compile(r"^\d+\s*([፩-፼]*)\s*[፤።]?\s*")
NUM = r"(?:[፩-፼]+[ተትደ]?|አንድ|ሁለት|ሦስት|አሐዱ)"
TIMES = re.compile(rf"^({NUM})\s+(?:ጊዜ|(?=[ሀ-ፚ]))\s*[፤።]?\s*")
WORD_NUMBER = {"አንድ": 1, "አሐዱ": 1, "ሁለት": 2, "ሦስት": 3}
SEE = re.compile(
    r"[\s።]*\(?(?:የቀረውን\s+)?(?:ሥርዓተ\s+)?ቅዳ(?:ሴ)?\s+(ሐዋ(?:ርያት)?|ሠለስቱ ምእት)\s+ከ?(?:[ቍቁቊ](?:ጥር)?)?\.?\s*(?:ከ\s*)?"
    r"([፩-፼]+)[፤\s]*(?:[-–,]\s*([፩-፼]+))?[፤\s]*(?:እይ)?\)?[።፤\s]*")
SEE_TEXT = {"ሐ": "apostles", "ሠ": "three-hundred"}
# The few places that send the reader on in words of their own.
SEE_ONCE = {
    "ቅዳ. ሐ. ቁ. ፶፬፤ - ፶፮": ("apostles", 54, 56), "ቅዳ. ሐ. ቁ. ፶፬ - ፶፮": ("apostles", 54, 56),
    "በቅዳሴ ኡጵፋንዮስ ተመልከት ቁ. ፸-፺፭": ("epiphanius", 76, 95), "ኀበ ፫፻": ("three-hundred", 1, 10),
    "ቦ ኀበ ፫፻ት ተዘከር ሥጋ በል": ("three-hundred", 121, 131), "ኀበ ኪዳን እስከ ተፍጻሜቱ": ("kidan", 0, 0),
    "በኪዳን ያለውን እስከ መጨረሻው ድረስ": ("kidan", 0, 0),
    "በሠለስቱ ምእት ቅዳሴ የሚባለውን ጸሎት ሃይማኖትን ይበሉ": ("three-hundred", 1, 10),
}

# ---- directions ------------------------------------------------------------
# What is done, not said. A direction is matched on the verb that orders it and
# the person or thing it is about, never on the verb alone: ይባርክ is also a word
# of blessing.
AM_DO = (r"(?<![ሀ-ፚ])(?:ይበል|ይበሉ|ይባርክ|ይባርከው|ይባርክለት|ያንሣ|ያሳርግ|ይዙር|ይስገድ|ያቀብል|ያቀብለው|ይቀበል|ይቀበሉ|ይታጠብ|ይቁም|"
         r"ያኑር|ይዘምሩ|ይግለጽ|ያድርግ|ያቅርብ|ያቅርብለት|ይውሰድ|ይውሰድለት|ይውስድለት|ይውጣ|ያግባ|ይጸልይ|ይይዝ|ይያዝ|ይጥቀሰው|"
         r"ይስጣቸው|ይወልውለው|ይጥራ|ይሁን|በል)")
AM_LEAD = (r"(?:ከዚህ የሞቱትን|ከዚህም? በኋላ|ከሁሉም? አስቀድሞ|ዳግመኛም? በትእምርተ|ዳግመኛም? በሁለቱም? ላይ|ዳግመኛም? (?=ይበል|ይህን ይበል|ለንፍቁ)|"
           r"እንዲህም? (?=ይበል|በል)|አስቀድሞም? (?=ይበል)|ሦስተኛም (?=ይበል)|ትእዛዝ|ንፍቅ (?:ካህን|ቄስ|ዲያቆን)|ንፍቁ|ካህኑ|"
           r"ዲያቆኑም?|ዲያቆን ጽዋውን|ቄሱ|ሠራዒው|የሚቀድሰውም ካህን|የሚራዳውም|ሲ\S+ (?:እንደ|እንዲህ|ይበል|እጁን)|ደሙ በአፉ|"
           r"እጁን (?:ከታጠበ|አገናኝ)|ይህን ካለ በኋላ|ካነበበም|ቍርባን ከተቀበለ|የባስልዮስ ትእዛዝ|ከነሱም|ከእነርሱም ጋራ ያሉትን ስማቸውን|"
           r"በሚባርክበትም|ለዲያቆናቱም እንዲህ|ለምእመናንም እንዲህ|ለሴቶችም እንዲሁ|ሊቀ ጳጳስ ወይም|ልብሱንም በእጁ|ዕጣኑን ባርኮ|"
           r"መውጫው|በማቴዎስና በማርቆስ በሉቃስም በሦስቱ|የዮሐንስን ወንጌል ሲያነብ|ወንጌልን ሲያነብ|ሕዝ[ቡበ]ም (?:ሲቀበሉ|እንደ|ቄሱን)|"
           r"ከወንዶችም በኋላ|ማዕጠንቱንም|እርሱም በጣቱ|እጁንም|በሕዝቡም በያንዳንዱ|ከዳዊት መዝሙር|ዝማሬውን)")
AM_RED = [
    re.compile(rf"(?:^|(?<=[።?] )){AM_LEAD}[^።]*?{AM_DO}(?![ሀ-ፚ])[^።]*(?:።|$)"),
    re.compile(r"(?:^|(?<=[።?] ))(?:ከተቀበሉም በኋላ|እንዲህ እያለ|ትእዛዝ|በሕዝቡ ላይ ሦስት ጊዜ ይባርክ|ትእዛዝ [^።]*)(?:።|$)"),
    re.compile(r"በዚህ ጊዜ [^።]{0,45}?(?:ያንሣ|ያሳርግ|ይዙር|ያድርግ|ይባርክ)(?![ሀ-ፚ])።?"),
    re.compile(rf"(?:ዳግመኛም? )?(?:(?:በኅብስቱ ላይ|ኅብስቱ ላይ|በጽዋው ላይ|በሁለቱም? ላይ|በ?፪ቱም? ላይ|በሕዝቡ ላይ|ኅብስቱን|ጽዋውን|ደሙን|ሕዝቡን|፪ቱንም|ሁለቱንም) )?"
               rf"{NUM} ጊዜ (?:(?:ኅብስቱን|ጽዋውን|ሕዝቡን|ሁለቱንም) )?ይባርክ(?![ሀ-ፚ])።?"),
    re.compile(r"[፩-፼]+[ትተ]? ጊዜ(?: በ(?:ልዑል|ንኡስ|ንዑስ|ከፍተኛ|ትሑት) ዜማ)?(?! (?:ይሰግዳሉ|እንስገድ|በል አላት))[።]?"),
    re.compile(r"በ(?:ልዑል|ንኡስ|ንዑስ|ከፍተኛ|ትሑት) ዜማ(?: [፩-፼]+ ጊዜ)?።?"),
    re.compile(r"(?:^|(?<=[።?] )|(?<= ))(?:ወደ ሰማይ|ወደ ምድር|ሕዝቡን|ራሱን) ይባርክ።?"),
]
GE_THING = (r"(?:ካህን|ካህናት|ዲያቆን|ንፍቅ|ሕዝብ|ይበል|ይበሉ|ኅብስት|ኅበስት|ጽዋዕ|ዕጣን|ማዕጠንት|ይብሉ|ይሜጡ|ተመጠዉ|ተመጠወ|ይትሜጦ|ቍርባን|"
            r"ገጾ|አፉሁ|ሙታነ|አስተናጽሖ|ታቦት|እዴሁ|መንበር|መንጦላዕት|ይስግድ|ሥጋ|ደመ)")
GE_RED = [
    re.compile(rf"(?:^|(?<=[።?] ))(?:ወእምዝ(?= [ይያ]| ተመይጦ| ንፍቅ| በርጡብ| በተባርዮ| እንዘ| ገቢዖ)|በዝየ|ወእምድኅረ|ወይበል|ይበል|ወዲያቆን [ይያ]|ወካህን|ወእንዘ (?:ይሜጡ|ይትሜጦ|ሀሎ ደም)|ወሕዝብኒ|ወለእመ (?:ተርፈ|በዝኀ)|"
               rf"ወያመጽእ ንፍቅ|ወይዕትብ|ወበኀበ ይብል|ወይሚጥ ካህን|ወሶበ ይባርክ|ወይነ?ከ?ንኮ|ወይነክንኮ|ይባርክ ሠራዒ|ወእምቅድመ (?:ኵሉ ይትሐፀብ|ተመጥዎ)|ወካዕበ ይበል)"
               rf"(?=[^።]*{GE_THING})[^።]*(?:።|$)"),
    re.compile(r"(?:^|(?<=[።?] ))(?:ትእዛዝ|ወእምዝ|ወእምዝ ይበል|ወይበል|ወትብል)(?:።|$)|(?:^|(?<=[።?] ))ትእዛዝ[፣ ][^።]*(?:።|$)"),
    re.compile(r"በዝየ [^።]*(?:።|$)"),
    re.compile(rf"ቡራኬ(?: (?:ዓዲ|ወ?{NUM}(?: ጊዜ)?|ወ?(?:ላዕለ|መንገለ) (?:እለ ሀለው በምሥዋዕ|ዘሀለዉ በመሥዋዕ|[ሀ-ፚ፩-፼]+)))+[።፤]?"),
    re.compile(r"[፩-፼]+[ተደ]?(?: ?ወ ?[፩-፼]+)?[ተደ]? ጊዜ(?: በ(?:ልዑል|ንኡስ|ዐቢይ) ዜማ)?(?! ከመ)[።]?"),
    re.compile(r"በ(?:ልዑል|ንኡስ|ትሑት) ዜማ።?"),
]
BOTH_RED = [re.compile(r"“እማሬ”"), re.compile(r"(?<![ሀ-ፚ])[ለበስየወ]?ዕገሌ[ንም]?(?![ሀ-ፚ])(?:/ዕገሊት)?")]
# Words a direction quotes: they are said, so they stay black.
SAID = re.compile(r"እግዚኦ መሐረነ ክርስቶስ|አቤቱ ክርስቶስ ማረን|አውሎግዮስ ኪርዮስ|እግዚአብሔር ይሬእየኒ ወአልቦ ዘየኀጥአኒ|"
                  r"(?<=ይበል )አምላኬ እግዚአብሔር ሆይ[^።]*|(?<=ይበሉ )የመድኃኔ ዓለም አገልጋዮች[^።]*|(?<=ዘንተ፤ )እስእለከ[^።]*")
RED = {"am": AM_RED + BOTH_RED, "ge": GE_RED + BOTH_RED}


def direction(entry: str) -> re.Pattern:
    """One reviewed direction. "…" at the end runs on to the end of the sentence;
    "before|red|after" is for a word that is a direction only in that place."""
    if "|" in entry:
        before, red, after = [re.escape(x) for x in entry.split("|")]
        return re.compile((f"(?<={before})" if before else "(?<![ሀ-ፚ])") + red + f"(?={after})")
    if entry.endswith("…"):
        return re.compile(rf"(?<![ሀ-ፚ]){re.escape(entry[:-1])}[^።]*(?:።|$)")
    if entry.endswith("።"):
        return re.compile(rf"(?:^|(?<=[።?] )){re.escape(entry)}")
    return re.compile(rf"(?<![ሀ-ፚ]){re.escape(entry)}(?![ሀ-ፚ])።?")


for _code in RED:
    RED[_code] = RED[_code] + [direction(d) for d in CORRECTIONS[_code]["directions"]]


def whole_words(text: str, a: int, b: int) -> tuple[int, int]:
    """Red starts and ends on a word, never inside one or on the stop before it."""
    while a < b and not re.match(r"[ሀ-ፚ፩-፼(“]", text[a]):
        a += 1
    while b > a and text[b - 1] == " ":
        b -= 1
    while a and re.match(r"[ሀ-ፚ፩-፼]", text[a - 1]) and text[a] != "“":
        a -= 1
    while b < len(text) and re.match(r"[ሀ-ፚ፩-፼]", text[b]) and re.match(r"[ሀ-ፚ፩-፼]", text[b - 1]):
        b += 1
    if b < len(text) and text[b] == "።":
        b += 1
    if b < len(text) and text[b] == "”" and "“" in text[a - 1 : b]:
        b += 1
        a -= text[a - 1] == "“" if a else 0
    return a, b


def red_spans(text: str, code: str) -> list[list[int]]:
    marked = sorted(whole_words(text, m.start(), m.end())
                    for p in RED[code] for m in p.finditer(text) if re.search(r"[ሀ-ፚ፩-፼]", m.group(0)))
    out: list[list[int]] = []
    for a, b in marked:
        if out and a <= out[-1][1] + 1:
            out[-1][1] = max(out[-1][1], b)
        else:
            out.append([a, b])
    for m in SAID.finditer(text):
        out = [[*whole_words(text, *piece)] for a, b in out for piece in
               ([[a, b]] if m.end() <= a or m.start() >= b else [[a, m.start()], [m.end(), b]])
               if re.search(r"[ሀ-ፚ፩-፼]", text[piece[0]: piece[1]])]
    return out


class Edition:
    def __init__(self, code: str):
        self.code = code
        self.mend = Mender(code)
        self.fix: dict[str, str] = CORRECTIONS[code]["text"]
        self.fixed: Counter = Counter()
        self.odd: list[str] = []

    def correct(self, text: str) -> str:
        for wrong, right in self.fix.items():
            if wrong in text:
                self.fixed[wrong] += 1
                text = text.replace(wrong, right)
        return text

    def clean(self, text: str) -> str:
        text = tidy(self.correct(self.mend(tidy(self.correct(text)))))
        # The scan closes every numeral with a stop of its own.
        text = re.sub(r"([፩-፼][ተደትቱ]?)[፤.] ?(?=[ሀ-ፚ])", r"\1 ", text)
        text = re.sub(r"([፩-፼]) (ተ|ደ|ት|ቱ) ", r"\1\2 ", text)
        text = re.sub(r"^[-–፤፣።·:\s]+|[-–\s]+$", "", text)
        text = re.sub(r"“?(?<![ሀ-ፚ])እማሬን?(።?)”?(?![ሀ-ፚ])", r"“እማሬ”\1", text)
        text = re.sub(r"[፤፣] ?(?=“እማሬ”)", " ", text)
        return text

    def lines(self, block: dict) -> list[dict]:
        text = self.clean(block["text"])
        n = geez_int(block["number"]) if block.get("number") else 0
        m = NUMBERED.match(text)
        if n and text.startswith("ጊዜ "):  # "once", its numeral taken for a paragraph number
            text, n = f"{block['number']} {text}", 0
        elif m:
            n = n or int(re.match(r"\d+", text).group(0))
            text = text[m.end():]
        # Two people in one paragraph are two lines.
        pieces = re.split(rf"(?:^|(?<=\s)){MARK}", text)
        out = []
        if pieces[0].strip():
            out.append({"text": pieces[0]})
        following = 0
        for mark, said in zip(pieces[1::2], pieces[2::2]):
            part = {"who": SPEAKER[mark]}
            if following:
                part["n"] = following
            # The next speaker's number is sometimes left at the end of this one.
            tail = re.search(r"(?<=[።፤] )([፩-፼]+)[፤።]?\s*$", said)
            following = geez_int(tail.group(1)) if tail and len(pieces) > 3 else 0
            part["text"] = said[: tail.start()] if following else said
            out.append(part)
        made = [x for x in (self.line(p) for p in out) if x]
        if made and n:
            made[0] = {"n": n, **made[0]}
        return made

    def line(self, part: dict) -> dict | None:
        text, who = part["text"].strip(), part.get("who")
        out = {k: part[k] for k in ("n", "who") if part.get(k)}
        if who and (m := re.match(r"ንፍቅ(?: ካህን| ዲያቆን)?[፤፣።]?\s+", text)):
            out["assist"] = True
            text = text[m.end():]
        if who and (m := TIMES.match(text)):
            word = m.group(1)
            times = WORD_NUMBER.get(word) or geez_int(re.sub(r"[ሀ-ፚ]", "", word))
            if 1 < times <= 41 and ("ጊዜ" in m.group(0) or re.fullmatch(r"[፪፫][ተት]?", word)):
                out["times"] = times
                text = text[m.end():]
        if m := SEE.search(text):
            out["see"] = {"text": SEE_TEXT[m.group(1)[0]], "from": geez_int(m.group(2))}
            if m.group(3):
                out["see"]["to"] = geez_int(m.group(3))
            text = f"{text[: m.start()]}። {text[m.end():]}"
        elif phrase := next((p for p in sorted(SEE_ONCE, key=len, reverse=True) if p in text), None):
            target, first, last = SEE_ONCE[phrase]
            out["see"] = {"text": target, **({"from": first, "to": last} if first else {})}
            if "ቁ." in phrase:
                text = text.replace(phrase, "")
        text = self.correct(tidy(text)).strip(" ።፤፣·.-")
        if not re.search(r"[ሀ-ፚ]", text) and "see" not in out:
            return None
        if re.search(r"[ሀ-ፚ፩-፼]$", text):
            text += "።"
        out["text"] = text
        if red := red_spans(text, self.code):
            out["red"] = red
        return out

    def text(self, key: str, group: str, scan: str, title: str) -> dict:
        data = json.loads((SRC / self.code / f"{scan}.json").read_text(encoding="utf-8"))
        sections: list[dict] = []

        def open_section(name: str) -> None:
            if sections and not sections[-1]["lines"]:
                sections.pop()
            if sections and sections[-1]["title"] == name.strip("።፤፣ "):
                return
            name = name.strip("።፤፣ ")
            sections.append({"title": TITLES.get(name, name), "lines": []})

        for chapter in data["chapters"]:
            fresh = len(data["chapters"]) > 1
            for block in chapter["blocks"]:
                raw = self.clean(block["text"])
                if m := re.match(r"(መዝሙር [፩-፼]+)[፤ ]+([፩-፼]+) (.+)$", raw):
                    # A psalm heading with its first verse run into it.
                    open_section(m.group(1))
                    sections[-1]["lines"].append({"n": geez_int(m.group(2)), "text": m.group(3)})
                    continue
                if self.is_heading(block, raw):
                    if not re.match(r"ክፍል |(?:የቅዳሴ ሥርዓት|ሥርዓተ ቅዳሴ)$", raw):
                        open_section(raw)
                        fresh = False
                    continue
                if not sections or (fresh and sections[-1]["lines"]):
                    open_section(FIRST_SECTION[self.code] if group == "anaphora" else title)
                    fresh = False
                sections[-1]["lines"] += self.lines(block)
        sections = [s for s in sections if s["lines"]]
        for i, s in enumerate(sections, 1):
            s["id"] = f"s{i}"
            self.untitle(s)
        # The order of service and the anaphoras are numbered straight through;
        # psalms and litanies start again under each heading.
        if group == "prayers" or key in ("preparation", "vessels"):
            for s in sections:
                self.number(f"{key} {s['title']}", s["lines"])
        else:
            lines = [x for s in sections for x in s["lines"]]
            if known := NUMBERS.get((self.code, key)):
                for x, n in zip([x for x in lines if "n" in x][-len(known):], known):
                    x["n"] = n
            self.number(key, lines)
        for s in sections:
            for x in s["lines"]:
                if x.get("n") in RUBRICS.get(key, ()) and "who" not in x and not s["title"].startswith("መዝሙር"):
                    x["red"] = [[0, len(x["text"])]]
        return {"id": key, "edition": self.code, "title": title,
                "sections": [{"id": s["id"], "title": s["title"], "lines": s["lines"]} for s in sections]}

    @staticmethod
    def is_heading(block: dict, text: str) -> bool:
        if block["type"] != "paragraph" or len(text) > 75 or NUMBERED.match(text) or re.match(MARK, text):
            return False
        return bool(HEADING.match(text)) and not re.search(r"(?:ይበል|ወትብል|እንዲህም? በል)\s*።?$", text)

    def number(self, where: str, lines: list[dict]) -> None:
        """Numbers only ever rise. The longest rising run is right; one outside it
        is a misreading, put right where its last digit fits and dropped where not."""
        have = [x for x in lines if "n" in x]
        best: list[list[int]] = []
        for i, x in enumerate(have):
            before = [r for j, r in enumerate(best) if have[j]["n"] < x["n"]]
            best.append([*max(before, key=len, default=[]), i])
        right = set(max(best, key=len, default=[]))
        last = 0
        for i, x in enumerate(have):
            if i not in right:
                after = next((have[j]["n"] for j in range(i + 1, len(have)) if j in right), last + 2)
                fits = [n for n in range(last + 1, after) if n % 10 == x["n"] % 10]
                was, now = x.pop("n"), fits[0] if fits else last + 1 if last + 1 < after else 0
                self.odd.append(f"{where}: after {last}, {was} read as {now or 'nothing'}")
                if now:
                    x["n"] = now
            last = x.get("n", last)

    @staticmethod
    def untitle(section: dict) -> None:
        """The heading printed again as the first words under it."""
        first = section["lines"][0]
        if len(section["lines"]) > 1 and (m := re.match(rf"{re.escape(section['title'])}[።፤፣ ]+(?=[ሀ-ፚ“])", first["text"])):
            for span in first.get("red", []):
                span[:] = [max(0, x - m.end()) for x in span]
            if red := [span for span in first.pop("red", []) if span[1]]:
                first["red"] = red
            first["text"] = first["text"][m.end():]


HEADING = re.compile(
    r"^(?:ጸሎት |ጸሎተ |የ?\S+ ጸሎት|.*የሚጸለይ|የመፈተት ጸሎት|ኀዳፌ ነፍስ|ኀጻፌ ነፍስ|አንብሮ እድ|ፍትሐት ዘወልድ|በእንተ ቅድሳት።?$|"
    r"የቅዱስ ባስልዮስ የምስጋና ጸሎት|የሐዋርያት የመባ|ባስልዮስ የተናገረውን የአምኃ|ሊጦን ዘ|ዓዲ ሊጦን|መስተብቍ[ዕዓ]|ዓዲ መስተብቍዕ|ዘይነግሥ |"
    r"ኪዳን ዘ|ክፍል |መዝሙር|ቀኖና|የዘወትር|የቀዳሚት|ሥርዓተ ቅዳሴ|የቅዳሴ ሥርዓት|ቅዳሴ የመጀመሪያው|ወደ መንጦላዕት ከመግባት)")


def main() -> None:
    editions = {c: Edition(c) for c in ("am", "ge")}
    for old in OUT.glob("**/*.json"):
        old.unlink()
    index = {"groups": []}
    totals: Counter = Counter()
    for group, am_name, ge_name, items in GROUPS:
        entry = {"id": group, "title": {"am": am_name, "ge": ge_name}, "texts": []}
        for key, am, ge, *titles in items:
            meta = {"id": key, "title": {}}
            for code, scan, title in (("am", am, titles[0] if titles else am), ("ge", ge, titles[1] if titles else ge)):
                if scan is None:
                    continue
                made = editions[code].text(key, group, scan, title)
                meta["title"][code] = title
                path = OUT / code / f"{key}.json"
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(json.dumps(made, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
                for s in made["sections"]:
                    totals[code, "sections"] += 1
                    for x in s["lines"]:
                        totals[code, "lines"] += 1
                        totals[code, x.get("who", "no speaker")] += 1
                        for k in ("red", "see", "times", "assist"):
                            totals[code, k] += k in x
            entry["texts"].append(meta)
        index["groups"].append(entry)
    (OUT / "index.json").write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    for code, e in editions.items():
        print(code, {k[1]: v for k, v in totals.items() if k[0] == code})
        for line in e.odd + [f"correction not needed: {w}" for w in e.fix if not e.fixed[w]]:
            print("   ", line)


if __name__ == "__main__":
    main()
