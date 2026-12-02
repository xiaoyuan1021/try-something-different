package com.trysomethingdifferent.app.update

import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal enum class DownloadStage { CONNECTING, DOWNLOADING, VERIFYING }

internal data class DownloadProgress(
    val source: DownloadSource,
    val stage: DownloadStage,
    val bytes: Long,
    val total: Long,
    val attempt: Int = 1,
) {
    val percent: Int get() = (bytes * 100 / total).toInt()
    val fraction: Float get() = bytes.toFloat() / total
}

internal class DownloadProgressReporter(
    private val source: DownloadSource,
    private val total: Long,
    private val attempt: Int,
    private val clockMs: () -> Long,
    private val report: (DownloadProgress) -> Unit,
) {
    private var lastReportMs = clockMs()
    private var reportedBytes = 0L

    fun reportBytes(bytes: Long) {
        if (bytes <= reportedBytes) return
        val now = clockMs()
        if (bytes < total && now - lastReportMs < 200L) return
        report(DownloadProgress(source, DownloadStage.DOWNLOADING, bytes, total, attempt))
        lastReportMs = now
        reportedBytes = bytes
    }
}

internal class DownloadStorageFailure : UpdateFailure("无法写入安装包，请检查可用存储空间。")

private val byteRange = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")

internal class UnexpectedDownloadRange : UpdateFailure("下载源返回了无效的断点范围。")

internal data class ApkDownloadWindow(val offset: Long, val total: Long)

internal fun apkDownloadWindow(
    status: Int,
    requested: Long,
    total: Long,
    contentRange: String?,
    contentLength: Long,
    encoding: String?,
): ApkDownloadWindow {
    if (encoding != null && !encoding.equals("identity", ignoreCase = true)) throw UnexpectedDownloadRange()
    val offset = when (status) {
        200 -> 0L
        206 -> {
            val range = byteRange.matchEntire(contentRange.orEmpty()) ?: throw UnexpectedDownloadRange()
            val start = range.groupValues[1].toLongOrNull()
            val end = range.groupValues[2].toLongOrNull()
            val size = range.groupValues[3].toLongOrNull()
            if (requested !in 1 until total || start != requested || end != total - 1 || size != total) {
                throw UnexpectedDownloadRange()
            }
            requested
        }
        else -> throw UnexpectedDownloadRange()
    }
    if (contentLength >= 0 && contentLength != total - offset) throw UnexpectedDownloadRange()
    return ApkDownloadWindow(offset, total)
}

internal fun writeApkSegment(
    input: InputStream,
    output: OutputStream,
    window: ApkDownloadWindow,
    onBytes: (Long) -> Unit,
    checkCancelled: () -> Unit,
) {
    var written = window.offset
    val buffer = ByteArray(64 * 1024)
    while (true) {
        checkCancelled()
        val read = input.read(buffer)
        checkCancelled()
        if (read < 0) break
        if (read.toLong() > window.total - written) throw UnexpectedDownloadRange()
        try {
            output.write(buffer, 0, read)
        } catch (_: IOException) {
            throw DownloadStorageFailure()
        }
        written += read
        onBytes(written)
    }
    if (written != window.total) throw IncompleteUpdateDownload()
}

internal fun retryAfterResumedDigestMismatch(
    offset: Long,
    receive: (Long) -> Boolean,
    verify: () -> Unit,
) {
    val keptExistingBytes = receive(offset)
    try {
        verify()
        return
    } catch (failure: ApkDigestMismatch) {
        if (!keptExistingBytes) throw failure
    }
    receive(0L)
    verify()
}

internal fun releaseDownloadFailure(label: String, status: Int): IOException {
    val message = "$label 下载失败（HTTP $status）。"
    return if (status == 408 || status == 429 || status in 500..599) {
        TransientDownloadResponse(message)
    } else {
        UpdateFailure(message)
    }
}

private class TransientDownloadResponse(message: String) : UpdateFailure(message)

private fun isRetryableDownload(failure: IOException): Boolean = when (failure) {
    is SocketTimeoutException, is SocketException, is UnknownHostException,
    is EOFException, is ProtocolException, is IncompleteUpdateDownload, is TransientDownloadResponse -> true
    else -> false
}

internal suspend fun <T> transferFromReleaseSources(
    line: UpdateLine,
    checkedSource: DownloadSource,
    waitBeforeRetry: suspend () -> Unit,
    transfer: suspend (DownloadSource, Int) -> T,
): T {
    if (line == UpdateLine.MIRROR) {
        if (checkedSource != DownloadSource.MIRROR) throw UpdateFailure("请先使用加速线路检查更新。")
        return transferWithRetry(DownloadSource.MIRROR, waitBeforeRetry, transfer)
    }
    if (line == UpdateLine.AUTOMATIC && checkedSource == DownloadSource.MIRROR) {
        try {
            return transfer(DownloadSource.MIRROR, 1)
        } catch (failure: IOException) {
            if (failure is DownloadStorageFailure || failure is FileNotFoundException) throw failure
        }
    }
    return transferWithRetry(DownloadSource.GITHUB, waitBeforeRetry, transfer)
}

private suspend fun <T> transferWithRetry(
    source: DownloadSource,
    waitBeforeRetry: suspend () -> Unit,
    transfer: suspend (DownloadSource, Int) -> T,
): T {
    try {
        return transfer(source, 1)
    } catch (failure: IOException) {
        if (!isRetryableDownload(failure)) throw failure
    }
    waitBeforeRetry()
    return transfer(source, 2)
}
