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
    private val offerId = "offer-d9e7ce5b347005930d6a"
    private val candidate = BenefitCandidate(offerId, "古茗饮品券抽奖", "抽奖有机会获得免单券", today)

    @Test
    fun `known source only imports relevant recent RSS entries and checks details`() {
        val xml = """<rss><channel>
            <item><guid>coupon:$offerId</guid><title>古茗饮品券抽奖</title>
            <link>https://sheng.playai.ren/offers/$offerId</link><pubDate>Tue, 01 Dec 2026 05:00:01 GMT</pubDate>
            <description>抽饮品免单券</description></item>
            <item><guid>coupon:$offerId</guid><title>免费开发者礼包</title>
            <link>https://sheng.playai.ren/offers/$offerId</link><pubDate>Tue, 01 Dec 2026 05:00:01 GMT</pubDate>
            <description>软件会员</description></item></channel></rss>""".trimIndent()
        assertEquals(listOf(candidate.title), parseBenefitFeed(xml, today).map(BenefitCandidate::title))
        assertFalse(benefitAddressAllowed("https://sheng.ganfan.work@outside.example/offers/$offerId"))
        assertTrue(benefitAddressAllowed(candidate.sourceUrl))
        assertEquals(DealStatus.LEAD, readCommunityOffer(candidate, detail("active"), today)?.statusAt(today, LocalTime.NOON))
        assertEquals(DealKind.COUPON, readCommunityOffer(candidate, detail("active"), today)?.kind)
        assertEquals(DealStatus.SOLD_OUT, readCommunityOffer(candidate, detail("sold_out"), today)?.statusAt(today, LocalTime.NOON))
        assertNull(readCommunityOffer(candidate, detail("active").replace("2026-12-04", "2026-02-30"), today))
    }

    @Test
    fun `bank parser skips a prior term and credit card restrictions follow current slot`() {
        val raw = term("2026年11月1日（10：00）-2026年11月30日（17：00）", "200") +
            term("2026年12月1日（10：00）-2026年12月31日（17：00）", "2600")
        val item = readSpdbTeaOffers(raw, today).single()
        assertEquals(LocalTime.of(10, 0), item.schedule.dailyStartsAt)
        assertTrue(item.details.contains("2600"))
        assertEquals(DealStatus.UPCOMING, item.statusAt(today, LocalTime.NOON))
        val saturday = LocalDate.parse("2026-12-05")
        assertEquals(DealStatus.UPCOMING, item.statusAt(saturday, LocalTime.of(9, 59)))
        assertEquals(DealStatus.CLAIMABLE, item.statusAt(saturday, LocalTime.of(10, 0)))
        assertEquals(DealStatus.EXPIRED, item.statusAt(LocalDate.parse("2026-12-31"), LocalTime.of(17, 1)))
    }

    @Test
    fun `community data never replaces official condition or favorite identity`() {
        val lead = checkNotNull(readCommunityOffer(candidate, detail("active"), today))
        val local = lead.copy(id = "original-favorite-id", evidence = DealEvidence.OFFICIAL,
            status = DealStatus.CLAIMABLE, sourceUrl = spdbTeaUrl)
        assertEquals(listOf(local), mergeBenefitCatalog(listOf(local), listOf(lead)))
        assertEquals(listOf(lead), mergeBenefitCatalog(emptyList(), listOf(lead)))
        assertEquals(listOf(local), mergeBenefitCatalog(listOf(local), emptyList()))
        val editorial = lead.copy(id = "editorial-id", sourceUrl = "https://example.com/article", eligibility = "门槛已人工核对")
        assertEquals(listOf(editorial), mergeBenefitCatalog(listOf(editorial), listOf(lead)))
        val newerReading = lead.copy(checkedOn = today.plusDays(1))
        assertEquals(listOf(lead), mergeBenefitCatalog(listOf(lead), listOf(newerReading)))
        assertEquals(DealStatus.PERSONAL, local.copy(evidence = DealEvidence.PERSONAL).statusAt(today.plusDays(90), LocalTime.NOON))
    }

    private fun detail(status: String) = """
        <h1>古茗饮品券抽奖</h1><span class="cp-issuer">古茗</span>
        <span data-status="$status">${if (status == "sold_out") "已领完" else "进行中"}</span>
        <div class="cp-reward"><h3>抽奖有机会获得古茗饮品免单券。</h3><p><b>领取／报名渠道：</b>微信</p></div>
        <ul class="cp-steps"><li><p>打开古茗小程序查询活动。</p></li></ul>
        <dl><dt>活动期间</dt><dd>2026-12-01 至 2026-12-04</dd></dl>
    """.trimIndent()

    private fun term(period: String, quota: String) = """
        <strong>一、活动时间</strong>$period
        <p>浦发银行个人信用卡主卡；浦大喜奔；每月累计限购买1次。</p>
        <table><tr><td>10:00场</td><td>瑞幸咖啡</td><td>周六1元购：活动期间每周六1元购瑞幸咖啡饮品兑换券</td><td>$quota/活动日</td></tr></table>
    """.trimIndent()
}
