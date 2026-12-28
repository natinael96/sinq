package com.sinq.app.data

import com.sinq.app.model.VerseRef

/**
 * Where a ግጻዌ (Gitsawe) reading reference should open. Psalms land in the
 * Psalms and Bible references land in the unified Scripture reading system.
 */
sealed interface ReadingTarget {

    /**
     * A psalm in the Psalter. [sectionIndex] is the index the `psalter?section=`
     * route expects (psalm number − 1); [startVerse]/[endVerse] let a future
     * verse-level scroll land on the cited verses.
     */
    data class Psalm(
        val number: Int,
        val sectionIndex: Int,
        val startVerse: Int?,
        val endVerse: Int?,
    ) : ReadingTarget

    /** A New Testament passage, addressed by bundled book key + chapter + range. */
    data class NtPassage(
        val bookKey: String,
        val chapter: Int,
        val start: Int?,
        val end: Int?,
    ) : ReadingTarget
}

/**
 * Turns a Gitsawe [VerseRef] into a navigable [ReadingTarget]. Psalms (መዝሙረ
 * ዳዊት) route to the Psalter — Gitsawe and the Psalter share the same Ethiopian
 * (LXX) psalm numbering, so the chapter number is the psalm number. Everything
 * else goes through [ScriptureRepository.resolveBookKey]. Returns null when the
 * reference has no chapter or the book can't be identified.
 */
object GitsaweLinks {

    /**
     * The service whose readings are being opened, as passage routes in the
     * order they are read, so the passage page can lead from one to the next.
     * Only ever a convenience: a page opened from elsewhere is not in it and
     * simply stands alone.
     */
    var readingRun: List<Pair<String, String>> = emptyList()

    fun target(verse: VerseRef): ReadingTarget? {
        val title = verse.bookTitle ?: return null
        val chapter = verse.chapter ?: return null
        if (isPsalms(title)) {
            return ReadingTarget.Psalm(
                number = chapter,
                sectionIndex = chapter - 1,
                startVerse = verse.start,
                endVerse = verse.end,
            )
        }
        val key = ScriptureRepository.resolveBookKey(title) ?: return null
        return ReadingTarget.NtPassage(key, chapter, verse.start, verse.end)
    }

    /**
     * Route to the dedicated passage page — the focused view a ግጻዌ section
     * opens on. [role] is the lectionary role label (ምስባክ, ወንጌል, …), carried
     * for the page header; it is display-only and URL-encoded here.
     */
    fun passageRoute(
        target: ReadingTarget,
        role: String? = null,
        chant: String? = null,
        chantAmharic: String? = null,
    ): String {
        val roleParam = role?.takeIf { it.isNotBlank() }
            ?.let { "&role=${android.net.Uri.encode(it)}" } ?: ""
        // The ምስባክ as the ግጻዌ prints it. It rides in the route rather than
        // being looked up again because the passage page is reached from four
        // different lectionary tables and knows only where it was pointed.
        val chantParam = chant?.takeIf { it.isNotBlank() }
            ?.let { "&chant=${android.net.Uri.encode(it)}" } ?: ""
        val chantAmParam = chantAmharic?.takeIf { it.isNotBlank() }
            ?.let { "&chantAm=${android.net.Uri.encode(it)}" } ?: ""
        return when (target) {
            is ReadingTarget.Psalm ->
                "gitsawePassage?psalm=${target.number}" +
                    "&start=${target.startVerse ?: -1}&end=${target.endVerse ?: -1}" +
                    roleParam + chantParam + chantAmParam
            is ReadingTarget.NtPassage ->
                "gitsawePassage?book=${target.bookKey}&chapter=${target.chapter}" +
                    "&start=${target.start ?: -1}&end=${target.end ?: -1}" +
                    roleParam + chantParam + chantAmParam
        }
    }

    /**
     * Route to the full reader, landed on the chapter that holds the passage
     * (the Psalter for psalms) — the passage page's "open the chapter" action.
     */
    fun chapterRoute(target: ReadingTarget): String = when (target) {
        is ReadingTarget.Psalm ->
            "psalter?section=${target.sectionIndex}" +
                "&start=${target.startVerse ?: -1}&end=${target.endVerse ?: -1}"
        is ReadingTarget.NtPassage ->
            "scripture/${target.bookKey}/${target.chapter}" +
                "?start=${target.start ?: -1}&end=${target.end ?: -1}"
    }

    /** Route to the whole book — the passage page's "open the book" action. */
    fun bookRoute(target: ReadingTarget): String = when (target) {
        is ReadingTarget.Psalm -> "psalter"
        is ReadingTarget.NtPassage -> "scripture/${target.bookKey}/1"
    }

    fun isPsalms(title: String): Boolean {
        val t = title.replace(" ", "")
        return t.contains("ዳዊት") || t.contains("መዝሙረ")
    }
}
