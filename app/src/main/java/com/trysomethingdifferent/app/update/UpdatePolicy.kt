package com.trysomethingdifferent.app.update

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest

private const val API_HOST = "api.github.com"
private const val API_RELEASE_PATH = "/repos/xiaoyuan1021/try-something-different/releases"
internal const val RELEASES_API = "https://$API_HOST$API_RELEASE_PATH/latest"
internal const val GITHUB_RELEASE_PAGE = "https://github.com/xiaoyuan1021/try-something-different/releases/latest"
internal const val FALLBACK_RELEASE_MANIFEST = "$GITHUB_RELEASE_PAGE/download/update.json"
internal const val MAX_APK_BYTES = 256L * 1024 * 1024
private const val DOWNLOAD_PATH = "/xiaoyuan1021/try-something-different/releases/download"
private val releaseTag = Regex("v?(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})")
private val sha256 = Regex("sha256:([0-9a-fA-F]{64})")
private val assetPath = Regex("$API_RELEASE_PATH/assets/[1-9][0-9]{0,18}")
private val credentialFormat = Regex("[A-Za-z0-9._~-]{1,256}")
private val releaseHosts = setOf(
    "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com",
    "github-releases.githubusercontent.com",
)

internal data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version): Int = compareValuesBy(this, other, Version::major, Version::minor, Version::patch)

    companion object {
        fun parse(value: String): Version? {
            val match = releaseTag.matchEntire(value) ?: return null
            return Version(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }
    }
}

internal data class ReleaseAsset(
    val name: String,
    val url: String,
    val digest: String,
    val size: Long,
    val state: String,
    val id: Long? = null,
)

internal data class ReleaseMetadata(
    val tag: String,
    val notes: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<ReleaseAsset>,
)

internal data class AppUpdate(
    val tag: String,
    val version: Version,
    val notes: String,
    val downloadUrl: URI,
    val digest: String,
    val size: Long,
    val privateAssetId: Long? = null,
)

internal class UpdateFailure(message: String) : IOException(message)

internal class UpdateCredentialSession {
    @Volatile
    var credential: String? = null
        private set

    fun set(value: String): Boolean {
        val normalized = value.trim()
        if (!credentialFormat.matches(normalized)) return false
        credential = normalized
        return true
    }

    fun clear() {
        credential = null
    }
}

internal val updateCredentialSession = UpdateCredentialSession()

internal fun releaseApiFailure(status: Int): IOException {
    val message = if (status == 404) {
        "未找到公开正式版。私有仓库可配置访问凭证。"
    } else {
        "检查发布版本失败（HTTP $status）。"
    }
    return if (status == 403 || status == 429 || status in 500..599) {
        IOException(message)
    } else {
        UpdateFailure(message)
    }
}

internal fun privateReleaseFailure(status: Int): UpdateFailure = when (status) {
    401, 403, 404 -> UpdateFailure("无法访问私有发布。请确认 GitHub 访问凭证有效、已授权此仓库，且 Contents 权限为只读。")
    429 -> UpdateFailure("GitHub 请求过于频繁，请稍后重试。")
    else -> UpdateFailure("GitHub 私有更新请求失败（HTTP $status）。")
}

internal fun releaseMetadataWithFallback(
    primary: () -> ReleaseMetadata,
    fallback: () -> ReleaseMetadata,
): ReleaseMetadata = try {
    primary()
} catch (failure: IOException) {
    if (failure is UpdateFailure) throw failure
    fallback()
}

