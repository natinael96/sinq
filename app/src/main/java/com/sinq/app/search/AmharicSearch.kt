package com.sinq.app.search

import android.content.Context
import com.sinq.app.data.CorpusDatabase
import com.sinq.app.data.CorpusDocEntity
import com.sinq.app.data.CorpusIndexer
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.model.SynaxariumDay
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.reading.parseGeezNumeral
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline search over all prayer text — the prayer hours AND the 150-psalm
 * Psalter — tolerant of Amharic homophones.
 *
 * Ge'ez script writes several distinct letters that sound identical, and users
 * spell the same word different ways (ጸሎት / ፀሎት, ሰላም / ሠላም, ሀ / ሐ / ኀ / ኸ,
 * አ / ዐ). [fold] maps each homophone family to one canonical consonant while
 * preserving its vowel order, so a query matches regardless of which form was
 * typed. Both the indexed text and the query are folded before comparison.
 */
object AmharicSearch {

    // Skip full-table LIKE '%...%' scans when FTS4 already yields ample hits.

    /**
     * Canonical fold mapping for Ethiopic script, organized by phonetic family.
     *
     * Each family maps archaic, dialectal, and interchangeable homophone characters
     * to a single canonical equivalent while preserving vocalic order.
     */
    val ETHIOPIC_FOLD_TABLE: Map<Char, String> = buildMap {
        // -------------------------------------------------------------------------
        // 1. HA FAMILY (ሀ, ሐ, ኀ, ኸ) - Laryngeal & Velar Fricatives
        // Canonical base: ሀ (0x1200) series. Includes 1st & 4th order mergers.
        // -------------------------------------------------------------------------
        put('ሐ', "ሀ"); put('ሑ', "ሁ"); put('ሒ', "ሂ"); put('ሓ', "ሀ"); put('ሔ', "ሄ"); put('ሕ', "ህ"); put('ሖ', "ሆ"); put('ሗ', "ኋ")
        put('ኀ', "ሀ"); put('ኁ', "ሁ"); put('ኂ', "ሂ"); put('ኃ', "ሀ"); put('ኄ', "ሄ"); put('ኅ', "ህ"); put('ኆ', "ሆ"); put('ኇ', "ኋ")
        put('ኸ', "ሀ"); put('ኹ', "ሁ"); put('ኺ', "ሂ"); put('ኻ', "ሀ"); put('ኼ', "ሄ"); put('ኽ', "ህ"); put('ኾ', "ሆ")
        put('ሃ', "ሀ") // 4th order merger to 1st order

        // -------------------------------------------------------------------------
        // 2. SE FAMILY (ሰ, ሠ) - Alveolar Sibilants
        // Canonical base: ሰ (0x1230) series. ሠ-series folds to ሰ-series.
        // -------------------------------------------------------------------------
        put('ሠ', "ሰ"); put('ሡ', "ሱ"); put('ሢ', "ሲ"); put('ሣ', "ሳ"); put('ሤ', "ሴ"); put('ሥ', "ስ"); put('ሦ', "ሶ"); put('ሧ', "ሷ")

        // -------------------------------------------------------------------------
        // 3. GLOTTAL / A FAMILY (አ, ዐ) - Glottals & Pharyngeals
        // Canonical base: አ (0x12A0) series. ዐ-series folds to አ-series. Includes 1st & 4th order mergers.
        // -------------------------------------------------------------------------
        put('ዐ', "አ"); put('ዑ', "ኡ"); put('ዒ', "ኢ"); put('ዓ', "አ"); put('ዔ', "ኤ"); put('ዕ', "እ"); put('ዖ', "ኦ")
        put('ኣ', "አ") // 4th order merger
        put('ኧ', "አ")

        // Not one sound everywhere, but one word: the 1980 Bible opens
        // "በመዠመሪያ" where everyone who searches for it types "በመጀመሪያ".
        put('ዠ', "ጀ"); put('ዡ', "ጁ"); put('ዢ', "ጂ"); put('ዣ', "ጃ"); put('ዤ', "ጄ"); put('ዥ', "ጅ"); put('ዦ', "ጆ")

        // -------------------------------------------------------------------------
        // 4. TSE FAMILY (ጸ, ፀ) - Ejective Affricates
        // Canonical base: ጸ (0x1338) series. ፀ-series folds to ጸ-series.
        // -------------------------------------------------------------------------
        put('ፀ', "ጸ"); put('ፁ', "ጹ"); put('ፂ', "ጺ"); put('ፃ', "ጻ"); put('ፄ', "ጼ"); put('ፅ', "ጽ"); put('ፆ', "ጾ"); put('ፇ', "ጿ")

        // -------------------------------------------------------------------------
        // 5. LABIALIZED VELARS (ዲቃላ ፊደላት)
        // Diphthong labialized forms folded to standard vocalic counterparts.
        // -------------------------------------------------------------------------
        put('ኰ', "ኮ"); put('ኲ', "ኪ"); put('ኴ', "ኬ"); put('ኵ', "ክ")
        put('ጐ', "ጎ"); put('ጒ', "ጊ"); put('ጔ', "ጌ"); put('ጕ', "ግ")
        put('ቈ', "ቆ"); put('ቊ', "ቂ"); put('ቌ', "ቄ"); put('ቍ', "ቅ")
        put('ኈ', "ሆ"); put('ኊ', "ሂ"); put('ኌ', "ሄ"); put('ኍ', "ህ")
        put('ኋ', "ዃ")

        // -------------------------------------------------------------------------
        // 6. ETHIOPIC PUNCTUATION & WORD SEPARATORS
        // Wordspace folds to ASCII space; delimiters & sentence terminators stripped.
        // -------------------------------------------------------------------------
        put('፡', " ") // Ethiopic word separator
        put('።', "")  // Full stop (Arat Neteb)
        put('፣', "")  // Comma (Netela Serez)
        put('፤', "")  // Semicolon (Dereb Serez)
        put('፥', "")  // Colon (Yeqetir Neteb)
        put('፦', "")  // Preface colon (Teqatu)
        put('፧', "")  // Question mark (Yemiteyeq Qirts)
        put('፨', "")  // Paragraph mark (Hulete Neteb)
        put('፠', "")  // Section mark
    }

