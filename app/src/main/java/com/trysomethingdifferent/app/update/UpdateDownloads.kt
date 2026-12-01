package com.trysomethingdifferent.app.update

import android.content.Context
import android.content.Intent
import java.io.IOException
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class UpdateDownloadState {
    IDLE, QUEUED, DOWNLOADING, PAUSED, FAILED, READY;

    val active: Boolean get() = this == QUEUED || this == DOWNLOADING
}

internal data class UpdateDownloadTask(
    val id: String,
    val release: ReleaseCheck,
    val line: UpdateLine,
    val phase: UpdateDownloadState,
    val message: String? = null,
) {
    val update: AppUpdate get() = requireNotNull(release.update)

    fun acceptsTransfer(expectedId: String?): Boolean = phase.active && (expectedId == null || id == expectedId)
}

internal data class UpdateDownloadSnapshot(val task: UpdateDownloadTask? = null, val progress: DownloadProgress? = null)

internal class UpdateDownloads private constructor(private val context: Context) {
    private val preferences = context.getSharedPreferences("update-download", Context.MODE_PRIVATE)
    private val updater = GitHubUpdater(context)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val changes = Mutex()
    private val transferLock = Mutex()
    private val mutable = MutableStateFlow(UpdateDownloadSnapshot())
    val state = mutable.asStateFlow()

    private var worker: Job? = null
    private var scheduledId: String? = null

    init {
        appScope.launch {
            changes.withLock {
                val restored = withContext(Dispatchers.IO) { restoreDownload(preferences.getString("task", null), updater.installedName) }
                if (restored != null) {
                    val task = restored.reconcileAfterRestore(withContext(Dispatchers.IO) { readyBytes(restored) })
                    mutable.value = UpdateDownloadSnapshot(task, diskProgress(task))
                }
            }
        }
    }

    fun queue(release: ReleaseCheck, line: UpdateLine) = appScope.launch {
        changes.withLock {
            if (release.update == null || mutable.value.task?.phase?.active == true) return@withLock
            val task = UpdateDownloadTask(UUID.randomUUID().toString(), release, line, UpdateDownloadState.QUEUED)
            if (save(task)) launchService(task)
        }
    }

    fun pause(expectedId: String? = null) = appScope.launch {
        changes.withLock {
            val task = mutable.value.task?.takeIf { it.acceptsTransfer(expectedId) }
                ?: return@withLock
            save(task.copy(phase = UpdateDownloadState.PAUSED, message = null))
            worker?.cancel()
        }
    }

    fun restoreInForeground() = appScope.launch {
        changes.withLock {
            val task = mutable.value.task?.takeIf { it.phase.active } ?: return@withLock
            if (worker == null) launchService(task)
        }
    }

    fun stopForSystemLimit(expectedId: String?) = appScope.launch {
        changes.withLock {
            val task = mutable.value.task?.takeIf { it.acceptsTransfer(expectedId) }
                ?: return@withLock
            save(task.copy(phase = UpdateDownloadState.FAILED, message = "系统已停止后台下载，可以重新继续。"))
            worker?.cancel()
        }
    }

    suspend fun invalidateReady(digest: String) = changes.withLock {
        val task = mutable.value.task?.takeIf { it.phase == UpdateDownloadState.READY && it.update.digest == digest }
            ?: return@withLock
        withContext(Dispatchers.IO) { readyUpdateFile(context, task.update).delete() }
        save(task.copy(phase = UpdateDownloadState.FAILED, message = "安装包校验未通过，请重新下载。"))
    }

    suspend fun transfer(expectedId: String?) = transferLock.withLock {
        val job = currentCoroutineContext().job
        val task = changes.withLock snapshot@{
            val next = mutable.value.task?.takeIf { it.acceptsTransfer(expectedId) }
                ?: return@snapshot null
            worker = job
            scheduledId = next.id
            next.copy(phase = UpdateDownloadState.DOWNLOADING).also {
                mutable.value = UpdateDownloadSnapshot(it, diskProgress(it))
            }
        } ?: return@withLock

        try {
            clearOtherDownloads(task)
            updater.download(task.release, task.line) { progress ->
                mutable.update {
                    if (it.task?.id == task.id && it.task.phase.active) it.copy(progress = progress) else it
                }
            }
            finish(task, UpdateDownloadState.READY, "安装包已通过校验。")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: UpdateFailure) {
            finish(task, UpdateDownloadState.FAILED, failure.message)
        } catch (_: IOException) {
            finish(task, UpdateDownloadState.FAILED, "更新未完成，请检查网络连接或存储空间后重试。")
        } catch (_: SecurityException) {
            finish(task, UpdateDownloadState.FAILED, "系统暂时无法读取安装包，请重试。")
        } finally {
            withContext(NonCancellable) {
                changes.withLock {
                    if (worker === job) worker = null
                    if (scheduledId == task.id) scheduledId = null
                    val current = mutable.value.task
                    if (current?.id == task.id && current.phase != UpdateDownloadState.READY) {
                        val recovered = if (current.phase.active) current.copy(phase = UpdateDownloadState.QUEUED) else current
                        mutable.value = UpdateDownloadSnapshot(recovered, diskProgress(recovered))
                    }
                }
            }
        }
    }

