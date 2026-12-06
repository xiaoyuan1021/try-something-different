package com.trysomethingdifferent.app.deals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DealScheduleTest {
    @Test
    fun `upstream collector deadlines also accept SQL-style UTC timestamps`() {
        assertEquals(publication, radarInstant("2026-12-06 08:00:00"))
        assertEquals(publication, radarInstant("2026-12-06T16:00:00+08:00"))
        assertNull(radarInstant("2026-02-31 08:00:00"))
    }

    @Test
    fun `expired items leave the live list at the deadline but stay in favorites`() {
        val old = resource("1").copy(expiresAt = publication.plusSeconds(5))
        val updated = resource("2").copy(title = "更新的标题")
        val archived = resource("3")
        val saved = listOf(old, resource("2"), archived).associateBy(Deal::id)
        val rows = listOf(old, updated)
        assertEquals(rows, radarCandidates(rows, saved, false, publication))
        assertEquals(listOf(updated), radarCandidates(rows, saved, false, publication.plusSeconds(5)))
        assertEquals(setOf(old, updated, archived), radarCandidates(rows, saved, true, publication.plusSeconds(5)).toSet())
        assertEquals(saved.values.toSet(), radarCandidates(emptyList(), saved, true, publication).toSet())
    }

    @Test
    fun `search combines category source redemption code and multiple terms`() {
        val rows = listOf(resource("1"), resource("2", "rss-games").copy(category = "game"))
        val software = RadarCategory("software", "软件授权")
        val directory = RadarDirectory(mapOf("v2ex-free" to "V2EX 免费赠送"), mapOf(software.key to software))
        assertEquals(listOf(rows.first()), searchRadarDeals(rows, "v2EX radar 领取 软件", directory))
        assertTrue(searchRadarDeals(rows, "免费赠送", directory).none { it.category == "game" })
        assertEquals(rows, searchRadarDeals(rows, " ", directory))
    }

    @Test
    fun `category finder includes empty and new categories and searches upstream descriptions`() {
        val categories = listOf(RadarCategory("game", "游戏", "平台限免"), RadarCategory("software", "软件授权", "正版工具"))
        val directory = RadarDirectory(categories = categories.associateBy(RadarCategory::key),
            groups = listOf(CategoryGroup("福利与交易", listOf("game", "software"))))
        val counts = mapOf("software" to 3, "new-category" to 1)
        assertEquals(listOf("software", "game", "new-category"), directory.filterGroups(counts, "").flatMap { it.categories })
        assertEquals(listOf("game"), directory.filterGroups(counts, "福利 限免").single().categories)
        assertEquals(listOf("software"), directory.filterGroups(counts, "SOFTWARE").single().categories)
        assertTrue(directory.filterGroups(counts, "不存在的栏目").isEmpty())
    }

    @Test
    fun `source link preserves the original query and only opens unambiguous HTTPS URLs`() {
        assertEquals("https://example.com/coupon?a=1#claim", dealHttpsUrl(" HTTPS://example.com/coupon?a=1#claim "))
        for (url in listOf("https://trusted.example@other.example/", "https:///coupon", "http://example.com/",
            "javascript:alert(1)", "intent://example.com/")) assertNull(dealHttpsUrl(url))
    }
}
