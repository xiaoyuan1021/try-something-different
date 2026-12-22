package com.trysomethingdifferent.app.update

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Muted
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.Primary
import com.trysomethingdifferent.app.ui.SectionTitle

internal class UpdateFileProvider : FileProvider()

@Composable
internal fun AppUpdatePanel(model: UpdateViewModel = viewModel()) {
    val context = LocalContext.current
    val app = context.applicationContext
    val state by model.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.showMessage(if (app.packageManager.canRequestPackageInstalls()) {
            "已允许安装，点「安装更新」继续。"
        } else {
            "请先在系统设置中允许从「换一点」安装应用。"
        })
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.download()
    }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    val startDownload = {
        if (Build.VERSION.SDK_INT >= 33 && !askedForNotifications &&
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askedForNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else model.download()
    }
    LaunchedEffect(state.pendingInstall) {
        if (state.pendingInstall != null) {
            val ready = model.takeInstallRequest() ?: return@LaunchedEffect
            try {
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", ready)
                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    clipData = ClipData.newRawUri("应用更新", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
                model.showMessage("请在系统界面确认安装。")
            } catch (_: ActivityNotFoundException) {
                model.showMessage("系统暂时无法打开安装界面。")
            } catch (_: SecurityException) {
                model.showMessage("系统限制了安装，可在系统设置中检查授权。")
            }
        }
    }

    val idle = state.running == null
    val canCheck = idle && !state.downloadState.active
    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("应用更新")
            MutedText("当前版本 ${model.installedName}")
            MutedText("下载线路")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UpdateLine.entries.forEach { line ->
                    FilterChip(
                        selected = line == state.line,
                        onClick = { model.selectLine(line) },
                        enabled = canCheck,
                        label = { Text(line.label) },
                    )
                }
            }
            if (state.line == UpdateLine.AUTOMATIC) MutedText("免费加速失败时切换到 GitHub 官方线路。")
            state.checked?.let { result ->
                result.update?.let { update ->
                    Text("可更新到 ${update.tag}", color = Ink, style = MaterialTheme.typography.titleMedium)
                    MutedText("发布信息来自${result.source.label}")
                    if (state.downloadState != UpdateDownloadState.READY) {
                        if (state.downloadState != UpdateDownloadState.IDLE) {
                            UpdateOperationStatus(model, state.downloadState)
                        }
                        when (state.downloadState) {
                            UpdateDownloadState.IDLE -> Primary("下载更新 · ${downloadSize(update.size)}", startDownload, enabled = idle)
                            UpdateDownloadState.QUEUED, UpdateDownloadState.DOWNLOADING -> {
                                OutlinedButton(onClick = model::pauseDownload) { Text("暂停下载") }
                                MutedText("离开此页或切到其他应用，下载会继续。")
                            }
                            UpdateDownloadState.PAUSED -> {
                                Primary("继续下载", model::resumeDownload, enabled = idle)
                            }
                            UpdateDownloadState.FAILED -> {
                                Primary("重试下载", model::retryDownload, enabled = idle)
                            }
                            UpdateDownloadState.READY -> Unit
                        }
                    } else {
                        Primary("安装更新", {
                            if (app.packageManager.canRequestPackageInstalls()) {
                                model.prepareInstall()
                            } else {
                                try {
                                    permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
                                } catch (_: ActivityNotFoundException) {
                                    model.showMessage("请在系统设置中允许从「换一点」安装应用。")
                                } catch (_: SecurityException) {
                                    model.showMessage("请在系统设置中允许从「换一点」安装应用。")
                                }
                            }
                        }, enabled = idle)
                    }
                }
            }
            state.running?.let { operation ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    MutedText(operation)
                }
            }
            state.message?.let { MutedText(it) }
            state.checked?.update?.takeIf { it.notes.isNotBlank() }?.let { update ->
                var expanded by rememberSaveable(update.tag) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起更新内容" else "查看更新内容") }
                if (expanded) MutedText(update.notes)
            }
            OutlinedButton(onClick = model::check, enabled = canCheck) { Text("检查更新") }
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/xiaoyuan1021/try-something-different/releases/latest")))
                } catch (_: ActivityNotFoundException) {
                    model.showMessage("系统暂时无法打开 GitHub 发布页。")
                } catch (_: SecurityException) {
                    model.showMessage("系统限制了浏览器访问。")
                }
            }) { Text("在 GitHub 查看发布") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateOperationStatus(model: UpdateViewModel, phase: UpdateDownloadState) {
    val snapshot by model.progress.collectAsStateWithLifecycle()
    val progress = snapshot?.takeIf { it.total > 0 }
    val step = when {
        phase == UpdateDownloadState.PAUSED -> "已暂停"
        phase == UpdateDownloadState.FAILED -> "下载中断"
        progress == null || phase == UpdateDownloadState.QUEUED -> "正在准备后台下载…"
        progress.stage == DownloadStage.VERIFYING -> "正在校验安装包"
        progress.stage == DownloadStage.DOWNLOADING -> "正在下载"
        progress.attempt > 1 -> "正在重试"
        else -> "正在连接"
    }
    val color = when (phase) {
        UpdateDownloadState.FAILED -> MaterialTheme.colorScheme.error
        UpdateDownloadState.PAUSED -> Muted
        else -> MaterialTheme.colorScheme.primary
    }
    val bar = Modifier.fillMaxWidth().height(8.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(step, Modifier.weight(1f), color = color, style = MaterialTheme.typography.labelLarge)
            if (progress != null) {
                Text("${progress.percent}%", color = color, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (progress == null) {
            if (phase.active) LinearProgressIndicator(modifier = bar, strokeCap = StrokeCap.Round)
            return@Column
        }
        // Reports arrive every 200 ms. Snap immediately on pause, restart or verification.
        val moving = phase == UpdateDownloadState.DOWNLOADING &&
            progress.stage == DownloadStage.DOWNLOADING && progress.bytes in 1L until progress.total
        val fraction by animateFloatAsState(
            targetValue = progress.fraction,
            animationSpec = if (moving) tween(160, easing = LinearEasing) else snap(),
            label = "downloadProgress",
        )
        LinearProgressIndicator(
            progress = { fraction },
            modifier = bar,
            color = color,
            trackColor = color.copy(alpha = .14f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${downloadSize(progress.bytes)} / ${downloadSize(progress.total)}",
                color = Ink, style = MaterialTheme.typography.labelMedium)
            Text(progress.source.label, color = Muted, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private val UpdateLine.label: String
    get() = when (this) {
        UpdateLine.AUTOMATIC -> "自动"
        UpdateLine.MIRROR -> "免费加速"
        UpdateLine.GITHUB -> "GitHub 官方"
    }

private val DownloadSource.label: String
    get() = when (this) {
        DownloadSource.MIRROR -> "免费加速线路"
        DownloadSource.GITHUB -> "GitHub 官方线路"
        DownloadSource.CACHE -> "本地安装包"
    }