    private suspend fun finish(task: UpdateDownloadTask, phase: UpdateDownloadState, message: String?) = changes.withLock {
        val current = mutable.value.task
        if (current?.acceptsTransfer(task.id) == true) save(task.copy(phase = phase, message = message))
    }

    private suspend fun launchService(task: UpdateDownloadTask) {
        if (scheduledId == task.id) return
        val intent = Intent(context, UpdateDownloadService::class.java).putExtra(UpdateDownloadService.TASK_ID, task.id)
        try {
            context.startForegroundService(intent)
            scheduledId = task.id
        } catch (_: IllegalStateException) {
            save(task.copy(phase = UpdateDownloadState.FAILED, message = "系统暂时无法在后台启动下载，请在应用内重试。"))
        } catch (_: SecurityException) {
            save(task.copy(phase = UpdateDownloadState.FAILED, message = "系统限制了后台下载，请重试。"))
        }
    }

    // Each writer holds changes. Commit the intent to disk before starting or stopping the service.
    private suspend fun save(task: UpdateDownloadTask): Boolean = withContext(NonCancellable) {
        val stored = withContext(Dispatchers.IO) { preferences.edit().putString("task", task.encode()).commit() }
        val next = if (stored) task else task.copy(phase = UpdateDownloadState.FAILED, message = "无法保存下载进度，请检查可用空间。")
        mutable.value = UpdateDownloadSnapshot(next, diskProgress(next))
        stored
    }

    private suspend fun diskProgress(task: UpdateDownloadTask): DownloadProgress = withContext(Dispatchers.IO) {
        val ready = readyBytes(task) == task.update.size
        val bytes = if (ready) task.update.size else partialUpdateFile(context, task.update).length().coerceIn(0, task.update.size)
        DownloadProgress(
            if (ready) DownloadSource.CACHE else task.release.source,
            if (ready) DownloadStage.VERIFYING else DownloadStage.CONNECTING,
            bytes, task.update.size,
        )
    }

    private fun readyBytes(task: UpdateDownloadTask): Long = readyUpdateFile(context, task.update).length()

    private suspend fun clearOtherDownloads(task: UpdateDownloadTask) = withContext(Dispatchers.IO) {
        for (keep in listOf(readyUpdateFile(context, task.update), partialUpdateFile(context, task.update))) {
            keep.parentFile?.listFiles()?.filter { it != keep && it.isFile }?.forEach { it.delete() }
        }
    }

    companion object {
        @Volatile private var instance: UpdateDownloads? = null

        fun get(context: Context): UpdateDownloads = instance ?: synchronized(this) {
            instance ?: UpdateDownloads(context.applicationContext).also { instance = it }
        }
    }
}

internal fun UpdateDownloadTask.reconcileAfterRestore(readyBytes: Long): UpdateDownloadTask = when {
    phase.active -> copy(phase = UpdateDownloadState.QUEUED)
    phase == UpdateDownloadState.READY && readyBytes != update.size ->
        copy(phase = UpdateDownloadState.FAILED, message = "已下载的安装包不在本机，请重试。")
    else -> this
}

internal fun UpdateDownloadTask.encode(): String {
    val record = Properties().apply {
        setProperty("schema", "1")
        setProperty("id", id)
        setProperty("tag", update.tag)
        setProperty("notes", update.notes)
        setProperty("url", update.downloadUrl.toString())
        setProperty("digest", update.digest)
        setProperty("size", update.size.toString())
        setProperty("source", release.source.name)
        setProperty("line", line.name)
        setProperty("phase", phase.name)
        message?.let { setProperty("message", it) }
    }
    return StringWriter().apply { record.store(this, null) }.toString()
}

internal fun restoreDownload(raw: String?, installed: String): UpdateDownloadTask? {
    if (raw == null || raw.length > 16_384) return null
    return try {
        val record = Properties().apply { load(StringReader(raw)) }
        fun required(key: String) = requireNotNull(record.getProperty(key))
        if (required("schema") != "1") return null
        val id = required("id")
        val tag = required("tag")
        val url = required("url")
        val source = DownloadSource.valueOf(required("source"))
        val line = UpdateLine.valueOf(required("line"))
        val phase = UpdateDownloadState.valueOf(required("phase"))
        val asset = ReleaseAsset(
            url.substringAfterLast('/'), url, "sha256:${required("digest")}", required("size").toLong(), "uploaded",
        )
        val update = selectUpdate(ReleaseMetadata(tag, record.getProperty("notes", ""), false, false, listOf(asset)), installed)
        if (
            UUID.fromString(id).toString() != id || phase == UpdateDownloadState.IDLE || source == DownloadSource.CACHE ||
            (line == UpdateLine.MIRROR && source != DownloadSource.MIRROR) ||
            (line == UpdateLine.GITHUB && source != DownloadSource.GITHUB) || update == null
        ) null else UpdateDownloadTask(id, ReleaseCheck(update, source), line, phase, record.getProperty("message"))
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
