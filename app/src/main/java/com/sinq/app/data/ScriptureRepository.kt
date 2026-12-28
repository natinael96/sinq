package com.sinq.app.data

import android.content.Context
import android.util.Log
import com.sinq.app.model.ScriptureBook
import com.sinq.app.model.ScriptureBookMeta
import com.sinq.app.model.ScriptureVerse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified offline scripture source. Bible books and default Psalms come from
 * Amharic 1980; Psalms alone can be switched to Ge'ez 1980.
 */
object ScriptureRepository {

    private const val TAG = "ScriptureRepository"
    private const val DIR = "content/bible"
    const val BIBLE_EDITION = "am-1980"
    const val BIBLE_ENGLISH_EDITION = "en-nkjv"
    const val PSALMS_AMHARIC_EDITION = "am-1980"
    const val PSALMS_GEEZ_EDITION = "gez"
    const val PSALMS_ENGLISH_EDITION = "en-nkjv"

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var manifestCache: List<ScriptureBookMeta>? = null

    /**
     * Recently read books only — a whole parsed book is hundreds of kilobytes,
     * and holding all 26 NT books (as an unbounded map once did) costs tens of
     * megabytes for chapters nobody is reading. LruCache is synchronized.
     */
    private val bookCache = android.util.LruCache<String, ScriptureBook>(8)
    private val psalmCache = ConcurrentHashMap<String, List<com.sinq.app.model.Section>>()

    private val ENGLISH_CANON_KEYS = setOf(
        "genesis", "exodus", "leviticus", "numbers", "deuteronomy", "joshua",
        "judges", "ruth", "1-samuel", "2-samuel", "1-kings", "2-kings",
        "1-chronicles", "2-chronicles", "ezra", "nehemiah", "esther", "job",
        "psalms", "proverbs", "ecclesiastes", "song-of-solomon", "isaiah", "jeremiah",
        "lamentations", "ezekiel", "daniel", "hosea", "joel", "amos",
        "obadiah", "jonah", "micah", "nahum", "habakkuk", "zephaniah",
        "haggai", "zechariah", "malachi", "matthew", "mark", "luke", "john",
        "acts", "romans", "1-corinthians", "2-corinthians", "galatians", "ephesians",
        "philippians", "colossians", "1-thessalonians", "2-thessalonians",
        "1-timothy", "2-timothy", "titus", "philemon", "hebrews", "james",
        "1-peter", "2-peter", "1-john", "2-john", "3-john", "jude", "revelation"
    )

    fun hasEnglish(key: String): Boolean = key in ENGLISH_CANON_KEYS

    /** Drop the rebuildable caches under memory pressure (see [CacheTrimmer]). */
    fun trimCaches() {
        bookCache.evictAll()
        psalmCache.clear()
    }

    /** All Bible books except Psalms, which has its own translation selector. */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun books(context: Context): List<ScriptureBookMeta> =
        manifestCache ?: withContext(Dispatchers.IO) {
            runCatching {
                val assets = context.applicationContext.assets
                val canon = assets.open("$DIR/canon.json").use {
                    json.decodeFromStream<JsonElement>(it)
                }.jsonArray.associateBy { it.jsonObject["id"]!!.jsonPrimitive.content }
                val meta = assets.open("$DIR/$BIBLE_EDITION/meta.json").use {
                    json.decodeFromStream<JsonElement>(it)
                }.jsonObject
                meta["books"]!!.jsonArray.mapNotNull { node ->
                    val b = node.jsonObject
                    val id = b["id"]!!.jsonPrimitive.content
                    val canonical = canon[id]?.jsonObject
                    ScriptureBookMeta(
                        number = b["order"]!!.jsonPrimitive.int,
                        key = slug(b["file"]!!.jsonPrimitive.content),
                        nameAm = b["name"]!!.jsonPrimitive.content,
                        nameEn = canonical?.text("name_en") ?: id,
                        chapters = b["chapters"]!!.jsonPrimitive.int,
                        testament = canonical?.text("testament") ?: "old",
                        section = canonical?.text("section").orEmpty(),
                        abbr = b.text("abbr").orEmpty(),
                    )
                }
            }.onFailure { Log.e(TAG, "Failed to load unified Bible catalog", it) }
                .getOrNull()?.also { manifestCache = it } ?: emptyList()
        }

