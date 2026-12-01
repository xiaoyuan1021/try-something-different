package com.trysomethingdifferent.app.deals

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.net.ssl.HttpsURLConnection

private const val communityOrigin = "https://sheng.ganfan.work"
internal const val spdbTeaUrl = "https://www.spdbccc.com.cn/zh/wap/channel/app/2026/cy/tk1.html"
internal val benefitFeeds = listOf(
    "$communityOrigin/feed/category/lifestyle.xml",
    "$communityOrigin/feed/category/bank_payment.xml",
)
internal val chinaBenefitZone: ZoneId = ZoneId.of("Asia/Shanghai")
private val offerPattern = Regex("offer-[a-f0-9]{20}")
private val drinks = Regex("奶茶|茶饮|饮品|咖啡|果茶|星巴克|喜茶|古茗|蜜雪|茶百道|瑞幸|霸王茶姬|沪上阿姨|奈雪|爷爷不泡茶|甜啦啦|库迪|一点点|CoCo|益禾堂|茶颜悦色|乐乐茶", RegexOption.IGNORE_CASE)
private val discounts = Regex("免单|0元|免费|买[一1]送[一1]|第二[杯件].{0,8}(半价|1元)|代金券|兑换券|饮品券|咖啡券|[0-9]+元购|满.{1,7}减|立减")
private val blockedScope = Regex("香港|澳门|台湾|海外|日本|韩国|美国|酒店|机票|租车|门票|编程|开发者|软件会员|返现")
private val htmlTags = Regex("<[^>]*>")
private val whitespace = Regex("[\\s\\u00a0\\u200b]+")
private val digits = Regex("&#(x[0-9a-fA-F]+|[0-9]+);")
private val lines = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)

private fun plain(value: String): String = htmlTags.replace(value.replace("<![CDATA[", "").replace("]]>", ""), " ")
    .replace("&quot;", "\"").replace("&apos;", "'").replace("&nbsp;", " ")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    .let { text -> digits.replace(text) { match ->
        val code = match.groupValues[1]
        val point = if (code.startsWith("x")) code.drop(1).toIntOrNull(16) else code.toIntOrNull()
        if (point != null && Character.isValidCodePoint(point)) String(Character.toChars(point)) else " "
    } }.replace(whitespace, " ").trim()

private fun String.valueOf(tag: String): String = Regex("<$tag\\b[^>]*>(.*?)</$tag>", lines)
    .find(this)?.groupValues?.get(1)?.let(::plain).orEmpty()

internal data class BenefitCandidate(val id: String, val title: String, val description: String, val reportedOn: LocalDate) {
    val sourceUrl: String get() = "$communityOrigin/offers/$id"
}

