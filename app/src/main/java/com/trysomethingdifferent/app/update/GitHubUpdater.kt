package com.trysomethingdifferent.app.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.GeneralSecurityException
import java.security.cert.CertificateFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

private const val USER_AGENT = "TrySomethingDifferent-Android-Updater"
private const val SIGNED_MANIFEST_LIMIT = 2 * RELEASE_METADATA_LIMIT
private val redirectCodes = setOf(301, 302, 303, 307, 308)

internal class GitHubUpdater(private val context: Context) {
    @Suppress("DEPRECATION")
    val installedName: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    suspend fun check(line: UpdateLine): ReleaseCheck = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        val checkCancelled = { scope.ensureActive() }
        checkReleaseSources(
            line = line,
            mirror = { selectUpdate(readSignedMirrorRelease(checkCancelled), installedName) },
            github = {
                val metadata = releaseMetadataWithFallback(
                    primary = { readApiRelease(checkCancelled) },
                    fallback = {
                        readAsset(URI(FALLBACK_RELEASE_MANIFEST), "备用发布信息", DownloadSource.GITHUB, checkCancelled) {
                            readRelease(readMetadata(it, RELEASE_METADATA_LIMIT, checkCancelled))
                        }
                    },
                )
                selectUpdate(metadata, installedName)
            },
        )
    }

    private fun readApiRelease(checkCancelled: () -> Unit): ReleaseMetadata {
        checkCancelled()
        val connection = openConnection(URI(RELEASES_API))
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw releaseApiFailure(status)
            return connection.inputStream.use { readRelease(readMetadata(it, RELEASE_METADATA_LIMIT, checkCancelled)) }
        } finally {
            connection.disconnect()
        }
    }

    private fun readSignedMirrorRelease(checkCancelled: () -> Unit): ReleaseMetadata {
        val endpoint = mirrorManifestUrl()
        val envelope = readAsset(endpoint, "加速线路发布清单", DownloadSource.MIRROR, checkCancelled) {
            readMetadata(it, SIGNED_MANIFEST_LIMIT, checkCancelled)
        }
        val document = try {
            JSONObject(envelope.toString(Charsets.UTF_8))
        } catch (_: JSONException) {
            throw UpdateFailure("加速线路发布清单格式有误。")
        }
        val payload = document.opt("payload") as? String ?: throw UpdateFailure("加速线路发布清单缺少正文。")
        val signature = document.opt("signature") as? String ?: throw UpdateFailure("加速线路发布清单缺少签名。")
        val certificate = installedPackage().signingSignatures().singleOrNull()
            ?: throw UpdateFailure("无法读取应用的发布签名证书。")
        val publicKey = try {
            CertificateFactory.getInstance("X.509").generateCertificate(certificate.toByteArray().inputStream()).publicKey
        } catch (_: GeneralSecurityException) {
            throw UpdateFailure("无法读取应用的发布签名证书。")
        }
        return readRelease(verifySignedReleasePayload(payload, signature, publicKey))
    }

    suspend fun download(
        release: ReleaseCheck,
        line: UpdateLine,
        report: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val update = requireNotNull(release.update)
        val target = readyUpdateFile(context, update)
        val partial = partialUpdateFile(context, update)
        listOf(target.parentFile, partial.parentFile).filterNotNull().forEach { directory ->
            if (!directory.mkdirs() && !directory.isDirectory) throw DownloadStorageFailure()
        }
        val scope = currentCoroutineContext()
        val checkCancelled = { scope.ensureActive() }
        if (target.isFile) {
            try {
                report(DownloadProgress(DownloadSource.CACHE, DownloadStage.VERIFYING, update.size, update.size))
                verifyFile(target, update, checkCancelled)
                return@withContext target
            } catch (_: UpdateFailure) {
                if (!target.delete()) throw DownloadStorageFailure()
            }
        }
        if (partial.length() > update.size && !partial.delete()) throw DownloadStorageFailure()
        transferFromReleaseSources(line, release.source, waitBeforeRetry = { delay(600) }) { source, attempt ->
            val url = if (source == DownloadSource.MIRROR) mirrorAssetUrl(update) else update.downloadUrl
            retryAfterResumedDigestMismatch(
                offset = partial.length(),
                receive = { from ->
                    report(DownloadProgress(source, DownloadStage.CONNECTING, from, update.size, attempt))
                    if (from == update.size) {
                        // A pause can leave all bytes on disk before verification begins.
                        true
                    } else readApkAsset(url, source, from, checkCancelled) { connection, requested ->
                        val window = apkDownloadWindow(
                            connection.responseCode, requested, update.size, connection.getHeaderField("Content-Range"),
                            connection.contentLengthLong, connection.getHeaderField("Content-Encoding"),
                        )
                        report(DownloadProgress(source, DownloadStage.DOWNLOADING, window.offset, update.size, attempt))
                        val reporter = DownloadProgressReporter(source, update.size, attempt, SystemClock::elapsedRealtime, report)
                        try {
                            connection.inputStream.use { input ->
                                val output = try {
                                    FileOutputStream(partial, window.offset > 0L)
                                } catch (_: IOException) {
                                    throw DownloadStorageFailure()
                                }
                                output.use { writeApkSegment(input, it, window, reporter::reportBytes, checkCancelled) }
                            }
                        } catch (failure: UnexpectedDownloadRange) {
                            // A malformed body may already have appended bytes. The next request must start fresh.
                            if (!partial.delete() && partial.exists()) throw DownloadStorageFailure()
                            throw failure
                        }
                        window.offset > 0L
                    }
                },
                verify = {
                    report(DownloadProgress(source, DownloadStage.VERIFYING, update.size, update.size, attempt))
                    try {
                        verifyFile(partial, update, checkCancelled)
                    } catch (failure: UpdateFailure) {
                        if (!partial.delete() && partial.exists()) throw DownloadStorageFailure()
                        throw failure
                    }
                },
            )
        }
        checkCancelled()
        if (!partial.renameTo(target)) throw DownloadStorageFailure()
        target
    }

    suspend fun verifyBeforeInstall(file: File, update: AppUpdate) = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        verifyFile(file, update) { scope.ensureActive() }
    }

    private fun verifyFile(file: File, update: AppUpdate, checkCancelled: () -> Unit) {
        if (!file.isFile) throw UpdateFailure("安装包缓存已清理，请重新下载。")
        file.inputStream().use { verifyBytes(it, null, update.size, update.digest, checkCancelled = checkCancelled) }
        verifyArchive(file, update)
    }

    @Suppress("DEPRECATION")
    private fun verifyArchive(file: File, update: AppUpdate) {
        val installed = installedPackage()
        val candidate = context.packageManager.getPackageArchiveInfo(file.absolutePath, signingFlags())
            ?: throw UpdateFailure("无法读取 APK 的包名、版本和签名。")
        verifyApkIdentity(installed.identity(), candidate.identity())
        if (Version.parse(candidate.versionName.orEmpty()) != update.version) {
            throw UpdateFailure("APK 的版本与发布版本不一致。")
        }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.identity(): ApkIdentity {
        val code = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
        return ApkIdentity(packageName, code, signingSignatures().map { it.toCharsString() }.toSet())
    }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun installedPackage(): PackageInfo = context.packageManager.getPackageInfo(context.packageName, signingFlags())

    @Suppress("DEPRECATION")
    private fun PackageInfo.signingSignatures(): Array<out android.content.pm.Signature> =
        (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures).orEmpty()
}