    /** Fold one character to its canonical homophone form, keeping the vowel order. */
    fun foldChar(c: Char): String = ETHIOPIC_FOLD_TABLE[c] ?: c.toString()

    /** Normalize Ge'ez numerals to Arabic numerals so searching "መዝሙር 23" or "መዝሙር ፳፫" matches identically. */
    fun normalizeNumerals(text: String): String {
        val regex = Regex("[፩-፼]+")
        return regex.replace(text) { matchResult ->
            com.sinq.app.ui.reading.parseGeezNumeral(matchResult.value)?.toString() ?: matchResult.value
        }
    }

    fun fold(text: String): String {
        val normalized = normalizeNumerals(text)
        val sb = StringBuilder(normalized.length)
        for (c in normalized) {
            sb.append(foldChar(c))
        }
        return sb.toString().replace(Regex("[ \\t]+"), " ").trim()
    }

    enum class Source { HOUR, PSALTER, SCRIPTURE, SYNAXARIUM, WUDASE, BOOK }

    enum class MatchQuality { EXACT, FOLDED }

    data class Result(
        val source: Source,
        /** Hour id for prayer sections; "" for the Psalter. */
        val targetId: String,
        val sourceLabel: String,
        val targetIndex: Int,
        val title: String,
        /** Window of original text around the match. */
        val snippet: String,
        val snippetMatchStart: Int,
        val snippetMatchLen: Int,
        /** Navigation route that opens this result. */
        val route: String? = null,
        val score: Int = 0,
        val matchQuality: MatchQuality = MatchQuality.EXACT,
    )

