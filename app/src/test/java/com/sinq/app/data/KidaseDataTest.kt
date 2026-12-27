package com.sinq.app.data

import com.sinq.app.model.KidaseIndex
import com.sinq.app.model.KidaseLine
import com.sinq.app.model.KidaseText
import com.sinq.app.ui.kidase.kidaseRows
import com.sinq.app.ui.kidase.rowNumbered
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bundled መጽሐፈ ቅዳሴ, read through the models the app reads it with. */
class KidaseDataTest {

    private val dir = listOf("src/main/assets/content/kidase", "app/src/main/assets/content/kidase")
        .map(::File).first { it.isDirectory }
    private val json = Json
    private val index = json.decodeFromString<KidaseIndex>(File(dir, "index.json").readText())
    private val texts = index.groups.flatMap { it.texts }.flatMap { meta ->
        meta.title.keys.map { json.decodeFromString<KidaseText>(File(dir, "$it/${meta.id}.json").readText()) }
    }

    private fun each(check: (KidaseText, KidaseLine) -> Unit) =
        texts.forEach { t -> t.sections.forEach { s -> s.lines.forEach { check(t, it) } } }

    @Test
    fun `fourteen anaphoras are in both editions`() {
        val anaphoras = index.groups.single { it.id == "anaphora" }.texts
        assertEquals(14, anaphoras.size)
        anaphoras.forEach { assertEquals(it.id, setOf("am", "ge"), it.title.keys) }
        assertEquals(42, texts.size)
    }

    @Test
    fun `no label or markup of the scan is left in the words`() {
        val label = Regex("ይ ?[.።] ?[ካክሕህዲዳ](?![ሀ-ፚ])|[A-Za-z0-9<>*_]|እማሬ[^”]")
        each { t, line ->
            assertTrue("${t.edition}/${t.id}: ${line.text}", label.find(line.text) == null)
            assertTrue("${t.edition}/${t.id} ${line.n} is empty", line.text.isNotBlank() || line.see != null)
        }
    }

    @Test
    fun `red spans fall inside the line and speakers are known`() {
        each { t, line ->
            var last = 0
            line.red.forEach { (a, b) ->
                assertTrue("${t.id} ${line.n}", a in last until b && b <= line.text.length)
                last = b
            }
            assertTrue(line.who, line.who in setOf(null, KidaseLine.PRIEST, KidaseLine.DEACON, KidaseLine.PEOPLE))
        }
    }

    @Test
    fun `every reference lands on a passage`() {
        each { t, line ->
            line.see?.let { see ->
                val target = texts.single { it.edition == t.edition && it.id == see.text }
                if (see.from > 0) assertTrue("${t.id} ${line.n} -> $see", rowNumbered(kidaseRows(target), see.from) >= 0)
            }
        }
    }

    @Test
    fun `every anaphora the lectionary can name opens a text`() {
        val gitsawe = File(dir.parentFile, "gitsawe").listFiles().orEmpty().filter { it.name.endsWith("-gitsawe.json") }
        val named = gitsawe.flatMap { file ->
            Regex("\"kidassie\"\\s*:\\s*\\[([^]]*)]").findAll(file.readText())
                .flatMap { m -> Regex("\"([^\"]+)\"").findAll(m.groupValues[1]).map { it.groupValues[1] } }
        }.flatMap { Anaphora.allOf(listOf(it)) }
        assertTrue(named.size > 300)
        named.mapNotNull { it.textId }.toSet().forEach { assertTrue(it, index.text(it) != null) }
        val lost = named.filter { it.textId == null }.map { it.name }.toSet()
        assertTrue("name no text: $lost", lost.size <= 4)
    }
}