private fun <T> readAsset(
    start: URI,
    label: String,
    source: DownloadSource,
    checkCancelled: () -> Unit,
    read: (InputStream) -> T,
): T {
    val connection = openReleaseAsset(start, label, source, checkCancelled)
    return try {
        connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}

internal fun partialUpdateFile(context: Context, update: AppUpdate): File =
    File(context.filesDir, "app-updates/partial/${update.digest}.part.apk")

internal fun readyUpdateFile(context: Context, update: AppUpdate): File =
    File(context.filesDir, "app-updates/ready/${update.digest}.apk")

private fun <T> readApkAsset(
    url: URI,
    source: DownloadSource,
    offset: Long,
    checkCancelled: () -> Unit,
    read: (HttpURLConnection, Long) -> T,
): T = retryInvalidApkRange(offset) { requested ->
    val connection = openReleaseAsset(url, "APK", source, checkCancelled, resumeFrom = requested)
    try {
        read(connection, requested)
    } finally {
        connection.disconnect()
    }
}

internal fun <T> retryInvalidApkRange(offset: Long, attempt: (Long) -> T): T {
    try {
        return attempt(offset)
    } catch (failure: UnexpectedDownloadRange) {
        if (offset <= 0L) throw failure
    }
    return attempt(0L)
}

private fun openReleaseAsset(
    start: URI,
    label: String,
    source: DownloadSource,
    checkCancelled: () -> Unit,
    resumeFrom: Long? = null,
): HttpURLConnection {
    var target = start
    repeat(if (source == DownloadSource.MIRROR) 2 else 6) { hop ->
        checkCancelled()
        val allowed = when (source) {
            DownloadSource.GITHUB -> isProjectReleaseRedirect(target)
            DownloadSource.MIRROR -> if (hop == 0) isMirrorReleaseEndpoint(target) else isMirrorReleaseRedirect(start, target)
            DownloadSource.CACHE -> false
        }
        if (!allowed) throw UpdateFailure("${label}地址未经允许。")
        val connection = openConnection(target)
        if (resumeFrom != null) {
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (resumeFrom > 0) connection.setRequestProperty("Range", "bytes=$resumeFrom-")
        }
        var reading = false
        try {
            val status = connection.responseCode
            checkCancelled()
            if (status == HttpURLConnection.HTTP_OK ||
                (resumeFrom != null && status == HttpURLConnection.HTTP_PARTIAL) ||
                (resumeFrom != null && resumeFrom > 0 && status == 416)
            ) {
                reading = true
                return connection
            }
            if (status !in redirectCodes) throw releaseDownloadFailure(label, status)
            val location = connection.getHeaderField("Location") ?: throw UpdateFailure("${label}下载地址已失效。")
            val redirect = parseUri(location)
            target = if (source == DownloadSource.MIRROR) redirect else target.resolve(redirect)
        } finally {
            if (!reading) connection.disconnect()
        }
    }
    throw UpdateFailure("${label}下载重定向次数过多。")
}

private fun openConnection(uri: URI): HttpURLConnection = (uri.toURL().openConnection() as HttpURLConnection).apply {
    connectTimeout = 12_000
    readTimeout = 18_000
    instanceFollowRedirects = false
    useCaches = false
    setRequestProperty("User-Agent", USER_AGENT)
}

private fun readMetadata(input: InputStream, limit: Int, checkCancelled: () -> Unit): ByteArray {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        checkCancelled()
        val read = input.read(buffer)
        if (read == -1) break
        if (bytes.size() + read > limit) throw UpdateFailure("发布信息超过大小上限。")
        bytes.write(buffer, 0, read)
    }
    return bytes.toByteArray()
}

private fun readRelease(bytes: ByteArray): ReleaseMetadata = try {
    val document = JSONObject(bytes.toString(Charsets.UTF_8))
    val rows = document.getJSONArray("assets")
    val assets = (0 until rows.length()).map { index ->
        val asset = rows.getJSONObject(index)
        ReleaseAsset(
            name = asset.optString("name"),
            url = asset.optString("browser_download_url"),
            digest = asset.optString("digest"),
            size = asset.optLong("size"),
            state = asset.optString("state"),
        )
    }
    ReleaseMetadata(
        tag = document.getString("tag_name"),
        notes = document.optString("body").takeUnless { document.isNull("body") }.orEmpty(),
        draft = document.getBoolean("draft"),
        prerelease = document.getBoolean("prerelease"),
        assets = assets,
    )
} catch (_: JSONException) {
    throw UpdateFailure("无法读取发布信息。")
}
