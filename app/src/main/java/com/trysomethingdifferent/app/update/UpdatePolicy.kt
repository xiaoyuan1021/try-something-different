package com.trysomethingdifferent.app.update

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URLDecoder
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

internal const val RELEASES_API =
    "https://api.github.com/repos/xiaoyuan1021/try-something-different/releases/latest"
internal const val FALLBACK_RELEASE_MANIFEST =
    "https://github.com/xiaoyuan1021/try-something-different/releases/latest/download/update.json"
internal const val PUBLIC_RELEASE_MIRROR = "https://gh-proxy.org"
internal const val SIGNED_RELEASE_MANIFEST =
    "https://github.com/xiaoyuan1021/try-something-different/releases/latest/download/update.signed.json"
internal const val RELEASE_METADATA_LIMIT = 1024 * 1024
internal const val MAX_APK_BYTES = 256L * 1024 * 1024
private const val DOWNLOAD_PATH = "/xiaoyuan1021/try-something-different/releases/download"
private const val RELEASE_REPOSITORY_ID = 1478008868
private const val MIRROR_GITHUB_PATH = "/https://github.com"
private val mirrorHost = URI(PUBLIC_RELEASE_MIRROR).host
private val mirrorReleaseAssetPath = Regex(
    "/https://release-assets\\.githubusercontent\\.com/github-production-release-asset/$RELEASE_REPOSITORY_ID/" +
        "[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}",
)
private val releaseQueryName = Regex("[a-zA-Z][a-zA-Z0-9-]{0,63}")
private val releaseTag = Regex("v?(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})")
private val sha256 = Regex("sha256:([0-9a-fA-F]{64})")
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
)

internal open class UpdateFailure(message: String) : IOException(message)

internal class IncompleteUpdateDownload : UpdateFailure("APK 下载不完整，请重试。")

internal class ApkDigestMismatch : UpdateFailure("APK 的 SHA-256 校验未通过。")

internal enum class UpdateLine { AUTOMATIC, MIRROR, GITHUB }

internal enum class DownloadSource { MIRROR, GITHUB, CACHE }

internal data class ReleaseCheck(val update: AppUpdate?, val source: DownloadSource)

internal fun checkReleaseSources(
    line: UpdateLine,
    mirror: () -> AppUpdate?,
    github: () -> AppUpdate?,
): ReleaseCheck {
    if (line == UpdateLine.MIRROR) return ReleaseCheck(mirror(), DownloadSource.MIRROR)
    if (line == UpdateLine.GITHUB) return ReleaseCheck(github(), DownloadSource.GITHUB)

    val mirrored = try {
        ReleaseCheck(mirror(), DownloadSource.MIRROR)
    } catch (_: IOException) {
        null
    }
    if (mirrored?.update != null) return mirrored

    return try {
        ReleaseCheck(github(), DownloadSource.GITHUB)
    } catch (failure: IOException) {
        mirrored ?: throw failure
    }
}

