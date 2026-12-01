package com.trysomethingdifferent.app.update

import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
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