    // ---- matching ---------------------------------------------------------

    private const val DROPPED = '\u0000'
    private const val FIRST_ETHIOPIC = '\u1200'
    private const val LAST_ETHIOPIC = '\u137F'

    /** [ETHIOPIC_FOLD_TABLE] as a flat array: the scan reads it once per letter. */
    private val FOLD = CharArray(LAST_ETHIOPIC - FIRST_ETHIOPIC + 1) { i ->
        val c = FIRST_ETHIOPIC + i
        when (val folded = ETHIOPIC_FOLD_TABLE[c]) {
            null -> c
            "" -> DROPPED
            else -> folded[0]
        }
    }

    private fun canon(c: Char): Char = when (c) {
        in FIRST_ETHIOPIC..LAST_ETHIOPIC -> FOLD[c - FIRST_ETHIOPIC]
        '\t', '\n' -> ' '
        else -> c
    }

    private fun isGeezDigit(c: Char) = c in '፩'..'፼'

    /**
     * Where [needle] (already folded) first occurs in [text], as original
     * offsets packed start-high, end-low; -1 when it does not.
     *
     * The text itself is scanned rather than a folded copy. Folding drops
     * punctuation, so an offset into the copy drifted further from the original
     * with every ፤ before it: the highlight landed on the wrong letters and the
     * verse it opened was the wrong verse.
     */
    internal fun find(text: String, needle: String): Long {
        if (needle.isEmpty()) return -1
        val first = needle[0]
        val numeric = first.isDigit()
        for (i in text.indices) {
            val c = text[i]
            val starts = if (isGeezDigit(c)) {
                numeric && (i == 0 || !isGeezDigit(text[i - 1]))
            } else {
                canon(c) == first
            }
            if (!starts) continue
            val end = matchEnd(text, i, needle)
            if (end >= 0) return (i.toLong() shl 32) or end.toLong()
        }
        return -1
    }

    private fun matchEnd(text: String, from: Int, needle: String): Int {
        var h = from
        var n = 0
        while (n < needle.length) {
            if (h >= text.length) return -1
            val c = text[h]
            if (isGeezDigit(c)) {
                var end = h + 1
                while (end < text.length && isGeezDigit(text[end])) end++
                val run = text.substring(h, end)
                val number = parseGeezNumeral(run)?.toString() ?: run
                when {
                    needle.startsWith(number, n) -> { n += number.length; h = end }
                    number.startsWith(needle.substring(n)) -> return end
                    else -> return -1
                }
                continue
            }
            val folded = canon(c)
            when {
                folded == DROPPED -> h++
                // A run of spaces, or a space either side of a dropped mark,
                // reads as the one space the query has.
                folded == ' ' && n > 0 && needle[n - 1] == ' ' -> h++
                folded == needle[n] -> { h++; n++ }
                else -> return -1
            }
        }
        return h
    }

    /**
     * Ranks a hit so the most likely answer is first: a title match outranks a
     * body match, a whole-word match outranks one inside a longer word, and an
     * earlier position outranks a later one within the same document.
     */
    internal fun scoreOf(
        title: String,
        haystack: String,
        needle: String,
        hit: Int,
        isExact: Boolean = false,
    ): Int {
        val inTitle = find(title, needle) >= 0
        val boundary = hit == 0 || !haystack[hit - 1].isLetter()
        val base = when {
            inTitle && boundary -> 400
            inTitle -> 300
            boundary -> 200
            else -> 100
        }
        val exactBonus = if (isExact) 1000 else 0
        return exactBonus + base + (50 - hit / 40).coerceIn(0, 50)
    }

    // ---- the corpus in memory ----------------------------------------------

