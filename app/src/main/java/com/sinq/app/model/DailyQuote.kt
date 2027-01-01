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

private val SPEAKER = Regex("""^(?:(?:Abba|Amma) (\p{L}+)[^'"]{0,60}? said|(?:He|She) (?:also said|said also)),? (['"])""")

/**
 * The saying without its opening "Abba Elias said, '…'", for a place that names
 * the Father itself. Only when the whole of the rest is that one quotation in the
 * Father's own mouth; a saying that tells a story, or has two speakers, is left alone.
 */
fun DailyQuote.withoutSpeaker(): String {
    val text = plainText()
    val opening = SPEAKER.find(text) ?: return text
    val (name, mark) = opening.destructured
    if (name.isNotEmpty() && name !in authorEn.split(' ')) return text
    val rest = text.substring(opening.range.last + 1)
    if (!rest.endsWith(mark)) return text
    val body = rest.dropLast(1)
    // A mark after punctuation closes the quotation before the end.
    if (Regex("[.,?!;:]" + Regex.escape(mark)).containsMatchIn(body)) return text
    return body.trim()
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
