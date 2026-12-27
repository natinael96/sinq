package com.sinq.app.ui.mahlet

import com.sinq.app.model.MahletPart
import org.junit.Assert.assertEquals
import org.junit.Test

class EitherOrTest {

    private fun part(key: String, verse: String, or: Boolean = false) =
        MahletPart(key = key, verse = verse, alternative = or)

    private fun shape(vararg parts: MahletPart) =
        eitherOr(parts.toList()).map { place -> place.map { option -> option.joinToString("") { it.verse } } }

    @Test
    fun `parts with no choice stay as they are`() =
        assertEquals(listOf(listOf("a"), listOf("b")), shape(part("ዚቅ", "a"), part("ወረብ", "b")))

    @Test
    fun `each alternative of the same name is a choice of its own`() = assertEquals(
        listOf(listOf("a", "b", "c"), listOf("d")),
        shape(part("ዚቅ", "a"), part("ዚቅ", "b", true), part("ዚቅ", "c", true), part("ወረብ", "d")),
    )

    @Test
    fun `an alternative pair replaces the pair before it`() = assertEquals(
        listOf(listOf("m"), listOf("ab", "cd")),
        shape(part("መልክእ", "m"), part("ዚቅ", "a"), part("ወረብ", "b"), part("ዚቅ", "c", true), part("ወረብ", "d", true)),
    )
}
