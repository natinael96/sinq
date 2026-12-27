# Content source and rights record

Reconciled **2026-09-16** against the repository's [NOTICE](../NOTICE), bundled licenses, generators and source records. This document records the project's existing attributions and unresolved provenance; it does not newly grant rights or independently establish ownership of upstream material.

## Code and content are separate

The source code uses [Apache-2.0](../LICENSE). Bundled content under `app/src/main/assets/content/` does not inherit that grant. The authoritative repository attribution record is [NOTICE](../NOTICE), with an in-app counterpart in `ui/settings/LicensesScreen.kt`.

| Material | Recorded source and terms | Current qualification |
|---|---|---|
| Prayer-hour Scripture | Maintainer's local Amharic 93-book transcription (via `bible/am-1980`) | `extract_content.py` reads from `app/src/main/assets/content/bible/am-1980/books/`; mapping is in `sources/hours/hour_mapping.json` |
| Library Scripture | Maintainer's local Amharic & Ge'ez 93-book transcriptions (full EOTC canon) | `tools/build_bible_from_sources.py` and `tools/import_psalms.py` built all 93 books in `am-1980` and `gez` (including both 150-psalm LXX Psalters) |
| Gitsawe | Maintainer's scan/transcription; NOTICE records CC BY-NC-ND 4.0 | Replaces the older “separate private permission required” description; source preserved under `sources/gitsawe/` |
| Synaxarium | Maintainer's scanned and digitized Amharic/Ge'ez editions (366 days each); NOTICE records CC BY-NC-ND 4.0 | Scanned directly from printed editions of መጽሐፈ ስንክሳር and digitized by the maintainer; structured and normalized by `tools/build_sinksar.py`; misprints corrected through `sources/text-corrections.json` |
| ቅዳሴ | Maintainer's Amharic and Ge'ez scans of መጽሐፈ ቅዳሴ; traditional liturgical text | Preserved under `sources/kidase/`; structured and corrected by `tools/build_kidase.py` |
| Mahlet | Maintainer's book scan, EOTC Mahlet Telegram editions, Tsige sources and Gitsawe fallback orders; NOTICE records CC BY-NC-ND 4.0 | Preserve edition-specific source links, alternatives and outstanding editorial/source review |
| Church-book shelf | Maintainer's scanned traditional texts; NOTICE records CC BY-NC-ND 4.0 | 37 app books; preserve source and transformation records |
| Wudase/daily prayers | Maintainer's scan/digitization from publicly available printed editions/PDFs; traditional liturgical text | Public-domain traditional prayer text formatted into stanzas |

The maintainer's 2026-07-28 decision was to keep Sinq noncommercial while these texts ship: no ads, in-app purchases or subscriptions. The repository records the Bible license transition from MIT (`c419216`) to CC BY-NC-ND (`f1b2786`). This audit did not recheck those upstream commits online.

## Text transformations and provenance

`extract_content.py` selects and arranges psalms/gospels and strips surrounding whitespace. `psalm118_clean()` separates acrostic letters from stanza-final verse text into headings. The existing attribution discloses this change; upstream correction of that encoding remains an unresolved follow-up, not an approved action recorded here.

`build_bible_from_sources.py` and `import_psalms.py` convert the maintainer's local Amharic and Ge'ez JSON transcriptions into `am-1980` and `gez`, stripping `|strong="..."` tags, `1 ፩` dual verse prefixes, spaces before Ethiopic punctuation, stray scan/OCR symbols, and extracting inline cross-references into `refs`. Psalm labels follow Ge'ez/LXX numbering. `extract_content.py` builds the eight prayer-hour files directly from `app/src/main/assets/content/bible/am-1980/books/`. Gitsawe imports preserve source pages, alternate readings and malformed citations rather than inventing links. The current import pipeline has four import scripts (months, Part 2, Part 3, Part 5); there is no Part 4 importer in this checkout.

The current Synaxarium generator removes duplicate Arabic paragraph numerals after checking agreement with Ge'ez numerals, removes specified scan artifacts and adds date headings to two Ge'ez days without source headings. These transformations are disclosed in NOTICE.

Mahlet keeps the book spine, independent Telegram editions and explicit alternatives separate. Review files under `sources/mahlet/review/` are not proof of publication approval. Corrections must retain auditable source references.

## Fonts

| Font | Repository record |
|---|---|
| Abyssinica SIL | SIL OFL 1.1; [license](AbyssinicaSIL-OFL.txt) |
| Noto Sans Ethiopic | SIL OFL 1.1; recorded in NOTICE and in-app licenses |
| Ethiopic Abay Light | [Font notice](fonts/Ethiopic_Abay_Light-license.txt) |
| Bela Bereka | [Font notice](fonts/Bela_Bereka-license.txt) |
| Zemenay | [Font notice](fonts/Zemenay-license.txt); existing record notes a discrepancy between embedded ETHL metadata and distributor OFL terms |
| Abba Garima | [Font notice](fonts/Abba_Garima-license.txt) |
| Waldba | [Font notice](fonts/Waldba-license.txt); bundled specialist face |

The five selectable reader fonts are Abyssinica, Abay Light, Bela Bereka, Zemenay and Abba Garima. Noto provides interface typography and Waldba is separately bundled. See [font subsetting](FONT_SUBSETTING.md) for technical handling.

## Reminder sounds

The current alarm implementation uses Android ringtone/notification/alarm sound choices through `RingtoneManager` and notification channels. There is no `app/src/main/res/raw/` sound directory in this checkout. The old “bundled sound 1/2” blanks were planning placeholders, not missing attributions for shipped audio files.

## Outstanding approvals

- [ ] Record the underlying Bible translation's provenance/rights evidence, separately from the digitizer's license and edition label.
- [ ] Record the fluent reviewer, role, approved source edition and hour-mapping/text review scope.
- [ ] Record the outcome of any upstream Psalm 118 encoding correction.
- [ ] Resolve transcription-specific source questions, including the unlicensed Wudase source and the mixed Mahlet provenance where necessary.
- [ ] Resolve the Zemenay embedded-license/distributor discrepancy rather than treating this document as new clearance.

No reviewer name, source permission, legal sign-off or publication status was invented in this refresh. See [liturgical review](LITURGICAL_REVIEW.md) for text/calendar approval and [project status](PROJECT_STATUS.md) for technical evidence.
