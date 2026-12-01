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
import kotlinx.coroutines.flow.asStateFlow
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
)

internal class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val updater = GitHubUpdater(application)
    private val preferences = application.getSharedPreferences("app-updates", Context.MODE_PRIVATE)
    private val selectedLine = UpdateLine.entries.firstOrNull { it.name == preferences.getString("line", null) }
    private val ui = MutableStateFlow(UpdateUiState(line = selectedLine ?: UpdateLine.AUTOMATIC))
    private val downloadProgress = MutableStateFlow<DownloadProgress?>(null)

    val installedName = updater.installedName
    val state = ui.asStateFlow()
    val progress = downloadProgress.asStateFlow()

    fun selectLine(line: UpdateLine) {
        val current = ui.value
        if (current.running != null || line == current.line) return
        preferences.edit().putString("line", line.name).apply()
        ui.value = UpdateUiState(line = line)
    }

    fun check() = perform("正在检查正式版…") {
        val check = updater.check(ui.value.line)
        ui.update { previous ->
            previous.copy(
                checked = check,
                downloaded = previous.downloaded.takeIf { check.update?.digest == previous.checked?.update?.digest },
                message = when {
                    check.update != null -> null
                    check.source == DownloadSource.MIRROR -> "免费加速线路暂未找到新版。"
                    else -> "当前已是最新正式版。"
                },
            )
        }
    }

    fun download() {
        val checked = ui.value.checked?.takeIf { it.update != null } ?: return
        val line = ui.value.line
        perform("正在连接下载源…", timeoutMs = 600_000L) {
            val apk = updater.download(checked, line) { downloadProgress.value = it }
            ui.update { it.copy(downloaded = apk, message = "安装包已通过校验。") }
        }
    }

    fun prepareInstall() {
        val update = ui.value.checked?.update ?: return
        val file = ui.value.downloaded ?: return
        perform("正在复核安装包…") {
            try {
                updater.verifyBeforeInstall(file, update)
            } catch (failure: UpdateFailure) {
                ui.update { it.copy(downloaded = null) }
                throw failure
            }
            ui.update { it.copy(pendingInstall = file) }
        }
    }

    fun takeInstallRequest(): File? = ui.value.pendingInstall?.also {
        ui.update { it.copy(pendingInstall = null) }
    }

    fun showMessage(message: String?) {
        ui.update { it.copy(message = message) }
    }

    private fun perform(label: String, timeoutMs: Long = 120_000L, work: suspend () -> Unit) {
        if (ui.value.running != null) return
        ui.update { it.copy(running = label, message = null) }
        viewModelScope.launch {
            try {
                withTimeout(timeoutMs) { work() }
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
                downloadProgress.value = null
                ui.update { it.copy(running = null) }
            }
        }
    }
}
