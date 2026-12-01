package com.trysomethingdifferent.app.deals

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DealScheduleTest {
    @Test
    fun `weekly schedule crosses the year using actual weekday`() {
        val weekend = DealSchedule(DealRhythm.WEEKLY, weekDays = setOf(6, 7))

        assertFalse(weekend.includes(day("2026-12-31")))
        assertTrue(weekend.includes(day("2027-01-02")))
        assertTrue(weekend.includes(day("2027-01-03")))
        assertFalse(weekend.includes(day("2027-01-04")))
    }

    @Test
    fun `monthly 31st does not move to a shorter month's final day`() {
        val lastNumber = DealSchedule(DealRhythm.MONTHLY, monthDay = 31)

        assertTrue(lastNumber.includes(day("2027-01-31")))
        assertFalse(lastNumber.includes(day("2027-02-28")))
        assertFalse(lastNumber.includes(day("2027-04-30")))
        assertTrue(lastNumber.includes(day("2027-05-31")))
    }

    @Test
    fun `one offer can recur on several days each month`() {
        val everyEight = DealSchedule(DealRhythm.MONTHLY, monthDays = setOf(8, 18, 28))
        assertTrue(everyEight.includes(day("2026-12-08")))
        assertTrue(everyEight.includes(day("2026-12-18")))
        assertTrue(everyEight.includes(day("2027-02-28")))
        assertFalse(everyEight.includes(day("2026-12-19")))
        assertEquals("每月 8、18、28 日", everyEight.label())
    }

    @Test
    fun `fixed date range includes both boundaries and expires the following day`() {
        val range = DealSchedule(DealRhythm.DATE_RANGE, start = day("2026-12-31"), end = day("2027-01-01"))

        assertFalse(range.includes(day("2026-12-30")))
        assertTrue(range.includes(day("2026-12-31")))
        assertTrue(range.includes(day("2027-01-01")))
        assertFalse(range.expired(day("2027-01-01")))
        assertFalse(range.includes(day("2027-01-02")))
        assertTrue(range.expired(day("2027-01-02")))
    }

    @Test
    fun `unknown dates don't put an offer into Today`() {
        val undated = DealSchedule()

        assertFalse(undated.includes(day("2026-11-30")))
        assertFalse(undated.expired(day("2026-11-30")))
        assertNull(dateOrNull("2026-02-29"))
    }

    @Test
    fun `offer link must be an HTTPS URL with an unambiguous host`() {
        assertEquals("https://example.com/coupon?a=1", dealHttpsUrl("  HTTPS://example.com/coupon?a=1 "))
        assertNull(dealHttpsUrl("https://trusted.example@other.example/"))
        assertNull(dealHttpsUrl("https:///coupon"))
        assertNull(dealHttpsUrl("http://example.com/coupon"))
        assertNull(dealHttpsUrl("javascript:alert(1)"))
    }

    private fun day(value: String): LocalDate = LocalDate.parse(value)
}