    internal class Doc(
        val source: Source,
        val targetId: String,
        val targetIndex: Int,
        val title: String,
        val route: String,
        val haystack: String,
        /** The bundle's own name for the source, where the page has no better one. */
        val sourceLabel: String = "",
        verseStarts: () -> IntArray = { IntArray(0) },
        verseNumbers: () -> IntArray = { IntArray(0) },
    ) {
        // Read only for a chapter that matched, so opening search does not
        // parse the verse table of every chapter in the Bible.
        private val starts by lazy(LazyThreadSafetyMode.PUBLICATION, verseStarts)
        private val numbers by lazy(LazyThreadSafetyMode.PUBLICATION, verseNumbers)

        /** The route, landing on the verse the match is in where there is one. */
        fun routeTo(offset: Int): String {
            if (starts.isEmpty()) return route
            val at = starts.binarySearch(offset).let { if (it >= 0) it else -it - 2 }
            val verse = numbers.getOrNull(at.coerceAtLeast(0)) ?: return route
            return route + (if ('?' in route) "&" else "?") + "start=$verse"
        }
    }

    private val loadMutex = Mutex()

    @Volatile private var corpus: List<Doc>? = null

    /** The last query and what it found: typing one more letter only narrows it. */
    @Volatile private var narrowed: Pair<String, List<Doc>>? = null

    /** Releases the corpus; the next search reads it again. */
    fun trimCaches() {
        corpus = null
        narrowed = null
    }

    /**
     * Builds the stored corpus if this version has not yet. Run at launch, so
     * the parsing of every bundled text is done before anyone opens search.
     */
    suspend fun warm(context: Context) {
        withContext(Dispatchers.IO) {
            runCatching { CorpusDatabase.get(context).ensurePopulated(context) }
        }
    }

    /** Reads the corpus into memory. Run when the search page opens. */
    suspend fun open(context: Context) {
        docs(context)
    }

    private suspend fun docs(context: Context): List<Doc> = corpus ?: loadMutex.withLock {
        corpus ?: withContext(Dispatchers.IO) {
            com.sinq.app.data.CacheTrimmer.ensureRegistered(context)
            val stored = runCatching {
                val db = CorpusDatabase.get(context)
                db.ensurePopulated(context)
                db.corpusDao().all()
            }.getOrDefault(emptyList())
            // A phone too full to store the corpus can still search it.
            val rows = stored.ifEmpty {
                val assets = context.applicationContext.assets
                CorpusIndexer.indexAll { path -> assets.open(path) }
            }
            toDocs(rows, EthiopianDate.from(LocalDate.now()).year).also { corpus = it }
        }
    }

    internal fun toDocs(rows: List<CorpusDocEntity>, ethYear: Int): List<Doc> = rows.mapNotNull { row ->
        val source = runCatching { Source.valueOf(row.source) }.getOrNull() ?: return@mapNotNull null
        val route = if (source == Source.SYNAXARIUM) {
            val (month, day, entry) = row.target_id.split('-').map { it.toInt() }
            synaxariumRoute(ethYear, month, day, entry) ?: return@mapNotNull null
        } else {
            row.route
        }
        Doc(
            source = source,
            targetId = row.target_id,
            targetIndex = row.target_index,
            title = row.title,
            route = route,
            haystack = row.haystack,
            sourceLabel = row.source_label,
            verseStarts = { ints(row.verse_starts) },
            verseNumbers = { ints(row.verse_numbers) },
        )
    }

    private fun ints(stored: String?): IntArray =
        stored.orEmpty().trim('[', ']').split(',')
            .mapNotNull { it.trim().toIntOrNull() }.toIntArray()

    /**
     * The ስንክሳር is kept by Ethiopian month and day, and its page opens by date,
     * so the address belongs to a year. Null on a day the year does not have.
     */
    private fun synaxariumRoute(ethYear: Int, month: Int, day: Int, entry: Int): String? =
        runCatching { EthiopianDate(ethYear, month, day).toGregorian().toEpochDay() }
            .getOrNull()?.let { "synaxarium/$it?entry=$entry" }

