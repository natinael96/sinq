"""Shared cleaning for scanned Ethiopic text: ስንክሳር and መጽሐፈ ቅዳሴ.

A scan is wrong in a few repeating ways: a word cut in two at the end of a
printed line or around a name set in red ("ሃይ ማኖት", "የ ሚካኤል"), a letter
misread ("ገርስቶስ"), and marks that are not text at all. None of it is guessed
at here. sources/text-corrections.json lists every repair, one language at a
time, and this only applies the list, so a reader of the diff can see and
dispute each one. A correction nothing uses any more is reported, not kept.
"""
from __future__ import annotations

import json
import re
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CORRECTIONS = ROOT / "sources/text-corrections.json"

WORD = re.compile(r"[ሀ-ፚⶀ-ⷞ]+")

# Direction marks, variation selectors, ornaments, stray markup.
NOT_TEXT = re.compile(
    r"[\u200b-\u200f\u202a-\u202e\u2190-\u21ff\u2600-\u27bf\u2b00-\u2bff\ufe00-\ufe0f"
    r"\U0001f000-\U0001faff<>*`\u0301§፠፨]"
)
GEEZ_VALUE = {c: v for c, v in zip("፩፪፫፬፭፮፯፰፱፲፳፴፵፶፷፸፹፺", [*range(1, 10), *range(10, 100, 10)])}


def geez_int(s: str) -> int:
    total = run = 0
    for c in s:
        if c == "፻":
            total += (run or 1) * 100
            run = 0
        elif c == "፼":
            total = (total + run or 1) * 10000
            run = 0
        else:
            run += GEEZ_VALUE.get(c, 0)
    return total + run


class Mender:
    """Applies one language's list of corrections and counts what it used."""

    def __init__(self, language: str):
        data = json.loads(CORRECTIONS.read_text(encoding="utf-8"))[language]
        self.joins: set[str] = set(data["joins"])
        self.words: dict[str, str] = data["words"]
        self.phrases: dict[str, str] = data["phrases"]
        self.used: Counter = Counter()

    def __call__(self, text: str) -> str:
        for wrong, right in self.phrases.items():
            if wrong in text:
                self.used[wrong] += 1
                text = text.replace(wrong, right)
        # Joining can complete a word that itself needs the next piece
        # ("ይሴ ብሑ ነ"), so it runs until nothing more joins.
        while True:
            parts = re.split(r"( +)", text)
            i, joined = 0, False
            while i + 2 < len(parts):
                pair = f"{parts[i]} {self._bare(parts[i + 2])}"
                if pair in self.joins:
                    self.used[pair] += 1
                    parts[i : i + 3] = [parts[i] + parts[i + 2]]
                    joined = True
                else:
                    i += 2
            text = "".join(parts)
            if not joined:
                break
        return WORD.sub(self._word, text)

    @staticmethod
    def _bare(token: str) -> str:
        m = WORD.match(token)
        return m.group(0) if m else token

    def _word(self, m: re.Match) -> str:
        right = self.words.get(m.group(0))
        if right is None:
            return m.group(0)
        self.used[m.group(0)] += 1
        return right

    def unused(self) -> list[str]:
        return [k for k in (*self.joins, *self.words, *self.phrases) if not self.used[k]]


def tidy(text: str) -> str:
    """Marks and spacing. Changes no word."""
    text = NOT_TEXT.sub("", text or "")
    text = re.sub(r"[፡\s]+", " ", text)
    text = re.sub(r"\s*::\s*|\s*፡፡\s*", "። ", text)
    text = text.replace(";", "፤").replace("፧", "?").replace("፦-", "፦")
    # The scans quote four ways; the page quotes one.
    text = re.sub(r"[‹“«]\s*", "“", text)
    text = re.sub(r"\s*[›”»]", "”", text)
    text = _pair_quotes(text)
    text = re.sub(r"(?<=[ሀ-ፚ”])\s*,", "፣", text)
    text = re.sub(r"\s*([።፣፤፥፦?!])", r"\1", text)
    # Two stops in a row are one stop, and the stronger wins.
    text = re.sub(r"[፣፤፥]*።[።፣፤]*", "።", text)
    text = re.sub(r"፤{2,}|፣፤|፤፣", "፤", text)
    text = re.sub(r"፣{2,}", "፣", text)
    text = re.sub(r"([።፣፤፦?!])(?=[^\s”)።፣፤?!])", r"\1 ", text)
    text = re.sub(r"(?<=[ሀ-ፚ])\(", " (", text)
    text = re.sub(r"\(\s+", "(", text)
    text = re.sub(r"\s+\)", ")", text)
    return re.sub(r"\s{2,}", " ", text).strip()


def _pair_quotes(text: str) -> str:
    """Straight quotes made to open and close; one with no partner is dropped."""
    out: list[str] = []
    opened = -1
    for c in text:
        if c == '"':
            c = "”" if opened >= 0 else "“"
        if c == "“":
            if opened >= 0:
                out[opened] = ""
            opened = len(out)
        elif c == "”":
            if opened < 0:
                continue
            opened = -1
        out.append(c)
    if opened >= 0:
        out[opened] = ""
    text = re.sub(r"“\s+", "“", "".join(out))
    return re.sub(r"\s+”", "”", text)