internal fun releaseApiFailure(status: Int): IOException {
    val message = "检查发布版本失败（HTTP $status）。"
    return if (status == 403 || status == 429 || status in 500..599) {
        IOException(message)
    } else {
        UpdateFailure(message)
    }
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

internal fun selectUpdate(metadata: ReleaseMetadata, installedName: String): AppUpdate? {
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
    return AppUpdate(metadata.tag, version, metadata.notes.trim().take(1800), uri, digest, asset.size)
}

internal fun isReleaseDownload(uri: URI): Boolean = isHttpsHost(uri, releaseHosts)

internal fun isProjectReleaseRedirect(uri: URI): Boolean = isReleaseDownload(uri) &&
    (!uri.host.equals("github.com", ignoreCase = true) ||
        (uri.rawPath.startsWith("/xiaoyuan1021/try-something-different/releases/") && uri.normalize() == uri &&
            uri.rawPath == uri.path && uri.rawQuery == null))

internal fun isMirrorReleaseEndpoint(uri: URI): Boolean {
    if (!isHttpsHost(uri, setOf(mirrorHost)) || uri.rawQuery != null || !uri.rawPath.startsWith(MIRROR_GITHUB_PATH)) return false
    if (uri == mirrorManifestUrl()) return true
    val path = uri.rawPath.removePrefix(MIRROR_GITHUB_PATH)
    val tag = path.substringBeforeLast('/').substringAfterLast('/')
    return isProjectApkPath(path, tag)
}

internal fun isMirrorReleaseRedirect(start: URI, target: URI): Boolean =
    isMirrorReleaseEndpoint(start) && isHttpsHost(target, setOf(mirrorHost)) &&
        mirrorReleaseAssetPath.matches(target.rawPath) && hasSafeReleaseQuery(target.rawQuery)

private fun hasSafeReleaseQuery(query: String?): Boolean {
    if (query == null || query.length !in 1..8192) return false
    val names = mutableSetOf<String>()
    return query.split('&').all { pair ->
        val name = pair.substringBefore('=')
        val value = URLDecoder.decode(pair.substringAfter('=', ""), Charsets.UTF_8.name())
        releaseQueryName.matches(name) && names.add(name) && value.isNotBlank() &&
            value.all { it in ' '..'~' && it !in "&#?%\\" } && "://" !in value
    }
}

internal fun mirrorAssetUrl(update: AppUpdate): URI {
    val uri = update.downloadUrl
    if (!isHttpsHost(uri, setOf("github.com")) || uri.rawQuery != null || !isProjectApkPath(uri.rawPath, update.tag)
    ) throw UpdateFailure("加速线路只接受本项目的正式安装包地址。")
    return mirrorUrl(uri)
}

private fun isProjectApkPath(path: String, tag: String): Boolean = Version.parse(tag) != null &&
    (path == "$DOWNLOAD_PATH/$tag/TrySomethingDifferent-$tag.apk" ||
        path == "$DOWNLOAD_PATH/$tag/TrySomethingDifferent-$tag-debug.apk")

internal fun mirrorManifestUrl(): URI = mirrorUrl(URI(SIGNED_RELEASE_MANIFEST))

private fun mirrorUrl(official: URI): URI = URI("$PUBLIC_RELEASE_MIRROR/${official.toASCIIString()}")

internal fun verifySignedReleasePayload(payload: String, signature: String, publicKey: PublicKey): ByteArray {
    val decoder = Base64.getDecoder()
    try {
        val body = decoder.decode(payload)
        val proof = decoder.decode(signature)
        if (body.isEmpty() || body.size > RELEASE_METADATA_LIMIT || proof.isEmpty()) {
            throw UpdateFailure("加速线路发布清单大小无效。")
        }
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(publicKey)
        verifier.update(body)
        if (!verifier.verify(proof)) throw UpdateFailure("加速线路发布清单签名未通过。")
        return body
    } catch (_: IllegalArgumentException) {
        throw UpdateFailure("加速线路发布清单编码无效。")
    } catch (_: GeneralSecurityException) {
        throw UpdateFailure("加速线路发布清单签名未通过。")
    }
}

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
    onBytes: (Long) -> Unit = {},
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
        try {
            output?.write(buffer, 0, read)
        } catch (_: IOException) {
            throw DownloadStorageFailure()
        }
        onBytes(size)
    }
    if (size != expectedSize) throw IncompleteUpdateDownload()
    val expected = expectedDigest.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    if (!MessageDigest.isEqual(digest.digest(), expected)) throw ApkDigestMismatch()
}

internal data class ApkIdentity(val packageName: String, val versionCode: Long, val signers: Set<String>)

internal fun verifyApkIdentity(installed: ApkIdentity, candidate: ApkIdentity) {
    if (candidate.packageName != installed.packageName) throw UpdateFailure("APK 的应用包名有误。")
    if (candidate.versionCode <= installed.versionCode) throw UpdateFailure("APK 的版本必须高于已安装版本。")
    if (candidate.signers.isEmpty() || candidate.signers != installed.signers) {
        throw UpdateFailure("APK 签名与当前安装版本不同。")
    }
}
