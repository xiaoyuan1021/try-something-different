package com.trysomethingdifferent.app.deals

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.net.ssl.HttpsURLConnection

internal val chinaBenefitZone: ZoneId = ZoneId.of("Asia/Shanghai")

internal fun approvedBenefitSource(category: DealCategory, value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    if (uri.scheme != "https" || uri.userInfo != null || uri.port != -1 || uri.query != null || uri.fragment != null) return false
    val path = uri.path ?: return false
    return when (category) {
        DealCategory.BRAND_OFFICIAL -> when (uri.host) {
            "apps.apple.com" -> path.startsWith("/cn/app/") && path.endsWith("/id587238847")
            "m8.dominos.com.cn" -> path == "/extraPage/appdown.html"
            "www.starbucks.com.cn", "www-static.chinacdn.starbucks.com.cn" -> path == "/help/msr/"
            "www.mcdonalds.com.cn" -> path == "/index/Services/membership-28/member-benefit"
            else -> false
        }
        DealCategory.AI_OFFICIAL -> when (uri.host) {
            "cloud.tencent.com" -> path.startsWith("/document/product/1823/")
            "cloud.baidu.com" -> path == "/product/codingplan.html"
            "help.aliyun.com" -> path == "/zh/model-studio/new-free-quota"
            else -> false
        }
        DealCategory.BANK_DISCOUNT -> uri.host == "www.psbc.com" && path.startsWith("/cn/grfw/yxk/jjkyhhd/")
    }
}

internal fun Deal.showInPublicCatalog(): Boolean {
    val category = category ?: return false
    val source = sourceUrl ?: return false
    if (id.isBlank() || id.startsWith("personal:") || evidence != DealEvidence.OFFICIAL || kind == DealKind.OTHER ||
        !approvedBenefitSource(category, source) || checkedOn == null ||
        listOf(brand, title, benefit, eligibility, claimChannel, sourceLabel).any(String::isBlank) ||
        steps.isEmpty() || steps.any(String::isBlank) || sourceChecks.isEmpty() || sourceChecks.any(String::isBlank)
    ) return false
    if (schedule.weekDays.any { it !in 1..7 }) return false
    if (schedule.rhythm == DealRhythm.WEEKLY && schedule.weekDays.isEmpty()) return false
    if (schedule.rhythm == DealRhythm.DATE_RANGE) {
        val end = schedule.end ?: return false
        if (schedule.start?.isAfter(end) == true) return false
    }
    return when (category) {
        DealCategory.BRAND_OFFICIAL -> kind in setOf(DealKind.FREE_DRINK, DealKind.BUY_ONE_GET_ONE, DealKind.COUPON, DealKind.DISCOUNT, DealKind.DRAW)
        DealCategory.AI_OFFICIAL -> kind == DealKind.DISCOUNT ||
            (kind == DealKind.TRIAL && (schedule.end != null || trialDays?.let { it in 1..365 } == true))
        DealCategory.BANK_DISCOUNT -> debitCardEligible && kind == DealKind.PAYMENT_DISCOUNT && schedule.end != null
    }
}

internal fun selectPublicDeals(
    deals: List<Deal>,
    category: DealCategory?,
    query: String,
    saved: Set<String>?,
    date: LocalDate,
    time: LocalTime,
): List<Deal> {
    val terms = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    return deals.asSequence().filter(Deal::showInPublicCatalog)
        .filter { (category == null || it.category == category) && (saved == null || it.id in saved) && terms.all(it::matches) }
        .filter { it.statusAt(date, time) in setOf(DealStatus.CLAIMABLE, DealStatus.UPCOMING) }
        .sortedWith(compareBy({ it.statusAt(date, time).ordinal }, { it.schedule.end ?: LocalDate.MAX }))
        .toList()
}

internal data class BenefitCheck(val revision: String, val checkedOn: LocalDate, val confirmed: Boolean)

private fun Deal.sourceRevision(): String = (listOf(category?.name.orEmpty(), sourceUrl.orEmpty()) + sourceChecks).joinToString("\n")

internal fun Deal.applyBenefitCheck(check: BenefitCheck?): Deal {
    if (check == null || check.revision != sourceRevision() || checkedOn?.isAfter(check.checkedOn) == true) return this
    return if (check.confirmed) copy(checkedOn = check.checkedOn, sourceUnconfirmed = false)
    else copy(sourceUnconfirmed = true)
}

private val nonContent = Regex("<(script|style)\\b[^>]*>.*?</\\1\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val htmlTag = Regex("<[^>]+>")
private val htmlEntity = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|nbsp|amp|lt|gt|quot|apos);")
private val invisible = Regex("[\\s\\p{Z}\\u200B\\uFEFF]+")
private val cancellation = listOf("本活动已提前结束", "本活动已终止", "本活动已取消", "本活动已停止")

private fun normalizedDocument(html: String): String = html.replace(nonContent, " ").replace(htmlTag, " ")
    .replace(htmlEntity) { match ->
        val entity = match.groupValues[1]
        when (entity) {
            "nbsp" -> " "
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            else -> (if (entity.startsWith("#x")) entity.drop(2).toIntOrNull(16) else entity.drop(1).toIntOrNull())
                ?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }.orEmpty()
        }
    }.replace(invisible, "")

internal fun verifyBenefitSource(deal: Deal, html: String, today: LocalDate): BenefitCheck? {
    if (!deal.showInPublicCatalog()) return null
    val content = normalizedDocument(html)
    // Treat a blank client-rendered response or website challenge like a network failure.
    if (content.length < 40 || listOf("访问过于频繁", "请完成安全验证", "Access Denied", "Just a moment").any {
            content.contains(it.replace(invisible, ""), ignoreCase = true)
        }) return null
    val confirmed = deal.sourceChecks.all { content.contains(it.replace(invisible, ""), ignoreCase = true) } &&
        cancellation.none(content::contains)
    return BenefitCheck(deal.sourceRevision(), today, confirmed)
}

internal fun fetchBenefitDocument(category: DealCategory, url: String): String {
    if (!approvedBenefitSource(category, url)) throw IOException("未配置的优惠来源")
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
                if (output.size() + bytes > 2_000_000) throw IOException("优惠来源超出读取范围")
                output.write(buffer, 0, bytes)
            }
            output.toString(Charsets.UTF_8.name())
        }
    } finally {
        connection.disconnect()
    }
}
