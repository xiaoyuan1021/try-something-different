package com.trysomethingdifferent.app.deals

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BenefitRefreshTest {
    private val today = LocalDate.parse("2026-12-01")
    private val brand = Deal(
        id = "kfc-thursday", brand = "肯德基", title = "疯狂星期四", details = "指定门店",
        schedule = DealSchedule(DealRhythm.WEEKLY, weekDays = setOf(4)), evidence = DealEvidence.OFFICIAL,
        category = DealCategory.BRAND_OFFICIAL, kind = DealKind.DISCOUNT,
        sourceUrl = "https://apps.apple.com/cn/app/KFC/id587238847", checkedOn = today,
        benefit = "周四专享价", eligibility = "活动门店", steps = listOf("选店"), claimChannel = "品牌 App",
        sourceLabel = "官方应用介绍", sourceChecks = listOf("疯狂星期四", "周四上App"),
    )
    private val bank = brand.copy(
        id = "psbc-debit", category = DealCategory.BANK_DISCOUNT, kind = DealKind.PAYMENT_DISCOUNT,
        sourceUrl = "https://www.psbc.com/cn/grfw/yxk/jjkyhhd/202607/t20260703_437077.html",
        schedule = DealSchedule(DealRhythm.DATE_RANGE, start = today.plusDays(9), end = today.plusDays(30)),
        debitCardEligible = true,
    )
    private val ai = brand.copy(
        id = "aliyun-trial", category = DealCategory.AI_OFFICIAL, kind = DealKind.TRIAL,
        sourceUrl = "https://help.aliyun.com/zh/model-studio/new-free-quota",
        schedule = DealSchedule(), trialDays = 90,
    )

    @Test
    fun `legacy cache community results and credit card offers are not admitted through search or favorites`() {
        val legacy = brand.copy(id = "old-id", category = null)
        val personal = brand.copy(id = "personal:old-id", evidence = DealEvidence.PERSONAL)
        val community = brand.copy(id = "old-rss", sourceUrl = "https://sheng.ganfan.work/offers/offer-f2bed2879220cc7f20bc")
        val credit = bank.copy(id = "credit", debitCardEligible = false)
        val bankCoupon = bank.copy(id = "bank-coupon", kind = DealKind.COUPON)
        val unknownTrial = ai.copy(id = "ordinary-free-tier", trialDays = null)
        val offers = listOf(brand, bank, ai, legacy, personal, community, credit, bankCoupon, unknownTrial)

        assertEquals(setOf(brand.id, bank.id, ai.id),
            selectPublicDeals(offers, null, "", null, today, LocalTime.NOON).map(Deal::id).toSet())
        val saved = offers.map(Deal::id).toSet() - brand.id
        assertEquals(listOf(bank.id),
            selectPublicDeals(offers, DealCategory.BANK_DISCOUNT, "肯德基 周四", saved, today, LocalTime.NOON).map(Deal::id))
        assertTrue(selectPublicDeals(offers, DealCategory.BRAND_OFFICIAL, "", saved, today, LocalTime.NOON).isEmpty())
    }

    @Test
    fun `official rule change hides an offer and transport failures preserve last confirmation`() {
        val html = "<h1>官方活动说明与当期参与条件，参加前先查看可用门店和商品明细</h1><p>疯狂星期四&#58; 周四上<b>APP</b></p>"
        val checked = requireNotNull(verifyBenefitSource(brand, html, today.plusDays(1)))
        assertTrue(checked.confirmed)
        assertEquals(today.plusDays(1), brand.applyBenefitCheck(checked).checkedOn)
        assertNull(verifyBenefitSource(brand, "<title>Access Denied</title>", today.plusDays(2)))
        assertEquals(today.plusDays(1), brand.applyBenefitCheck(checked).applyBenefitCheck(null).checkedOn)
        val changed = requireNotNull(verifyBenefitSource(brand, html.replace("周四上", "下周再上"), today.plusDays(2)))
        assertFalse(changed.confirmed)
        val ended = requireNotNull(verifyBenefitSource(brand, html + "<p>本活动已提前结束</p>", today.plusDays(2)))
        assertFalse(ended.confirmed)
        assertTrue(selectPublicDeals(listOf(brand.applyBenefitCheck(changed)), null, "", null, today.plusDays(2),
            LocalTime.NOON).isEmpty())
        val newRules = brand.copy(sourceChecks = listOf("新版条件"), checkedOn = today.plusDays(3))
        assertEquals(newRules, newRules.applyBenefitCheck(changed))
    }

    @Test
    fun `natural expiry and scheduled availability use official calendar even offline`() {
        val noon = LocalTime.NOON
        assertEquals(DealStatus.UPCOMING, brand.statusAt(today, noon))
        assertEquals(DealStatus.CLAIMABLE, brand.statusAt(today.plusDays(2), noon))
        assertEquals(DealStatus.LEAD, brand.statusAt(today.plusDays(46), noon))
        assertEquals(DealStatus.UPCOMING, bank.statusAt(today, noon))
        assertEquals(DealStatus.CLAIMABLE, bank.statusAt(today.plusDays(9), noon))
        assertEquals(DealStatus.EXPIRED, bank.statusAt(today.plusDays(31), noon))
        val endOnly = DealSchedule(DealRhythm.DATE_RANGE, end = today.plusDays(30))
        assertEquals("截至 2026-12-31", endOnly.label())
        assertTrue(endOnly.includes(today))
        assertFalse(endOnly.includes(today.plusDays(31)))
    }

    @Test
    fun `official source boundary rejects alternate authority and credit card paths`() {
        assertFalse(approvedBenefitSource(DealCategory.BRAND_OFFICIAL, "https://apps.apple.com@elsewhere.com/cn/app/KFC/id587238847"))
        assertFalse(approvedBenefitSource(DealCategory.BRAND_OFFICIAL, "https://apps.apple.com/cn/app/KFC/id0000000"))
        assertFalse(approvedBenefitSource(DealCategory.AI_OFFICIAL, brand.sourceUrl.orEmpty()))
        assertFalse(approvedBenefitSource(DealCategory.BANK_DISCOUNT, "https://www.psbc.com/cn/grfw/xyk/tyhd/qgthhd/202609/p.html"))
        assertTrue(approvedBenefitSource(DealCategory.BANK_DISCOUNT, bank.sourceUrl.orEmpty()))
    }
}
