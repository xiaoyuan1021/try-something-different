package com.trysomethingdifferent.app.deals

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BenefitRefreshTest {
    private val bundledDate = LocalDate.parse("2026-12-01")
    private val source = BenefitProbe("https://api.github.com/repos/github/docs/contents/README.md", listOf("GitHub Docs"), false)

    @Test
    fun `source must be approved and contain all required evidence`() {
        assertTrue(source.allowed())
        assertTrue(source.confirms("Welcome to GitHub Docs"))
        assertFalse(source.copy(markers = listOf("GitHub Docs", "120 core hours")).confirms("GitHub Docs"))
        assertFalse(source.copy(url = "https://api.github.com@example.com/data").allowed())
        assertFalse(source.copy(url = "https://api.github.com:444/repos/github/docs/contents/README.md").allowed())
        assertFalse(source.copy(url = "https://www.github.com/github/docs").allowed())
    }

    @Test
    fun `offline and partial refresh retain last usable record`() {
        val first = deal("first")
        val second = deal("second")
        val cached = BenefitVerification(source.key, bundledDate.plusDays(1), "v1.0.0")
        val fresh = BenefitVerification(source.key, bundledDate.plusDays(2), "v1.0.1")
        val previous = mapOf(first.id to cached)

        assertEquals(listOf(first, second), applyBenefitChecks(listOf(first, second), emptyMap()))
        assertEquals(cached.checkedOn, applyBenefitChecks(listOf(first, second), previous).first().checkedOn)
        val next = applyBenefitChecks(listOf(first, second), previous, mapOf(second.id to fresh))
        assertEquals(listOf("v1.0.0", "v1.0.1"), next.map { it.latestVersion })
        assertEquals(first, first.withVerification(cached.copy(key = "changed source")))
        assertEquals(first, first.withVerification(cached.copy(checkedOn = bundledDate.minusDays(1))))
    }

    @Test
    fun `expired public offers leave discovery while saved and personal records remain accessible`() {
        val end = bundledDate.plusDays(1)
        val today = end.plusDays(1)
        val expired = deal("past").copy(schedule = DealSchedule(DealRhythm.DATE_RANGE, start = bundledDate, end = end))
        assertTrue(expired.isDiscoverable(end, saved = false))
        assertFalse(expired.isDiscoverable(today, saved = false))
        assertTrue(expired.isDiscoverable(today, saved = true))
        assertTrue(expired.copy(evidence = DealEvidence.PERSONAL).isDiscoverable(today, saved = false))
    }

    private fun deal(id: String) = Deal(id, "GitHub", "权益", "", DealSchedule(), DealEvidence.OFFICIAL,
        checkedOn = bundledDate, digital = true, probe = source)
}
