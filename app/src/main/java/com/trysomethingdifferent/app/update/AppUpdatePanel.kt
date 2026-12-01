package com.trysomethingdifferent.app.update

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.Primary
import com.trysomethingdifferent.app.ui.SectionTitle
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

internal class UpdateFileProvider : FileProvider()

private val savedUpdate = listSaver<AppUpdate?, Any>(
    save = { update ->
        update?.let { listOf(it.tag, it.notes, it.downloadUrl.toString(), it.digest, it.size, it.privateAssetId ?: 0L) }.orEmpty()
    },
    restore = { values ->
        val tag = values[0] as String
        Version.parse(tag)?.let {
            AppUpdate(
                tag, it, values[1] as String, URI(values[2] as String), values[3] as String, values[4] as Long,
                (values.getOrNull(5) as? Long)?.takeIf { id -> id > 0 },
            )
        }
    },
)

@Composable
internal fun AppUpdatePanel() {
    val context = LocalContext.current
    val app = context.applicationContext
    val updater = remember(app) { GitHubUpdater(app) }
    val scope = rememberCoroutineScope()
    var available by rememberSaveable(stateSaver = savedUpdate) { mutableStateOf<AppUpdate?>(null) }
    var downloadedPath by rememberSaveable { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var hasCredential by remember { mutableStateOf(updateCredentialSession.credential != null) }
    var editingCredential by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        message = if (app.packageManager.canRequestPackageInstalls()) {
            "已允许安装，点「安装更新」继续。"
        } else {
            "请先在系统设置中允许从「换一点」安装应用。"
        }
    }

    fun perform(label: String, work: suspend () -> Unit) {
        if (running != null) return
        running = label
        message = null
        scope.launch {
            try {
                withTimeout(120_000) { work() }
            } catch (_: TimeoutCancellationException) {
                message = "连接超时，请重试。"
            } catch (failure: UpdateFailure) {
                message = failure.message
            } catch (_: SocketTimeoutException) {
                message = "连接超时，请重试。"
            } catch (_: IOException) {
                message = "更新未完成，请检查网络连接或存储空间后重试。"
            } catch (_: ActivityNotFoundException) {
                message = "系统暂时无法打开安装界面。"
            } catch (_: SecurityException) {
                message = "系统限制了安装，可在系统设置中检查授权。"
            } finally {
                running = null
            }
        }
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("应用更新")
            MutedText("当前版本 ${updater.installedName}")
            available?.let { update ->
                Text("可更新到 ${update.tag}", color = Ink, style = MaterialTheme.typography.titleMedium)
                if (update.notes.isNotBlank()) MutedText(update.notes)
                val ready = downloadedPath?.let(::File)
                if (ready == null) {
                    val mib = 1024L * 1024L
                    Primary("下载更新 · ${(update.size + mib - 1) / mib} MB", {
                        perform("正在下载并校验…") {
                            downloadedPath = updater.download(update, updateCredentialSession.credential).absolutePath
                            message = "安装包已通过校验。"
                        }
                    }, enabled = running == null)
                } else {
                    Primary("安装更新", {
                        if (app.packageManager.canRequestPackageInstalls()) {
                            perform("正在复核安装包…") {
                                try {
                                    updater.verifyBeforeInstall(ready, update)
                                } catch (failure: UpdateFailure) {
                                    downloadedPath = null
                                    throw failure
                                }
                                val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", ready)
                                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/vnd.android.package-archive")
                                    clipData = ClipData.newRawUri("应用更新", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                })
                                message = "请在系统界面确认安装。"
                            }
                        } else {
                            try {
                                permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
                            } catch (_: ActivityNotFoundException) {
                                message = "请在系统设置中允许从「换一点」安装应用。"
                            } catch (_: SecurityException) {
                                message = "系统限制了安装，可在系统设置中检查授权。"
                            }
                        }
                    }, enabled = running == null)
                }
            }
            OutlinedButton(onClick = {
                perform("正在检查正式版…") {
                    val release = updater.check(updateCredentialSession.credential)
                    if (available?.digest != release?.digest) downloadedPath = null
                    available = release
                    if (release == null) message = "当前已是最新正式版。"
                }
            }, enabled = running == null) { Text("检查更新") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { editingCredential = true }, enabled = running == null) {
                    Text(if (hasCredential) "更换仓库凭证" else "配置私有仓库访问")
                }
                if (hasCredential) {
                    TextButton(onClick = {
                        updateCredentialSession.clear()
                        hasCredential = false
                        available = null
                        downloadedPath = null
                        message = "本次访问凭证已清除。"
                    }, enabled = running == null) { Text("清除凭证") }
                }
            }
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_RELEASE_PAGE)))
                } catch (_: ActivityNotFoundException) {
                    message = "系统暂时无法打开 GitHub 发布页。"
                } catch (_: SecurityException) {
                    message = "系统暂时无法打开 GitHub 发布页。"
                }
            }) { Text("在 GitHub 查看发布") }
            running?.let { step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    MutedText(step)
                }
            }
            message?.let { MutedText(it) }
        }
    }
    if (editingCredential) PrivateReleaseCredentialDialog(
        onDismiss = { editingCredential = false },
        onApply = { value ->
            if (!updateCredentialSession.set(value)) {
                false
            } else {
                hasCredential = true
                editingCredential = false
                available = null
                downloadedPath = null
                message = "私有访问已启用，请检查更新。"
                true
            }
        },
    )
}

@Composable
private fun PrivateReleaseCredentialDialog(onDismiss: () -> Unit, onApply: (String) -> Boolean) {
    var input by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("私有仓库访问") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MutedText("使用只授权 xiaoyuan1021/try-something-different 仓库、Contents 只读的 GitHub 访问令牌。令牌仅在应用本次运行中保留。")
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(256); invalid = false },
                    label = { Text("GitHub 访问令牌") },
                    singleLine = true,
                    isError = invalid,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (invalid) MutedText("令牌格式有误，请检查后重试。")
            }
        },
        confirmButton = {
            TextButton(onClick = { invalid = !onApply(input) }, enabled = input.isNotBlank()) { Text("本次运行使用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
