package com.trysomethingdifferent.app.update

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

internal data class UpdateUiState(
    val line: UpdateLine,
    val checked: ReleaseCheck? = null,
    val downloaded: File? = null,
    val pendingInstall: File? = null,
    val running: String? = null,
    val message: String? = null,
    val downloadState: UpdateDownloadState = UpdateDownloadState.IDLE,
)

internal class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val updater = GitHubUpdater(application)
    private val downloads = UpdateDownloads.get(application)
    private val preferences = application.getSharedPreferences("app-updates", Context.MODE_PRIVATE)
    private val selectedLine = UpdateLine.entries.firstOrNull { it.name == preferences.getString("line", null) }
    private val local = MutableStateFlow(UpdateUiState(line = selectedLine ?: UpdateLine.AUTOMATIC))

    val installedName = updater.installedName
    val state = combine(local, downloads.state) { ui, snapshot ->
        val checked = ui.checked ?: snapshot.task?.takeIf { it.line == ui.line }?.release
        val task = snapshot.task?.takeIf { it.update.digest == checked?.update?.digest }
        ui.copy(
            checked = checked,
            downloadState = task?.phase ?: UpdateDownloadState.IDLE,
            downloaded = task?.takeIf { it.phase == UpdateDownloadState.READY }?.let { readyUpdateFile(application, it.update) },
            message = ui.message ?: task?.message,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, local.value)
    val progress = downloads.state.map { it.progress }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun selectLine(line: UpdateLine) {
        if (local.value.running != null || downloads.state.value.task?.phase?.active == true || line == local.value.line) return
        preferences.edit().putString("line", line.name).apply()
        local.value = UpdateUiState(line = line)
    }

    fun check() = perform("正在检查正式版…") {
        val check = updater.check(local.value.line)
        local.update {
            it.copy(checked = check, message = when {
                check.update != null -> null
                check.source == DownloadSource.MIRROR -> "免费加速线路暂未找到新版。"
                else -> "当前已是最新正式版。"
            })
        }
    }

    fun download() {
        if (local.value.running != null) return
        val checked = local.value.checked ?: state.value.checked ?: return
        if (checked.update == null) return
        showMessage(null)
        downloads.queue(checked, local.value.line)
    }

    fun pauseDownload() {
        showMessage(null)
        downloads.pause()
    }

    fun resumeDownload() {
        if (state.value.downloadState in setOf(UpdateDownloadState.PAUSED, UpdateDownloadState.FAILED)) download()
    }

    fun retryDownload() = resumeDownload()

    fun prepareInstall() {
        val update = state.value.checked?.update ?: return
        val file = state.value.downloaded ?: return
        perform("正在复核安装包…") {
            try {
                updater.verifyBeforeInstall(file, update)
            } catch (failure: UpdateFailure) {
                downloads.invalidateReady(update.digest)
                throw failure
            }
            local.update { it.copy(pendingInstall = file) }
        }
    }

    fun takeInstallRequest(): File? = local.value.pendingInstall?.also {
        local.update { it.copy(pendingInstall = null) }
    }

    fun showMessage(message: String?) {
        local.update { it.copy(message = message) }
    }

    private fun perform(label: String, work: suspend () -> Unit) {
        if (local.value.running != null || downloads.state.value.task?.phase?.active == true) return
        local.update { it.copy(running = label, message = null) }
        viewModelScope.launch {
            try {
                withTimeout(120_000L) { work() }
            } catch (_: TimeoutCancellationException) {
                showMessage("连接超时，请重试。")
            } catch (failure: UpdateFailure) {
                showMessage(failure.message)
            } catch (_: SocketTimeoutException) {
                showMessage("连接超时，请重试。")
            } catch (_: IOException) {
                showMessage("更新未完成，请检查网络连接或存储空间后重试。")
            } catch (_: SecurityException) {
                showMessage("系统限制了安装，可在系统设置中检查授权。")
            } finally {
                local.update { it.copy(running = null) }
            }
        }
    }
}