    internal fun synaxariumDocs(month: Int, ethYear: Int, days: List<SynaxariumDay>): List<Doc> =
        days.flatMap { day ->
            day.entries.mapIndexedNotNull { entryIndex, entry ->
                Doc(
                    source = Source.SYNAXARIUM,
                    targetId = "$month-${day.day}-$entryIndex",
                    targetIndex = day.day,
                    title = entry.heading,
                    route = synaxariumRoute(ethYear, month, day.day, entryIndex) ?: return@mapIndexedNotNull null,
                    haystack = listOfNotNull(entry.title, entry.text, entry.arke).joinToString(" "),
                )
            }
        }

    // ---- searching ----------------------------------------------------------

    /** Every document containing the query, best first. */
    suspend fun search(context: Context, rawQuery: String, labels: Labels): List<Result> {
        val query = rawQuery.trim()
        val needle = fold(query)
        if (needle.length < 2) return emptyList()
        val all = docs(context)
        return withContext(Dispatchers.Default) {
            // A document holding the longer query holds the shorter one too, so
            // only what the last letter found needs looking at again.
            val from = narrowed?.takeIf { needle.startsWith(it.first) }?.second ?: all
            val hits = ArrayList<Doc>()
            val results = ArrayList<Result>()
            from.forEachIndexed { i, doc ->
                if (i % 128 == 0) ensureActive()
                resultFor(doc, needle, query, labels)?.let { hits += doc; results += it }
            }
            if (corpus === all) narrowed = needle to hits
            results.sortedByDescending { it.score }
        }
    }

    internal fun searchDocs(
        docs: List<Doc>,
        needle: String,
        labels: Labels,
        rawQuery: String = needle,
    ): List<Result> =
        docs.mapNotNull { resultFor(it, needle, rawQuery, labels) }.sortedByDescending { it.score }

    private fun resultFor(doc: Doc, needle: String, rawQuery: String, labels: Labels): Result? {
        val span = find(doc.haystack, needle)
        if (span < 0) return null
        val hit = (span ushr 32).toInt()
        val end = span.toInt()
        val snip = snippet(doc.haystack, hit, end)
        val isExact = rawQuery.isNotBlank() &&
            (doc.title.contains(rawQuery) || doc.haystack.contains(rawQuery))
        val label = when (doc.source) {
            Source.SCRIPTURE -> labels.scripture
            Source.SYNAXARIUM -> labels.synaxarium
            Source.WUDASE -> labels.wudase
            Source.PSALTER -> if (doc.targetId == "geez") labels.psalterGeez else labels.psalter
            Source.HOUR, Source.BOOK -> doc.sourceLabel
        }
        return Result(
            source = doc.source,
            targetId = doc.targetId,
            sourceLabel = label,
            targetIndex = doc.targetIndex,
            title = doc.title.ifBlank { label },
            snippet = snip.text,
            snippetMatchStart = snip.matchStart,
            snippetMatchLen = snip.matchLen,
            route = doc.routeTo(hit),
            score = scoreOf(doc.title, doc.haystack, needle, hit, isExact),
            matchQuality = if (isExact) MatchQuality.EXACT else MatchQuality.FOLDED,
        )
    }

