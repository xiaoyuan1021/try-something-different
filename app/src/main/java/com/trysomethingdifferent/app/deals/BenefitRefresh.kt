package com.trysomethingdifferent.app.deals

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.time.LocalDate
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal data class BenefitProbe(
    val url: String,
    val markers: List<String>,
    val release: Boolean,
) {
    val key: String get() = listOf(url, release.toString(), markers.joinToString("\n")).joinToString("\n")

    fun allowed(): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (uri.scheme != "https" || uri.port != -1 || uri.userInfo != null || uri.query != null || uri.fragment != null) return false
        return when (uri.host) {
            "api.github.com" -> if (release) markers.isEmpty() && releasePath.matches(uri.path)
                else markers.isNotEmpty() && contentsPath.matches(uri.path)
            "education.github.com" -> !release && markers.isNotEmpty() && uri.path == "/pack"
            else -> false
        }
    }

    fun confirms(text: String): Boolean = !release && markers.isNotEmpty() &&
        markers.all { text.contains(it, ignoreCase = true) }
}

internal data class BenefitVerification(val key: String, val checkedOn: LocalDate, val releaseTag: String? = null)

internal fun Deal.withVerification(verified: BenefitVerification?): Deal {
    if (verified == null || verified.key != probe?.key || checkedOn?.isAfter(verified.checkedOn) == true) return this
    return copy(checkedOn = verified.checkedOn, latestVersion = verified.releaseTag)
}

internal fun applyBenefitChecks(
    deals: List<Deal>,
    cached: Map<String, BenefitVerification>,
    verified: Map<String, BenefitVerification> = emptyMap(),
): List<Deal> = deals.map { it.withVerification(verified[it.id] ?: cached[it.id]) }

internal fun Deal.isDiscoverable(date: LocalDate, saved: Boolean): Boolean =
    saved || evidence == DealEvidence.PERSONAL || !schedule.expired(date)

private val releasePath = Regex("/repos/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases/latest")
private val contentsPath = Regex("/repos/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/contents/[A-Za-z0-9_./-]+")
private val safeReleaseTag = Regex("v?[0-9][A-Za-z0-9._+-]{0,38}")
private const val maxResponseBytes = 1_500_000

internal fun fetchBenefitDocument(probe: BenefitProbe): String {
    if (!probe.allowed()) throw IOException("Unsupported benefit source")
    val connection = URI(probe.url).toURL().openConnection() as HttpsURLConnection
    return try {
        connection.connectTimeout = 4_000
        connection.readTimeout = 4_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "TrySomethingDifferent/benefits")
        when {
            probe.release -> connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.url.host == "api.github.com" -> connection.setRequestProperty("Accept", "application/vnd.github.raw+json")
        }
        if (connection.responseCode != HttpsURLConnection.HTTP_OK) throw IOException("Benefit source unavailable")
        connection.inputStream.use { stream ->
            val buffer = ByteArray(8_192)
            val output = ByteArrayOutputStream()
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (output.size() + read > maxResponseBytes) throw IOException("Benefit source too large")
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    } finally {
        connection.disconnect()
    }
}

internal fun verifyBenefitDocument(probe: BenefitProbe, body: String, date: LocalDate): BenefitVerification? {
    if (!probe.allowed()) return null
    if (!probe.release) return BenefitVerification(probe.key, date).takeIf { probe.confirms(body) }
    val release = JSONObject(body)
    val tag = release.optString("tag_name")
    val apiRoot = probe.url.removeSuffix("/latest") + "/"
    if (!safeReleaseTag.matches(tag) || release.optBoolean("draft", true) || release.optBoolean("prerelease", true) ||
        !release.optString("url").startsWith(apiRoot)
    ) return null
    return BenefitVerification(probe.key, date, tag)
}
