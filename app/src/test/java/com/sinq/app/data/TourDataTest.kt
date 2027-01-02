package com.sinq.app.data

import com.sinq.app.model.TourContent
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the bundled tour: nothing blank, uniquely keyed, and its routes are real. */
class TourDataTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun find(rel: String): File =
        listOf(File(rel), File("app/$rel")).first { it.isFile }

    private val content: TourContent by lazy {
        json.decodeFromString(find("src/main/assets/content/tour/tour.json").readText())
    }


    @Test
    fun `decodes with at least one tour`() {
        assertTrue(content.tours.isNotEmpty())
    }

    @Test
    fun `version codes are unique`() {
        val codes = content.tours.map { it.versionCode }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.all { it > 0 })
    }

    @Test
    fun `every page has a title and points`() {
        for (t in content.tours) {
            assertTrue("${t.version} has no pages", t.pages.isNotEmpty())
            for ((i, p) in t.pages.withIndex()) {
                assertTrue("${t.version} p$i title", p.title.isNotBlank())
                assertTrue("${t.version} p$i points", p.points.isNotEmpty() && p.points.all { it.isNotBlank() })
            }
        }
    }

    @Test
    fun `the newest tour runs from 1_10 to 1_15`() {
        val newest = content.tours.maxBy { it.versionCode }
        assertEquals((10..15).map { "1.$it.0" }, newest.pages.map { it.version })
    }
}
