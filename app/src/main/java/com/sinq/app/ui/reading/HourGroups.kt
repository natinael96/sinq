package com.sinq.app.ui.reading

import com.sinq.app.model.Section
import com.sinq.app.ui.strings.Strings

/**
 * The part of the prayer each section belongs to: the watch the book names
 * where it names one, and otherwise the opening, the psalms, the Gospel and
 * the closing.
 */
internal fun hourGroups(sections: List<Section>, s: Strings): List<String> {
    val first = sections.indexOfFirst { it.number != null || it.type == "gospel" }
    return sections.mapIndexed { i, section ->
        section.part ?: when {
            section.type == "gospel" -> s.gospelTag
            section.number != null -> s.psalmsGroup
            i < first -> s.openingGroup
            else -> s.closingGroup
        }
    }
}