    /**
     * Slug → the bundle's own Amharic name. The reading plan stores slugs, and
     * a slug titlecased into Latin ("2 Kings") has no business on an Amharic
     * page when `meta.json` names every book already.
     */
    suspend fun bookNames(context: Context): Map<String, String> =
        books(context).associate { it.key to it.nameAm } +
            // Psalms is deliberately absent from [books] — it has its own
            // reader and its own two editions — but the reading plan names it,
            // so without this a ዳዊት day would read "Psalms" in Latin.
            ("psalms" to PSALTER_NAME)

    /** መዝሙረ ዳዊት, as the bundle's own catalogue names it. */
    private const val PSALTER_NAME = "መዝሙረ ዳዊት"

    /**
     * Load one book by its key (e.g. "luke"), cached after first read.
     * [cache] false reads without populating the cache — the search indexer
     * walks every book once and must not evict what the reader is using.
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun book(
        context: Context,
        key: String,
        edition: String = BIBLE_EDITION,
        cache: Boolean = true,
    ): ScriptureBook? {
        val cacheKey = "$edition:$key"
        return bookCache.get(cacheKey) ?: withContext(Dispatchers.IO) {
            CacheTrimmer.ensureRegistered(context)
            runCatching {
                val meta = books(context.applicationContext).first { it.key == key }
                val filename = if (meta.number == 19 && edition == BIBLE_EDITION) "19-psalms-1962.json" else "${meta.number.toString().padStart(2, '0')}-$key.json"
                val stream = runCatching {
                    context.applicationContext.assets.open("$DIR/$edition/books/$filename")
                }.getOrElse {
                    val match = context.applicationContext.assets.list("$DIR/$edition/books")
                        ?.firstOrNull { f ->
                            val slug = f.substringAfter('-').removeSuffix(".json")
                            slug == key || (key.startsWith("psalms") && slug.startsWith("psalms"))
                        } ?: throw it
                    context.applicationContext.assets.open("$DIR/$edition/books/$match")
                }
                val root = stream.use { json.decodeFromStream<JsonElement>(it).jsonObject }
                parseBook(root, meta)
            }.onFailure { Log.e(TAG, "Failed to load book $key from $edition", it) }
                .getOrNull()?.also { if (cache) bookCache.put(cacheKey, it) }
        }
    }

    /** Psalms as the shared Section model used by prayer and scripture readers. */
    suspend fun psalms(context: Context, geez: Boolean = false): List<com.sinq.app.model.Section> =
        psalms(context, if (geez) PSALMS_GEEZ_EDITION else PSALMS_AMHARIC_EDITION)

