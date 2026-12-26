package com.sinq.app.data

import android.content.Context
import android.util.Log
import com.sinq.app.model.DailyQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlin.random.Random

/**
 * Loads and caches the bundled 366-day Desert Fathers sayings (Apophthegmata Patrum / የአበው ምክር).
 */
object DailyQuoteRepository {

    private const val TAG = "DailyQuoteRepository"
    private const val PATH = "content/daily_quotes.json"

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cache: List<DailyQuote>? = null

    /** Rotation order over [cache], built once from it — see [interleavedOrder]. */
    @Volatile
    private var rotationCache: Pair<List<DailyQuote>, IntArray>? = null

    private val FALLBACK_QUOTE = DailyQuote(
        day = 1,
        dayGeez = "፩",
        authorEn = "Abba Antony the Great",
        authorAm = "አባ እንጦንስ ዓቢይ",
        quote = "Lord, I want to be saved but these thoughts do not leave me alone; what shall I do in my affliction? How can I be saved? ... Do this and you will be saved.",
        quoteId = "1",
        sayingNumber = 1,
        sayingNumberGeez = "፩",
        section = "ALPHA",
        sectionGeez = "አልፋ (ALPHA)",
    )

    suspend fun quotes(context: Context): List<DailyQuote> =
        cache ?: withContext(Dispatchers.IO) {
            loadFromAssets(context)
        }

    suspend fun quoteById(context: Context, id: String): DailyQuote? =
        quotes(context).find { it.quoteId == id }

    fun quotesBlocking(context: Context): List<DailyQuote> {
        cache?.let { return it }
        return synchronized(this) {
            cache ?: loadFromAssets(context)
        }
    }

    private fun loadFromAssets(context: Context): List<DailyQuote> {
        return runCatching {
            val raw = context.applicationContext.assets.open(PATH).bufferedReader().use { it.readText() }
            json.decodeFromString<List<DailyQuote>>(raw)
        }.onFailure { Log.e(TAG, "Failed to load daily quotes from $PATH", it) }
            .getOrNull()
            ?.also { cache = it }
            ?: listOf(FALLBACK_QUOTE)
    }

    /**
     * Continuous multi-year rotation index:
     * Advances by exactly 1 quote per day across years, rotating through the entire
     * corpus of Desert Fathers sayings without repeating for ~2.3 years.
     * Consecutive years never show the same quotes on the same day.
     *
     * This is a position in the rotation, not in the file: [interleavedOrder]
     * maps it to the saying.
     */
    fun quoteIndexFor(date: LocalDate, total: Int): Int {
        if (total <= 0) return 0
        val baseEpoch = LocalDate.of(2026, 1, 1).toEpochDay()
        val dayOffset = date.toEpochDay() - baseEpoch
        return Math.floorMod(dayOffset, total.toLong()).toInt()
    }

