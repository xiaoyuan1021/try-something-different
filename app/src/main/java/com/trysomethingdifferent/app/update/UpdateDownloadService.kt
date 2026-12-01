package com.trysomethingdifferent.app.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.trysomethingdifferent.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class UpdateDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val downloads by lazy { UpdateDownloads.get(this) }
    private var activeStart: String? = null
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "应用更新下载", NotificationManager.IMPORTANCE_LOW))
        scope.launch {
            downloads.state.map(::displayProgress).distinctUntilChanged().collect { progress ->
                if (foreground && progress?.phase?.active == true) notifications.notify(NOTIFICATION, notification(progress))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val taskId = intent?.getStringExtra(TASK_ID)
        activeStart = taskId
        try {
            val initial = notification(displayProgress(downloads.state.value))
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION, initial)
            }
            foreground = true
        } catch (_: IllegalStateException) {
            downloads.stopForSystemLimit(taskId)
            stopSelf(startId)
            return START_NOT_STICKY
        } catch (_: SecurityException) {
            downloads.stopForSystemLimit(taskId)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        scope.launch {
            try {
                if (intent?.action == PAUSE) downloads.pause(taskId).join() else downloads.transfer(taskId)
            } finally {
                if (stopSelfResult(startId)) {
                    foreground = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
        }
        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        downloads.stopForSystemLimit(activeStart)
        foreground = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        foreground = false
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(progress: NotificationProgress?): Notification {
        val view = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(this, 0, view, PendingIntent.FLAG_IMMUTABLE)
        val stage = when (progress?.stage) {
            DownloadStage.CONNECTING -> "正在连接下载线路"
            DownloadStage.DOWNLOADING -> "正在下载 · ${progress.percent}%"
            DownloadStage.VERIFYING -> "正在校验安装包"
            null -> "正在准备下载"
        }
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentTitle(progress?.tag?.let { "换一点 ${it} 更新" } ?: "换一点应用更新")
            .setContentText(stage)
            .setContentIntent(open)
            .setProgress(100, progress?.percent ?: 0, progress?.stage != DownloadStage.DOWNLOADING)
            .apply {
                if (progress?.phase?.active == true) {
                    val pause = Intent(this@UpdateDownloadService, UpdateDownloadService::class.java)
                        .setAction(PAUSE).putExtra(TASK_ID, progress.id)
                    val action = PendingIntent.getService(this@UpdateDownloadService, 1, pause,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                    addAction(Notification.Action.Builder(null, "暂停", action).build())
                }
            }
            .build()
    }

    companion object {
        private const val CHANNEL = "app-update-download"
        private const val NOTIFICATION = 3101
        private const val PAUSE = "com.trysomethingdifferent.app.update.PAUSE"
        internal const val TASK_ID = "updateTaskId"
    }
}

private data class NotificationProgress(val id: String, val tag: String, val phase: UpdateDownloadState, val stage: DownloadStage?, val percent: Int)

private fun displayProgress(snapshot: UpdateDownloadSnapshot): NotificationProgress? = snapshot.task?.let { task ->
    NotificationProgress(task.id, task.update.tag, task.phase, snapshot.progress?.stage, snapshot.progress?.percent ?: 0)
}
