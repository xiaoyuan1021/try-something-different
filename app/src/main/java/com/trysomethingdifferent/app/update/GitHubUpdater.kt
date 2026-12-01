package com.trysomethingdifferent.app.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

private const val USER_AGENT = "TrySomethingDifferent-Android-Updater"
private const val METADATA_LIMIT = 1024 * 1024
private val redirectCodes = setOf(301, 302, 303, 307, 308)

internal class GitHubUpdater(private val context: Context) {
    @Suppress("DEPRECATION")
    val installedName: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    suspend fun check(credential: String? = null): AppUpdate? = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        val checkCancelled = { scope.ensureActive() }
        val metadata = if (credential != null) {
            readApiRelease(credential, checkCancelled)
        } else {
            releaseMetadataWithFallback(
                primary = { readApiRelease(null, checkCancelled) },
                fallback = {
                    val connection = openReleaseAsset(
                        URI(FALLBACK_RELEASE_MANIFEST), "备用发布信息", checkCancelled = checkCancelled,
                    )
                    try {
                        connection.inputStream.use { readRelease(it, checkCancelled) }
                    } finally {
                        connection.disconnect()
                    }
                },
            )
        }
        selectUpdate(metadata, installedName, authenticated = credential != null)
    }

    private fun readApiRelease(credential: String?, checkCancelled: () -> Unit): ReleaseMetadata {
        checkCancelled()
        val connection = openConnection(URI(RELEASES_API), credential, initialRequest = true)
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw if (credential == null) releaseApiFailure(status) else privateReleaseFailure(status)
            }
            return connection.inputStream.use { readRelease(it, checkCancelled) }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(update: AppUpdate, credential: String? = null): File = withContext(Dispatchers.IO) {
        val cache = File(context.cacheDir, "app-updates")
        if (!cache.mkdirs() && !cache.isDirectory) throw UpdateFailure("无法建立更新缓存。")
        val target = File(cache, "${update.digest}.apk")
        val scope = currentCoroutineContext()
        if (target.isFile) {
            try {
                verifyFile(target, update) { scope.ensureActive() }
                return@withContext target
            } catch (_: UpdateFailure) {
                target.delete()
            }
        }
        val uri = updateDownloadUri(update, hasCredential = credential != null)
        val partial = File.createTempFile("partial-", ".apk", cache)
        try {
            val authorization = credential.takeIf { update.privateAssetId != null }
            val connection = openReleaseAsset(uri, "APK", authorization) { scope.ensureActive() }
            try {
                connection.inputStream.use { input ->
                    partial.outputStream().use { output ->
                        verifyBytes(input, output, update.size, update.digest) { scope.ensureActive() }
                    }
                }
            } finally {
                connection.disconnect()
            }
            verifyArchive(partial, update)
            scope.ensureActive()
            if (!partial.renameTo(target)) throw UpdateFailure("无法保存已校验的安装包。")
            target
        } finally {
            partial.delete()
        }
    }

    suspend fun verifyBeforeInstall(file: File, update: AppUpdate) = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        verifyFile(file, update) { scope.ensureActive() }
    }

    private fun verifyFile(file: File, update: AppUpdate, checkCancelled: () -> Unit) {
        if (!file.isFile) throw UpdateFailure("安装包缓存已清理，请重新下载。")
        file.inputStream().use { verifyBytes(it, null, update.size, update.digest, checkCancelled) }
        verifyArchive(file, update)
    }

    @Suppress("DEPRECATION")
    private fun verifyArchive(file: File, update: AppUpdate) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val manager = context.packageManager
        val installed = manager.getPackageInfo(context.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw UpdateFailure("无法读取 APK 的包名、版本和签名。")
        verifyApkIdentity(installed.identity(), candidate.identity())
        if (Version.parse(candidate.versionName.orEmpty()) != update.version) {
            throw UpdateFailure("APK 的版本与发布版本不一致。")
        }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.identity(): ApkIdentity {
        val signers = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
        val code = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
        return ApkIdentity(packageName, code, signers.orEmpty().map { it.toCharsString() }.toSet())
    }
}

private fun openReleaseAsset(
    start: URI,
    label: String,
    credential: String? = null,
    checkCancelled: () -> Unit,
): HttpURLConnection {
    var target = start
    repeat(6) { hop ->
        checkCancelled()
        val authenticated = hop == 0 && credential != null && isPrivateAssetUri(target)
        if (!authenticated && !isReleaseDownload(target)) throw UpdateFailure("${label}重定向到未经允许的地址。")
        val connection = if (authenticated) openConnection(target, credential, initialRequest = true) else openConnection(target)
        var reading = false
        try {
            if (authenticated) connection.setRequestProperty("Accept", "application/octet-stream")
            val status = connection.responseCode
            checkCancelled()
            if (status == HttpURLConnection.HTTP_OK) {
                reading = true
                return connection
            }
            if (status !in redirectCodes) {
                throw if (authenticated) privateReleaseFailure(status) else UpdateFailure("${label}下载失败（HTTP $status）。")
            }
            val location = connection.getHeaderField("Location") ?: throw UpdateFailure("${label}下载地址已失效。")
            target = target.resolve(parseUri(location))
        } finally {
            if (!reading) connection.disconnect()
        }
    }
    throw UpdateFailure("${label}下载重定向次数过多。")
}

private fun openConnection(
    uri: URI,
    credential: String? = null,
    initialRequest: Boolean = false,
): HttpURLConnection = (uri.toURL().openConnection() as HttpURLConnection).apply {
    connectTimeout = 12_000
    readTimeout = 18_000
    instanceFollowRedirects = false
    useCaches = false
    setRequestProperty("User-Agent", USER_AGENT)
    updateAuthorization(uri, credential, initialRequest)?.let { setRequestProperty("Authorization", it) }
}

private fun readRelease(input: InputStream, checkCancelled: () -> Unit): ReleaseMetadata {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        checkCancelled()
        val read = input.read(buffer)
        if (read == -1) break
        if (bytes.size() + read > METADATA_LIMIT) throw UpdateFailure("发布信息超过大小上限。")
        bytes.write(buffer, 0, read)
    }
    return try {
        val document = JSONObject(bytes.toByteArray().toString(Charsets.UTF_8))
        val rows = document.getJSONArray("assets")
        val assets = (0 until rows.length()).map { index ->
            val asset = rows.getJSONObject(index)
            ReleaseAsset(
                name = asset.optString("name"),
                url = asset.optString("browser_download_url"),
                digest = asset.optString("digest"),
                size = asset.optLong("size"),
                state = asset.optString("state"),
                id = asset.optLong("id").takeIf { it > 0 },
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
        throw UpdateFailure("无法读取 GitHub 发布信息。")
    }
}