    /**
     * The order the days walk the corpus in, so that no two consecutive days
     * — the wrap from the last day of the cycle to the first included — give
     * the same Father.
     *
     * The asset is kept in the order of the Apophthegmata itself (alphabetical
     * by Father, as the Hub browses it), and stepping through it a day at a
     * time meant 38 days of Abba Antony followed by 209 of Abba Poemen. The
     * file is not reordered: `day` and `quote_id` keep their meaning, so no
     * bookmark moves. Only the walk is.
     *
     * Each Father's sayings are spread evenly over the cycle — the j-th of k
     * sayings lands near (j + phase) / k, the phase offset by the golden ratio
     * so Fathers with the same count do not land on the same days — and the
     * rare collisions that leaves are repaired by pulling a later saying of
     * another Father forward. Deterministic: every device shows the same
     * saying on the same day.
     */
    internal fun interleavedOrder(authors: List<String>): IntArray {
        val n = authors.size
        if (n < 2) return IntArray(n) { it }
        val groups = LinkedHashMap<String, MutableList<Int>>()
        authors.forEachIndexed { i, a -> groups.getOrPut(a) { mutableListOf() }.add(i) }

        val slots = ArrayList<Pair<Double, Int>>(n)
        groups.values.forEachIndexed { g, members ->
            val phase = (g * 0.6180339887498949) % 1.0
            members.forEachIndexed { j, idx -> slots += (j + phase) / members.size to idx }
        }
        slots.sortWith(compareBy<Pair<Double, Int>>({ it.first }, { it.second }))
        val order = slots.mapTo(ArrayList(n)) { it.second }

        fun author(k: Int) = authors[order[k]]
        var i = 1
        while (i < n) {
            if (author(i) == author(i - 1)) {
                val repeated = author(i)
                for (j in i + 1 until n) {
                    // Pull j forward only if it is another Father and lifting
                    // it out does not make its own neighbours collide.
                    if (author(j) != repeated && (j + 1 >= n || author(j - 1) != author(j + 1))) {
                        order.add(i, order.removeAt(j))
                        break
                    }
                }
            }
            i++
        }
        return order.toIntArray()
    }

    private fun rotation(list: List<DailyQuote>): IntArray {
        rotationCache?.let { (forList, order) -> if (forList === list) return order }
        return interleavedOrder(list.map { it.authorEn }).also { rotationCache = list to it }
    }

    private fun pick(list: List<DailyQuote>, date: LocalDate): DailyQuote {
        if (list.isEmpty()) return FALLBACK_QUOTE
        return list[rotation(list)[quoteIndexFor(date, list.size)]]
    }

    /**
     * Retrieves today's Desert Father saying for the given date using the multi-year rotation cycle.
     */
    suspend fun quoteFor(context: Context, date: LocalDate): DailyQuote = pick(quotes(context), date)

    /**
     * Synchronous retrieval for BroadcastReceivers, Alarms, and RemoteViews Widgets.
     */
    fun quoteForBlocking(context: Context, date: LocalDate): DailyQuote = pick(quotesBlocking(context), date)

    /**
     * A saying chosen at random, never [exclude] itself and, where the corpus
     * allows, never by the same Father — "another saying" that turned up the
     * next of Abba Poemen's 209 would not read as another.
     */
    internal fun randomFrom(list: List<DailyQuote>, exclude: DailyQuote?, random: Random = Random.Default): DailyQuote {
        if (list.isEmpty()) return FALLBACK_QUOTE
        if (exclude == null) return list.random(random)
        val otherFather = list.filter { it.authorEn != exclude.authorEn }
        if (otherFather.isNotEmpty()) return otherFather.random(random)
        return list.filter { it.quoteId != exclude.quoteId }.ifEmpty { list }.random(random)
    }

    suspend fun randomQuoteExcluding(context: Context, exclude: DailyQuote?): DailyQuote =
        randomFrom(quotes(context), exclude)

    /** One saying by its permanent id, or null when it is not in the corpus. */
    suspend fun byId(context: Context, quoteId: String): DailyQuote? =
        quotes(context).firstOrNull { it.quoteId == quoteId }

    private const val GLOSSARY_PATH = "content/desert_fathers_glossary.json"

    @Volatile
    private var glossaryCache: List<com.sinq.app.model.DesertFatherGlossaryTerm>? = null

    fun glossary(context: Context): List<com.sinq.app.model.DesertFatherGlossaryTerm> {
        glossaryCache?.let { return it }
        return synchronized(this) {
            glossaryCache ?: runCatching {
                val raw = context.applicationContext.assets.open(GLOSSARY_PATH).bufferedReader().use { it.readText() }
                json.decodeFromString<List<com.sinq.app.model.DesertFatherGlossaryTerm>>(raw)
            }.onFailure { Log.e(TAG, "Failed to load glossary from $GLOSSARY_PATH", it) }
                .getOrDefault(emptyList())
                .also { glossaryCache = it }
        }
    }
}
