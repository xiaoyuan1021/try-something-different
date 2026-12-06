package com.trysomethingdifferent.app.deals

import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

internal val publication: Instant = Instant.parse("2026-12-06T08:00:00Z")
internal fun resource(id: String, source: String = "v2ex-free") = Deal(
    sourceId = source, externalId = id, title = "免费工具 $id", url = "https://example.com/item/$id",
    summary = "凭兑换码领取", category = "software", obtain = ObtainMode.CONDITIONAL,
    publishedAt = publication, expiresAt = null, codes = listOf("RADAR"),
)

class BenefitRefreshTest {
    @Test
    fun `pagination advances by upstream row count and preserves distinct sources`() = runBlocking {
        val a = resource("42")
        val b = resource("42", "linuxdo-welfare")
        val offsets = mutableListOf<Int>()
        val catalog = loadRadarFeed { offset ->
            offsets += offset
            when (offset) {
                0 -> RadarPage(0, 4, 2, listOf(a))
                2 -> RadarPage(2, 4, 2, listOf(a, b))
                else -> error("Unexpected offset $offset")
            }
        }
        assertEquals(listOf(0, 2), offsets)
        assertEquals(listOf(a, b), catalog.items)
        assertFalse(catalog.bundled)
    }

    @Test
    fun `failed or malformed later page never returns a partial replacement`() {
        val first = RadarPage(0, 2, 1, listOf(resource("1")))
        for (invalid in listOf(RadarPage(0, 2, 1, first.items), RadarPage(1, 2, 0, emptyList()),
            RadarPage(1, 2, 1, emptyList()))) {
            assertThrows(IOException::class.java) {
                runBlocking { loadRadarFeed { if (it == 0) first else invalid } }
            }
        }
        assertThrows(IOException::class.java) {
            runBlocking { loadRadarFeed { if (it == 0) first else throw IOException("offline") } }
        }
        assertTrue(runBlocking { loadRadarFeed { RadarPage(0, 0, 0, emptyList()) } }.items.isEmpty())
    }

    @Test
    fun `automatic sync skips a recent complete download but not the bundled seed`() {
        val cached = RadarSnapshot(publication, emptyList())
        assertFalse(cached.needsRefresh(publication.plusSeconds(1799)))
        assertTrue(cached.needsRefresh(publication.plusSeconds(1800)))
        assertTrue(cached.needsRefresh(publication.minusSeconds(1)))
        assertTrue(cached.copy(bundled = true).needsRefresh(publication))
    }
}