    /** Load Psalms from the specified edition (Amharic, Ge'ez, or English NKJV). */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun psalms(context: Context, edition: String): List<com.sinq.app.model.Section> =
        psalmCache[edition] ?: withContext(Dispatchers.IO) {
            CacheTrimmer.ensureRegistered(context)
            runCatching {
                val stream = runCatching {
                    context.applicationContext.assets
                        .open("$DIR/$edition/books/19-psalms.json")
                }.getOrElse {
                    context.applicationContext.assets
                        .open("$DIR/gez/books/19-psalms.json")
                }
                stream.use { json.decodeFromStream<JsonElement>(it).jsonObject["chapters"]!!.jsonArray }
                    .mapNotNull { chapter ->
                        val c = chapter.jsonObject
                        val number = c["n"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                        if (number !in 1..150) return@mapNotNull null
                        val verses = c["verses"]!!.jsonArray.mapNotNull { v ->
                            v.jsonObject["t"]?.jsonPrimitive?.contentOrNull
                        }
                        val headings = c["headings"]?.jsonArray.orEmpty().mapNotNull { hNode ->
                            val h = hNode.jsonObject
                            val before = h["before"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                            val text = h["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                                ?: return@mapNotNull null
                            before to text
                        }.toMap()
                        val title = if (edition == PSALMS_ENGLISH_EDITION) {
                            "Psalm $number"
                        } else {
                            "መዝሙር ${com.sinq.app.ui.reading.geezNumeral(number)}"
                        }
                        com.sinq.app.model.Section(
                            id = "ps_$number",
                            orderIndex = number - 1,
                            type = "psalm",
                            number = number,
                            title = title,
                            firstVerse = 1,
                            verseHeaders = headings,
                            verses = verses,
                        )
                    }
            }
                // runCatching catches Throwable, CancellationException with it,
                // so a switch of edition that cancels a parse half way used to
                // be reported as a failed load and logged as one. Cancellation
                // is not a failure: it means the answer is no longer wanted.
                .onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    Log.e(TAG, "Failed to load Psalms from $edition", it)
                }
                .getOrDefault(emptyList()).also { if (it.isNotEmpty()) psalmCache[edition] = it }
        }

    /**
     * The headings worth printing, keyed by the verse they precede.
     *
     * The edition marks each chapter's opening with a "ምዕራፍ ፲" heading, which
     * the reader's own title already says; what is left is the descriptive
     * matter — a psalm's superscription, the note that opens ሲኖዶስ, the acrostic
     * letters through መዝሙር ፻፲፰ — and that has never been on the page.
     */
    private fun headingsOf(chapter: JsonObject): Map<Int, String> =
        chapter["headings"]?.jsonArray.orEmpty().mapNotNull { node ->
            val h = node.jsonObject
            if (h.text("kind") == "major") return@mapNotNull null
            val before = h["before"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val text = h.text("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            before to text
        }.toMap()

    /**
     * A string field, or null when the catalogue writes JSON null there — which
     * it does for the section of every book of church order. `jsonPrimitive` on
     * a `JsonNull` yields the four characters "null", so reading it straight
     * gave those books a section named "null" and a heading to match.
     */
    private fun JsonObject.text(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content

    private fun slug(file: String): String {
        val s = file.substringAfter('/').substringAfter('-').removeSuffix(".json")
        return if (s.startsWith("psalms")) "psalms" else s
    }

    private fun parseBook(raw: JsonObject, meta: ScriptureBookMeta): ScriptureBook = ScriptureBook(
        number = meta.number,
        key = meta.key,
        nameAm = meta.nameAm,
        nameEn = meta.nameEn,
        chapters = raw["chapters"]!!.jsonArray.map { node ->
            val c = node.jsonObject
            com.sinq.app.model.ScriptureChapter(
                chapter = c["n"]!!.jsonPrimitive.int,
                verses = c["verses"]!!.jsonArray.mapIndexedNotNull { index, verseNode ->
                    val v = verseNode.jsonObject
                    val text = v["t"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                    ScriptureVerse(
                        n = v["n"]?.jsonPrimitive?.intOrNull ?: index + 1,
                        text = text,
                        refs = v["refs"]?.jsonArray.orEmpty()
                            .mapNotNull { it.jsonObject["target"]?.jsonPrimitive?.contentOrNull }
                            .joinToString(" ")
                            .takeIf { it.isNotBlank() },
                    )
                },
                headings = headingsOf(c),
            )
        },
    )

    /**
     * Resolve a Gitsawe reference to its verses. [bookKey] is a bundled book
     * key (already resolved via [resolveBookKey]); [start]/[end] are verse
     * numbers. A missing [end] is not an incomplete range: the lectionary's
     * "ከ᎐᎐ ጀምሮ" convention means from [start] to the END of the chapter, so
     * [end] null reads through the chapter's last verse (both null = the whole
     * chapter). Returns null only when the book or chapter genuinely doesn't
     * exist — a valid chapter always yields a non-empty page.
     *
     * The verse range is clamped to what the chapter actually has: some ~3% of
     * lectionary references over-cite (LXX/Masoretic verse-count differences, or
     * plain source errors like a verse past the chapter's end). Rather than show
     * an empty page, we clamp into range and, if the citation lands entirely
     * outside the chapter, fall back to the whole chapter.
     */
    suspend fun passage(
        context: Context,
        bookKey: String,
        chapter: Int,
        start: Int? = null,
        end: Int? = null,
    ): List<ScriptureVerse>? {
        val book = book(context, bookKey) ?: return null
        val ch = book.chapters.find { it.chapter == chapter } ?: return null
        return citedRange(ch.verses, start, end)
    }

    /**
     * The cited slice of a chapter's verses — the pure half of [passage], so
     * the range rules are unit-testable against the real bundled data.
     */
    fun citedRange(verses: List<ScriptureVerse>, start: Int?, end: Int?): List<ScriptureVerse> {
        if (start == null) return verses
        val maxN = verses.maxOfOrNull { it.n } ?: return verses
        val lo = start.coerceAtMost(maxN)
        val hi = (end ?: maxN).coerceIn(lo, maxN)
        return verses.filter { it.n in lo..hi }.ifEmpty { verses }
    }

    // ---- Gitsawe title resolution -------------------------------------------

    /**
     * Map a raw ግጻዌ book title to a bundled NT book key, or null for non-NT
     * references (Psalms route to the Psalter instead). Matches by keyword +
     * ordinal so it tolerates the data's spelling variants, typos (ማርዎስ→Mark,
     * ያዕቆን→James), double spaces, and the ፩/፪/፫ vs 1ኛ/2ኛ ordinal forms.
     */
    fun resolveBookKey(rawTitle: String): String? {
        val t = rawTitle.replace(" ", "")
        val ord = ordinal(t)
        fun has(vararg xs: String) = xs.any { it in t }
        return when {
            has("ራዕይ") -> "revelation"
            has("ማቴዎስ") -> "matthew"
            has("ማርቆስ", "ማርዎስ") -> "mark"
            has("ሉቃስ") -> "luke"
            has("ሐዋርያት") -> "acts"                 // ግብረ ሐዋርያት or የሐዋርያት ሥራ
            has("ሮሜ") -> "romans"
            has("ቆሮንቶስ", "ቈሮንቶስ") -> if ((ord ?: 1) == 1) "1-corinthians" else "2-corinthians"
            has("ገላትያ") -> "galatians"
            has("ኤፌሶን") -> "ephesians"
            has("ፊልጵስዩስ", "ፊልጲስዮስ") -> "philippians"
            has("ቈላስይስ", "ቆላስይስ") -> "colossians"
            has("ተሰሎንቄ") -> if ((ord ?: 1) == 1) "1-thessalonians" else "2-thessalonians"
            has("ጢሞቴዎስ") -> if ((ord ?: 1) == 1) "1-timothy" else "2-timothy"
            has("ቲቶ") -> "titus"
            has("ፊልሞና") -> "philemon"
            has("ዕብራውያን") -> "hebrews"
            has("ጴጥሮስ") -> if ((ord ?: 1) == 1) "1-peter" else "2-peter"
            has("ያዕቆብ", "ያዕቆን") -> "james"
            has("ይሁዳ") -> "jude"
            has("ዮሐንስ") -> when {
                has("ወንጌል") -> "john"
                ord == 2 -> "2-john"
                ord == 3 -> "3-john"
                else -> "1-john"
            }
            else -> null                            // Psalms (መዝሙረ ዳዊት) and anything unknown
        }
    }

    /** First ordinal marker in a book title: ፫/3, ፪/2, ፩/1 — or null if none. */
    private fun ordinal(t: String): Int? = when {
        t.any { it == '፫' || it == '3' } -> 3
        t.any { it == '፪' || it == '2' } -> 2
        t.any { it == '፩' || it == '1' } -> 1
        else -> null
    }
}