internal fun parseBenefitFeed(xml: String, today: LocalDate): List<BenefitCandidate> {
    if (!xml.contains("<rss") || !xml.contains("</rss>") || !xml.contains("<channel>")) throw IOException("优惠订阅格式已变更")
    return Regex("<item>(.*?)</item>", lines).findAll(xml).mapNotNull { entry ->
        val body = entry.groupValues[1]
        val id = body.valueOf("guid").removePrefix("coupon:")
        val link = body.valueOf("link")
        val source = runCatching { URI(link) }.getOrNull() ?: return@mapNotNull null
        if (!offerPattern.matches(id) || source.scheme != "https" || source.userInfo != null || source.port != -1 ||
            source.host !in setOf("sheng.ganfan.work", "sheng.playai.ren") || source.path != "/offers/$id") return@mapNotNull null
        val title = body.valueOf("title")
        val summary = body.valueOf("description")
        if (title.isBlank() || !drinks.containsMatchIn(title) || !discounts.containsMatchIn("$title $summary") || blockedScope.containsMatchIn(title)) return@mapNotNull null
        val published = runCatching { ZonedDateTime.parse(body.valueOf("pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME)
            .withZoneSameInstant(chinaBenefitZone).toLocalDate() }.getOrNull() ?: return@mapNotNull null
        if (ChronoUnit.DAYS.between(published, today) !in 0..30) return@mapNotNull null
        BenefitCandidate(id, title, summary, published)
    }.distinctBy { it.id }.take(8).toList()
}

private val exactDateRange = Regex("(\\d{4}-\\d{2}-\\d{2})\\s*(?:至|到|[—–~～])\\s*(\\d{4}-\\d{2}-\\d{2})")
private val expiredSource = Regex("<span\\b[^>]*data-status=\"(?:ended|expired)\"[^>]*>", lines)
private val soldOutSource = Regex("<span\\b[^>]*data-status=\"sold[_-]out\"[^>]*>\\s*(?:已领完|已抢完|已售罄)", lines)

internal fun readCommunityOffer(candidate: BenefitCandidate, html: String, today: LocalDate): Deal? {
    if (html.valueOf("h1") != candidate.title) return null
    val brand = Regex("<span class=\"cp-issuer\">(.*?)</span>", lines).find(html)?.groupValues?.get(1)?.let(::plain)
        ?.takeIf { it.isNotBlank() && it.length <= 28 } ?: return null
    val facts = Regex("<dt>([^<]+)</dt>\\s*<dd>(.*?)</dd>", lines).findAll(html)
        .associate { plain(it.groupValues[1]) to plain(it.groupValues[2]) }
    val time = facts["领取时间"] ?: facts["活动期间"] ?: return null
    val range = exactDateRange.find(time) ?: return null
    val start = dateOrNull(range.groupValues[1]) ?: return null
    val end = dateOrNull(range.groupValues[2]) ?: return null
    if (end < start || end < today.minusDays(7) || start > today.plusDays(30)) return null
    val reward = Regex("<div class=\"cp-reward\">(.*?)</div>", lines).findAll(html)
        .map { it.groupValues[1] }
        .firstOrNull { part -> part.valueOf("h3").let { drinks.containsMatchIn(it) && discounts.containsMatchIn(it) } }
        ?: return null
    val description = reward.valueOf("h3").take(160).takeIf(String::isNotBlank) ?: return null
    val channel = Regex("<p><b>领取／报名渠道：</b>(.*?)</p>", lines).find(reward)?.groupValues?.get(1)?.let(::plain)
        ?.takeIf(String::isNotBlank) ?: return null
    val reviewedSteps = Regex("<ul class=\"cp-steps\">(.*?)</ul>", lines).find(html)?.groupValues?.get(1).orEmpty()
    val steps = Regex("<p[^>]*>(.*?)</p>", lines).findAll(reviewedSteps).map { plain(it.groupValues[1]) }
        .filter { it.length in 6..180 && !it.contains("mp://") }.take(3).toList()
    val restriction = Regex("<p>(?!<b>)(.*?)</p>", lines).find(reward)?.groupValues?.get(1)?.let(::plain).orEmpty()
    val terms = listOf(restriction, facts["活动整体安排"].orEmpty()).filter(String::isNotBlank).joinToString("；")
    val kind = when {
        Regex("抽奖|有机会|随机").containsMatchIn("${candidate.title} $description") -> DealKind.COUPON
        Regex("免单|0元|免费").containsMatchIn(description) -> DealKind.FREE_DRINK
        Regex("买[一1]送[一1]").containsMatchIn(description) -> DealKind.BUY_ONE_GET_ONE
        else -> DealKind.COUPON
    }
    val status = when {
        expiredSource.containsMatchIn(html) -> DealStatus.EXPIRED
        soldOutSource.containsMatchIn(html) -> DealStatus.SOLD_OUT
        else -> DealStatus.LEAD
    }
    val campaign = when (candidate.id) {
        "offer-f2bed2879220cc7f20bc" -> "luckin-doubao-onboarding"
        "offer-d9e7ce5b347005930d6a" -> "guming-dec-drink-draw"
        else -> null
    }
    return Deal(
        id = "rss-${candidate.id}", brand = brand, title = candidate.title.take(80), details = "",
        schedule = DealSchedule(DealRhythm.DATE_RANGE, start = start, end = end), evidence = DealEvidence.REFERENCE,
        sourceUrl = candidate.sourceUrl, checkedOn = candidate.reportedOn, benefit = description,
        eligibility = terms.take(200).ifBlank { "按活动页要求的账号、商品和门店范围核对，名额与库存未独立确认。" },
        steps = steps.ifEmpty { listOf("从来源查看活动路径，在${channel}的官方活动页核对并参与。") },
        kind = kind, status = status, sourceLabel = "省省吧公开订阅", claimChannel = channel,
        scope = facts["适用地区"].orEmpty(), collector = "community", campaignKey = campaign,
    )
}

private val spdbPeriod = Regex("(\\d{4})年(\\d{1,2})月(\\d{1,2})日[（(](\\d{1,2})[:：](\\d{2})[）)]\\s*[-—–至]\\s*(\\d{4})年(\\d{1,2})月(\\d{1,2})日[（(](\\d{1,2})[:：](\\d{2})[）)]")
private val spdbSaturday = Regex("周六1元购[:：]\\s*活动期间每周六1元购(.+)")
private val spdbDaily = Regex("(?:半价天天有|天天1元购|天天9块9)[:：]\\s*活动期间(?:每)?周一至周日(\\d+(?:\\.\\d{1,2})?)元购(.+)")
private val spdbQuota = Regex("([0-9]+)\\s*/\\s*活动日")
private val brands = setOf("瑞幸咖啡", "蜜雪冰城", "茶百道", "喜茶", "霸王茶姬", "古茗", "奈雪的茶", "星巴克", "皮爷咖啡")

internal fun readSpdbTeaOffers(html: String, today: LocalDate): List<Deal> {
    val sections = html.split("一、活动时间").drop(1)
    if (sections.isEmpty()) throw IOException("浦发茶咖活动版式已变更")
    val offers = sections.flatMap { section ->
        val rules = plain(section)
        val matched = spdbPeriod.find(rules) ?: return@flatMap emptyList()
        val p = matched.groupValues.drop(1).map(String::toInt)
        val start = runCatching { LocalDate.of(p[0], p[1], p[2]) }.getOrNull() ?: return@flatMap emptyList()
        val end = runCatching { LocalDate.of(p[5], p[6], p[7]) }.getOrNull() ?: return@flatMap emptyList()
        val last = runCatching { LocalTime.of(p[8], p[9]) }.getOrNull() ?: return@flatMap emptyList()
        if (today !in start..end && (today > end || start > today.plusDays(14))) return@flatMap emptyList()
        if (!rules.contains("浦发银行个人信用卡主卡") || !rules.contains("浦大喜奔") || !rules.contains("每月累计限购买1次")) return@flatMap emptyList()
        Regex("<table\\b[^>]*>(.*?)</table>", lines).findAll(section).flatMap { table ->
            var slot = ""
            Regex("<tr\\b[^>]*>(.*?)</tr>", lines).findAll(table.groupValues[1]).mapNotNull { row ->
                val columns = Regex("<td\\b[^>]*>(.*?)</td>", lines).findAll(row.groupValues[1]).map { plain(it.groupValues[1]) }.toList()
                if (columns.size == 4) slot = columns.first()
                if (columns.size !in 3..4 || "美运" in slot) return@mapNotNull null
                val (brand, offer, quotaText) = columns.takeLast(3)
                if (brand !in brands) return@mapNotNull null
                val quota = spdbQuota.matchEntire(quotaText)?.groupValues?.get(1) ?: return@mapNotNull null
                val saturday = spdbSaturday.matchEntire(offer)
                val daily = spdbDaily.matchEntire(offer)
                if (saturday == null && daily == null) return@mapNotNull null
                val slotTime = Regex("(?:10:00|10:30|11:00)").find(slot)?.value?.let(::timeOrNull) ?: return@mapNotNull null
                val cost = if (saturday != null) "1" else checkNotNull(daily).groupValues[1]
                val product = (saturday?.groupValues?.get(1) ?: checkNotNull(daily).groupValues[2]).trim()
                val saturdayOffer = saturday != null
                val period = "${start.year}-${start.monthValue.toString().padStart(2, '0')}"
                val key = "spdb-$period-$brand-${if (saturdayOffer) "sat" else "daily"}"
                val eligibility = when {
                    saturdayOffer && slotTime.hour == 11 -> "浦发个人信用卡主卡，且超6会员 S3 或卓信 V+ V3 及以上；该场次每月限购 1 次。"
                    saturdayOffer -> "浦发个人信用卡主卡。周六 10:00 与 10:30 场合计每月限购 1 次；指定浦发信用卡支付。"
                    else -> "浦发个人信用卡主卡，指定卡支付；每日优惠合计每月最多购买 2 次，单品每月最多 1 份。"
                }
                Deal(
                    id = key, brand = brand, title = "${cost}元购$product", details = "每场公开名额 $quota 份，先到先得。",
                    schedule = DealSchedule(DealRhythm.DATE_RANGE, weekDays = if (saturdayOffer) setOf(6) else emptySet(),
                        start = start, end = end, dailyStartsAt = slotTime, lastDayEndsAt = last),
                    evidence = DealEvidence.OFFICIAL, sourceUrl = spdbTeaUrl, checkedOn = today,
                    benefit = "付 $cost 元购 $product", eligibility = eligibility,
                    steps = listOf("打开浦大喜奔 App，在 66 生活搜索「茶咖」。", "到对应场次选择商品，用符合条件的浦发卡付款。", "在领券页查看核销期限及指定门店。"),
                    kind = DealKind.COUPON, status = DealStatus.CLAIMABLE, scope = "中国内地指定可核销门店",
                    sourceLabel = "浦发信用卡官方活动细则", claimChannel = "浦大喜奔 App → 66 生活", collector = "spdb-tea", campaignKey = key,
                )
            }
        }.toList()
    }.distinctBy { it.id }
    if (offers.isEmpty() && !sections.any { spdbPeriod.containsMatchIn(plain(it)) }) throw IOException("没有读到有效期间")
    return offers
}

internal fun Deal.showInPublicCatalog(): Boolean = kind != DealKind.OTHER && sourceUrl != null && benefit.isNotBlank()

internal fun mergeBenefitCatalog(bundled: List<Deal>, remote: List<Deal>): List<Deal> {
    val byCampaign = linkedMapOf<String, Deal>()
    (bundled + remote).filter(Deal::showInPublicCatalog).forEach { deal ->
        val key = deal.campaignKey ?: deal.id
        val previous = byCampaign[key]
        if (previous == null) byCampaign[key] = deal
        else if ((deal.evidence == DealEvidence.OFFICIAL && previous.evidence != DealEvidence.OFFICIAL) ||
            (deal.evidence == previous.evidence && previous.sourceUrl == deal.sourceUrl)
        ) {
            val unchanged = deal.copy(id = previous.id, checkedOn = previous.checkedOn) == previous
            byCampaign[key] = if (unchanged) previous else deal.copy(id = previous.id)
        }
    }
    return byCampaign.values.toList()
}

internal fun benefitAddressAllowed(url: String): Boolean = url == spdbTeaUrl || url in benefitFeeds ||
    (url.startsWith("$communityOrigin/offers/") && offerPattern.matches(url.substringAfterLast('/')) &&
        url == "$communityOrigin/offers/${url.substringAfterLast('/')}" )

internal fun fetchBenefitDocument(url: String): String {
    if (!benefitAddressAllowed(url)) throw IOException("未配置的优惠来源")
    val connection = URI(url).toURL().openConnection() as HttpsURLConnection
    return try {
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "TrySomethingDifferent/benefits")
        if (connection.responseCode != HttpsURLConnection.HTTP_OK) throw IOException("优惠来源暂时不可达")
        connection.inputStream.use { stream ->
            val buffer = ByteArray(8_192)
            val output = ByteArrayOutputStream()
            while (true) {
                val bytes = stream.read(buffer)
                if (bytes < 0) break
                if (output.size() + bytes > 1_500_000) throw IOException("优惠来源超出读取范围")
                output.write(buffer, 0, bytes)
            }
            output.toString(Charsets.UTF_8.name())
        }
    } finally {
        connection.disconnect()
    }
}
