package com.sinq.app.ui.common

import kotlinx.serialization.Serializable

/**
 * A selected passage, ready to leave the app.
 *
 * [verses] is the text as it was read, each with the number it carries in the
 * book — null for a reader whose unit is a paragraph, like ውዳሴ ማርያም or ስንክሳር.
 * [citation] is the Church's own name for the passage, built by
 * [com.sinq.app.data.Citation]; [edition] names the translation where more
 * than one exists, which on this shelf means the Psalter's ግዕዝ and አማርኛ.
 */
data class Passage(
    val verses: List<Pair<Int?, String>>,
    val citation: String? = null,
    val edition: String? = null,
)

/**
 * What travels with a copied verse. Olive Tree and Logos both make this the
 * person's choice and remember it, and they are right to: someone quoting into
 * a sermon wants the reference, and someone quoting into a message does not
 * want three numbers in front of the words.
 *
 * The signature is not here. A share leaves for someone else and says where it
 * came from; a copy is the person quoting Scripture into their own notes, and
 * the app's name in it is only something to delete.
 */
@Serializable
data class CopyFormat(
    val verseNumbers: Boolean = true,
    val reference: Boolean = true,
    val edition: Boolean = true,
    val appAttribution: Boolean = true,
)

/**
 * The one place a passage becomes text. Copy, share, the image card's title and
 * the marks list all come through here, so a verse says the same thing however
 * it leaves.
 */
object PassageFormat {

    /** The verses alone, one per line, numbered when the reader asked for it. */
    fun body(passage: Passage, format: CopyFormat): String =
        passage.verses.joinToString("\n") { (n, text) ->
            if (format.verseNumbers && n != null) {
                "${com.sinq.app.ui.reading.geezNumeral(n)}  $text"
            } else {
                text
            }
        }

    /** "— ሉቃስ ፲፥፴፰–፴፱ · አማርኛ ፲፱፻፹", or null when neither part is wanted. */
    fun citationLine(passage: Passage, format: CopyFormat): String? {
        val parts = listOfNotNull(
            passage.citation?.takeIf { format.reference && it.isNotBlank() },
            passage.edition?.takeIf { format.edition && it.isNotBlank() },
        )
        return if (parts.isEmpty()) null else "— " + parts.joinToString("  ·  ")
    }

    /** The passage as the person has asked to see it copied. */
    fun text(passage: Passage, format: CopyFormat): String =
        listOfNotNull(
            body(passage, format).takeIf { it.isNotBlank() },
            citationLine(passage, format),
        ).joinToString("\n")

    /**
     * The passage in two, for a picture that cannot hold it all: between verses,
     * or inside a lone one at the full stop nearest its middle. One part when
     * there is nowhere to break.
     */
    fun halves(passage: Passage): List<Passage> {
        val verses = passage.verses
        if (verses.size > 1) {
            val half = verses.sumOf { it.second.length } / 2
            var seen = 0
            val at = verses.indexOfFirst { seen += it.second.length; seen >= half }.coerceIn(0, verses.size - 2) + 1
            return listOf(passage.copy(verses = verses.take(at)), passage.copy(verses = verses.drop(at)))
        }
        val (n, text) = verses.firstOrNull() ?: return listOf(passage)
        val at = Regex("[።፤.;!?]+\\s+").findAll(text).map { it.range.last + 1 }.filter { it < text.length }
            .minByOrNull { kotlin.math.abs(it - text.length / 2) } ?: return listOf(passage)
        return listOf(passage.copy(verses = listOf(n to text.take(at).trim())), passage.copy(verses = listOf(null to text.drop(at).trim())))
    }

    /** The heading the image card carries, always named however copy is set. */
    fun heading(passage: Passage): String? =
        listOfNotNull(
            passage.citation?.takeIf { it.isNotBlank() },
            passage.edition?.takeIf { it.isNotBlank() },
        ).takeIf { it.isNotEmpty() }?.joinToString("  ·  ")

    /**
     * Source reference (book, chapter, verse) and edition name.
     * Always present on generated manuscript cards.
     */
    fun cardReference(passage: Passage): String =
        listOfNotNull(
            passage.citation?.takeIf { it.isNotBlank() },
            passage.edition?.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ")

    /**
     * App attribution watermark ("— ስንቅ"), governed by user settings toggle.
     */
    fun cardAttribution(format: CopyFormat): String? =
        if (format.appAttribution) "— ስንቅ" else null
}
