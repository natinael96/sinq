package com.sinq.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One patristic saying for daily contemplation (Apophthegmata Patrum / የአበው ምክር).
 */
@Serializable
data class DailyQuote(
    val day: Int,
    @SerialName("day_geez") val dayGeez: String,
    @SerialName("author_en") val authorEn: String,
    @SerialName("author_am") val authorAm: String,
    val quote: String,
    @SerialName("quote_id") val quoteId: String,
    @SerialName("saying_number") val sayingNumber: Int? = null,
    @SerialName("saying_number_geez") val sayingNumberGeez: String? = null,
    val section: String? = null,
    @SerialName("section_geez") val sectionGeez: String? = null,
)

private val GLOSS = Regex("""\s*\{[^}]*\}""")
private val SENTENCE_END = Regex("""[.?!።፤]['’”"»)]*(?=\s|$)""")

/** The saying without its {glosses}, for the places that cannot set them apart. */
fun DailyQuote.plainText(): String = quote.replace(GLOSS, "").trim()

/**
 * As much of the saying as fits in [max] characters, stopping where a sentence
 * does. Some of these run to several thousand characters, and a notification
 * cut in the middle of a word reads as a fault.
 */
fun DailyQuote.excerpt(max: Int): String {
    val text = plainText()
    if (text.length <= max) return text
    val head = text.take(max)
    // A full stop in the first third would leave hardly anything to read.
    val sentence = SENTENCE_END.findAll(head).lastOrNull()?.range?.last?.plus(1)?.takeIf { it >= max / 3 }
    val end = sentence ?: head.lastIndexOf(' ').takeIf { it > 0 } ?: max
    return text.take(end).trimEnd() + " …"
}

/** The Father's name in the language of the page. */
fun DailyQuote.author(amharic: Boolean): String =
    if (amharic) authorAm.ifBlank { authorEn } else authorEn.ifBlank { authorAm }

/**
 * Creates a stable Bookmark snapshot from a Desert Fathers daily quote.
 * Adheres to identity stability contract: hourId = "daily_quote", sectionId = quoteId.
 */
fun DailyQuote.toBookmark(channelName: String): Bookmark = Bookmark(
    hourId = "daily_quote",
    hourName = channelName,
    sectionId = quoteId,
    title = authorAm.ifBlank { authorEn },
    subtitle = quote,
    route = "daily_quote?id=$quoteId",
)

/**
 * One technical ascetic or liturgical term from the Desert Fathers glossary.
 */
@Serializable
data class DesertFatherGlossaryTerm(
    val term: String,
    @SerialName("meaning_en") val meaningEn: String,
    @SerialName("meaning_am") val meaningAm: String,
)