    /**
     * A typed reference — "መዝሙር 23", "ሉቃስ 10", "ps 23" — resolved to the page
     * it names, so the user jumps straight there instead of scanning matches.
     * Returned ahead of the text results.
     */
    suspend fun referenceMatch(context: Context, rawQuery: String, labels: Labels): Result? {
        val (titlePart, number, verse) = parseVerseReference(rawQuery) ?: return null
        val at = verse?.let { "፥${geezNumeral(it)}" }.orEmpty()
        if (looksLikePsalm(titlePart) && number in 1..150) {
            return Result(
                source = Source.PSALTER,
                targetId = "",
                sourceLabel = labels.psalter,
                targetIndex = number - 1,
                title = "${labels.psalter} ${geezNumeral(number)}$at",
                snippet = "",
                snippetMatchStart = -1,
                snippetMatchLen = 0,
                route = "psalter?section=${number - 1}" + verse?.let { "&start=$it" }.orEmpty(),
            )
        }

        if (titlePart.isEmpty()) return null
        val books = ScriptureRepository.books(context)
        val named = ScriptureRepository.resolveBookKey(titlePart)?.let { key -> books.firstOrNull { it.key == key } }
        val book = named ?: books.getOrNull(bookByShortName(titlePart, books.map { it.nameAm })) ?: return null
        if (number !in 1..book.chapters) return null
        return Result(
            source = Source.SCRIPTURE,
            targetId = book.key,
            sourceLabel = labels.scripture,
            targetIndex = number,
            title = "${book.nameAm} ${geezNumeral(number)}$at",
            snippet = "",
            snippetMatchStart = -1,
            snippetMatchLen = 0,
            route = "scripture/${book.key}/$number" + verse?.let { "?start=$it" }.orEmpty(),
        )
    }

    /** What the bundle calls a first, second or third book. */
    private val ORDINALS = mapOf(
        "1" to listOf("1ኛ", "ቀዳማዊ"),
        "2" to listOf("2ኛ", "ካልዕ", "ካልእ"),
        "3" to listOf("3ኛ", "ሣልስ"),
    )

    /**
     * The first book whose name holds every word typed: "ማቴ" is የማቴዎስ ወንጌል,
     * "2 ነገ" is መጽሐፈ ነገሥት ካልዕ. -1 when none does.
     */
    internal fun bookByShortName(typed: String, names: List<String>): Int {
        val words = fold(typed).split(' ').filter { it.isNotEmpty() }
        if (words.none { it.length >= 2 }) return -1
        return names.indexOfFirst { name ->
            words.all { word -> (ORDINALS[word] ?: listOf(word)).any { find(name, fold(it)) >= 0 } }
        }
    }

    private const val NUMBER = "[\\d፩-፼]{1,6}"
    private val REFERENCE = Regex("^(.*?)[\\s:፥]*($NUMBER)(?:[\\s:፥]+($NUMBER))?$")

    /** Splits "ሉቃስ 10" → ("ሉቃስ", 10); null when there is no trailing number. */
    internal fun parseReference(raw: String): Pair<String, Int>? =
        parseVerseReference(raw)?.let { it.first to it.second }

    /** Splits "ማቴ 5 3" or "ማቴ ፭፥፫" into book, chapter and verse. */
    internal fun parseVerseReference(raw: String): Triple<String, Int, Int?>? {
        val m = REFERENCE.find(raw.trim()) ?: return null
        fun number(text: String) = text.toIntOrNull() ?: parseGeezNumeral(text)
        val chapter = number(m.groupValues[2]) ?: return null
        val verse = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { number(it) ?: return null }
        return Triple(m.groupValues[1].trim(), chapter, verse)
    }

    /** A bare number, or one prefixed with a psalm word, names a psalm. */
    internal fun looksLikePsalm(titlePart: String): Boolean {
        if (titlePart.isEmpty()) return true
        return listOf("መዝሙር", "መዝ", "ps", "psalm", "ምዕራፍ")
            .any { titlePart.equals(it, true) || titlePart.startsWith(it, true) }
    }

    /** Display labels for the corpora, passed in so search stays UI-agnostic. */
    data class Labels(
        val psalter: String,
        val psalterGeez: String,
        val scripture: String,
        val synaxarium: String,
        val wudase: String,
    )

    private data class Snip(val text: String, val matchStart: Int, val matchLen: Int)

    /** Original text around the match, with an ellipsis where it was cut. */
    private fun snippet(text: String, from: Int, to: Int, radius: Int = 28): Snip {
        val start = (from - radius).coerceAtLeast(0)
        val end = (to + radius).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val core = text.substring(start, end).replace('\n', ' ')
        val suffix = if (end < text.length) "…" else ""
        return Snip(prefix + core + suffix, prefix.length + (from - start), to - from)
    }
}