internal fun selectUpdate(metadata: ReleaseMetadata, installedName: String, authenticated: Boolean = false): AppUpdate? {
    if (metadata.draft || metadata.prerelease) return null
    val version = Version.parse(metadata.tag) ?: throw UpdateFailure("发布版本格式无法识别。")
    val installed = Version.parse(installedName) ?: throw UpdateFailure("当前版本格式无法识别。")
    if (version <= installed) return null

    val names = listOf("TrySomethingDifferent-${metadata.tag}.apk", "TrySomethingDifferent-${metadata.tag}-debug.apk")
    val asset = names.firstNotNullOfOrNull { name ->
        metadata.assets.singleOrNull { it.name == name && it.state == "uploaded" }
    } ?: throw UpdateFailure("新版尚未上传可安装的 APK。")
    val digest = sha256.matchEntire(asset.digest)?.groupValues?.get(1)?.lowercase()
        ?: throw UpdateFailure("新版 APK 缺少 SHA-256 校验值。")
    if (asset.size !in 1..MAX_APK_BYTES) throw UpdateFailure("新版 APK 大小异常。")
    val uri = parseUri(asset.url)
    if (!isHttpsHost(uri, setOf("github.com")) || uri.rawQuery != null ||
        uri.rawPath != "$DOWNLOAD_PATH/${metadata.tag}/${asset.name}"
    ) throw UpdateFailure("新版 APK 下载地址不属于项目发布页。")
    val privateAssetId = if (authenticated) {
        asset.id?.takeIf { it > 0 } ?: throw UpdateFailure("私有发布缺少安装包的资源编号。")
    } else {
        null
    }
    return AppUpdate(metadata.tag, version, metadata.notes.trim().take(1800), uri, digest, asset.size, privateAssetId)
}

internal fun isReleaseDownload(uri: URI): Boolean = isHttpsHost(uri, releaseHosts)

internal fun privateAssetUri(id: Long): URI {
    require(id > 0)
    return URI("https://$API_HOST$API_RELEASE_PATH/assets/$id")
}

internal fun updateDownloadUri(update: AppUpdate, hasCredential: Boolean): URI {
    val id = update.privateAssetId ?: return update.downloadUrl
    if (!hasCredential) throw UpdateFailure("本次访问凭证已清除，请配置后重新检查更新。")
    return privateAssetUri(id)
}

internal fun isPrivateAssetUri(uri: URI): Boolean = isGitHubApi(uri) && assetPath.matches(uri.rawPath)

internal fun updateAuthorization(uri: URI, credential: String?, initialRequest: Boolean): String? {
    if (!initialRequest || credential == null || !isGitHubApi(uri)) return null
    if (uri.rawPath != "$API_RELEASE_PATH/latest" && !isPrivateAssetUri(uri)) return null
    return "Bearer $credential"
}

private fun isGitHubApi(uri: URI): Boolean = isHttpsHost(uri, setOf(API_HOST)) && uri.rawQuery == null

private fun isHttpsHost(uri: URI, hosts: Set<String>): Boolean =
    uri.scheme.equals("https", ignoreCase = true) && uri.host?.lowercase() in hosts &&
        uri.port in setOf(-1, 443) && uri.userInfo == null && uri.fragment == null

internal fun parseUri(value: String): URI = try {
    URI(value)
} catch (_: IllegalArgumentException) {
    throw UpdateFailure("发布地址无效。")
} catch (_: java.net.URISyntaxException) {
    throw UpdateFailure("发布地址无效。")
}

internal fun verifyBytes(
    input: InputStream,
    output: OutputStream?,
    expectedSize: Long,
    expectedDigest: String,
    checkCancelled: () -> Unit = {},
) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var size = 0L
    while (true) {
        checkCancelled()
        val read = input.read(buffer)
        if (read == -1) break
        size += read
        if (size > expectedSize) throw UpdateFailure("APK 下载大小异常。")
        digest.update(buffer, 0, read)
        output?.write(buffer, 0, read)
    }
    if (size != expectedSize) throw UpdateFailure("APK 下载不完整，请重试。")
    val expected = expectedDigest.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    if (!MessageDigest.isEqual(digest.digest(), expected)) throw UpdateFailure("APK 的 SHA-256 校验未通过。")
}

internal data class ApkIdentity(val packageName: String, val versionCode: Long, val signers: Set<String>)

internal fun verifyApkIdentity(installed: ApkIdentity, candidate: ApkIdentity) {
    if (candidate.packageName != installed.packageName) throw UpdateFailure("APK 的应用包名有误。")
    if (candidate.versionCode <= installed.versionCode) throw UpdateFailure("APK 的版本必须高于已安装版本。")
    if (candidate.signers.isEmpty() || candidate.signers != installed.signers) {
        throw UpdateFailure("APK 签名与当前安装版本不同。")
    }
}
