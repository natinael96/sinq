package com.sinq.app.data

import android.content.Context
import android.util.Log
import com.sinq.app.model.MahletIndex
import com.sinq.app.model.MahletMonth
import com.sinq.app.model.MahletKind
import com.sinq.app.model.MahletOrder
import com.sinq.app.model.MahletOrderMeta
import com.sinq.app.model.MahletSeason
import com.sinq.app.ui.common.EthiopianDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * The merged ሥርዓተ ማኅሌት: the book's orders and the Telegram editions of them,
 * over the whole year.
 *
 * The index is small and cached; a month's orders are read only when that month
 * is opened. What this repository adds over a plain loader is [ordersOn] — the
 * ዘመነ ጽጌ orders are appointed by a date falling on a Sunday, so which one
 * applies has to be computed against the actual year rather than looked up.
 */
object MahletRepository {

    private const val TAG = "MahletRepository"
    private const val DIR = "content/mahlet"

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var indexCache: MahletIndex? = null
    private val monthCache = ConcurrentHashMap<Int, List<MahletOrder>>()

    /** Drop the rebuildable caches under memory pressure (see [CacheTrimmer]). */
    fun trimCaches() {
        monthCache.clear()
    }

    suspend fun index(context: Context): MahletIndex =
        indexCache ?: withContext(Dispatchers.IO) {
            read(context, "index.json")
                ?.let { runCatching { json.decodeFromString<MahletIndex>(it) }
                    .onFailure { e -> Log.e(TAG, "Failed to parse the ማኅሌት index", e) }
                    .getOrNull() }
                ?.also { indexCache = it } ?: MahletIndex()
        }

    /** Every order of one Ethiopian month; month 0 holds the undated ones. */
    suspend fun month(context: Context, month: Int): List<MahletOrder> {
        monthCache[month]?.let { return it }
        return withContext(Dispatchers.IO) {
            CacheTrimmer.ensureRegistered(context)
            read(context, "m$month.json")
                ?.let { runCatching { json.decodeFromString<MonthFile>(it).orders }
                    .onFailure { e -> Log.e(TAG, "Failed to parse ማኅሌት month $month", e) }
                    .getOrNull() }
                ?.also { monthCache[month] = it } ?: emptyList()
        }
    }

    suspend fun order(context: Context, id: String): MahletOrder? {
        if (id.isBlank()) return null
        for (m in index(context).months) {
            if (m.orders.none { it.id == id }) continue
            return month(context, m.month).find { it.id == id }
        }
        return null
    }

    /**
     * The orders appointed for a date.
     *
     * Three rules, because the books have three. A dated feast is kept on its
     * day. A ዘመነ ጽጌ order is kept when *its* date falls on a Sunday — the
     * season's services move with the week, which is why the ግጻዌ could only
     * ever call them "the fourth week" and why this needs the calendar to
     * answer. And a feast the book could not date at all — ሆሣዕና, ትንሣኤ, ዕርገት,
     * ጰራቅሊጦስ and their week; ስብከት, ብርሃን, ኖላዊ; the ጽጌ weeks by ordinal — is
     * kept when [MahletComputus] says today is its day. Those live in the
     * month the book printed them in, which need not be the month they fall
     * in this year, so they are found through the index rather than the
     * month file.
     */
    suspend fun ordersOn(context: Context, date: LocalDate): List<MahletOrder> {
        val eth = EthiopianDate.from(date)
        val orders = month(context, eth.month)
        val onDay = orders.filter { it.season == null && it.movable == null && it.day == eth.day }
        val tsige = if (date.dayOfWeek != DayOfWeek.SUNDAY) emptyList()
        else orders.filter { it.season == MahletSeason.TSIGE && it.whenSunday && it.day == eth.day }
        val keys = MahletComputus.on(date)
        val movable = if (keys.isEmpty()) emptyList() else index(context).months
            .flatMap { m -> m.orders.filter { it.movable in keys }.map { m.month to it.id } }
            .mapNotNull { (m, id) -> month(context, m).find { it.id == id } }
        return (tsige + onDay + movable).sortedBy { MahletKind.rank(it.kind) }
    }

    /** The first day from [from] that appoints an order, and what it appoints; null within [days] of none. */
    suspend fun nextFrom(context: Context, from: LocalDate, days: Int = 60): Pair<LocalDate, List<MahletOrder>>? {
        for (i in 0L until days) {
            val day = from.plusDays(i)
            ordersOn(context, day).takeIf { it.isNotEmpty() }?.let { return day to it }
        }
        return null
    }

    /** Which months actually hold orders, in the year's order, undated last. */
    suspend fun months(context: Context): List<MahletMonth> =
        index(context).months.sortedBy { if (it.month == 0) 99 else it.month }

    suspend fun meta(context: Context, id: String): MahletOrderMeta? =
        index(context).months.firstNotNullOfOrNull { m -> m.orders.find { it.id == id } }

    @kotlinx.serialization.Serializable
    private data class MonthFile(val month: Int = 0, val orders: List<MahletOrder> = emptyList())

    private fun read(context: Context, name: String): String? = runCatching {
        context.applicationContext.assets.open("$DIR/$name").readBytes().decodeToString()
    }.onFailure { Log.e(TAG, "Failed to read $DIR/$name", it) }.getOrNull()
}
