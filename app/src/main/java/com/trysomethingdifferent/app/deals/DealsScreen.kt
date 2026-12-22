package com.trysomethingdifferent.app.deals

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trysomethingdifferent.app.ui.Choice
import com.trysomethingdifferent.app.ui.CollectionList
import com.trysomethingdifferent.app.ui.CollectionMessage
import com.trysomethingdifferent.app.ui.CollectionSearch
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Mark
import com.trysomethingdifferent.app.ui.Muted
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Forest
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DealsScreen() {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val store = remember(context.applicationContext) { DealStore(context.applicationContext) }
    val collection by store.collection.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var snapshot by remember { mutableStateOf<RadarSnapshot?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshFailed by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Instant.now()) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var mode by rememberSaveable { mutableStateOf<ObtainMode?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var linkToCopy by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    suspend fun refresh(manual: Boolean) {
        if (refreshing) return
        refreshing = true
        refreshFailed = false
        try {
            snapshot = store.refresh(manual)
            now = Instant.now()
        } catch (_: IOException) {
            refreshFailed = true
        } catch (_: JSONException) {
            refreshFailed = true
        } finally {
            refreshing = false
        }
    }

    LaunchedEffect(store) {
        snapshot = store.local()
        initialized = true
        if (snapshot?.needsRefresh(Instant.now()) != false) refresh(manual = false)
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = Instant.now()
        }
    }

    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            linkToCopy = url
        } catch (_: SecurityException) {
            linkToCopy = url
        }
    }

    fun copy(label: String, value: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        // Android 13 and later show their own clipboard confirmation.
        if (Build.VERSION.SDK_INT < 33) scope.launch { messages.showSnackbar("已复制$label") }
    }

    fun toggleSaved(deal: Deal) {
        if (saving) return
        val removing = collection?.saved?.containsKey(deal.id) == true
        messages.currentSnackbarData?.dismiss()
        saving = true
        scope.launch {
            val error = try {
                store.toggleSaved(deal)
                null
            } catch (_: IOException) {
                "收藏保存失败，请重试。"
            } catch (_: JSONException) {
                "暂时无法读取本机收藏。"
            } finally {
                saving = false
            }
            if (error != null) {
                messages.showSnackbar(error)
            } else if (removing) {
                val result = messages.showSnackbar("已取消收藏", actionLabel = "撤销", duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed && collection?.saved?.containsKey(deal.id) == false) {
                    toggleSaved(deal)
                }
            }
        }
    }

    fun resetSearch() {
        focus.clearFocus()
        category = null
        mode = null
        query = ""
        listState.requestScrollToItem(0)
    }

    val filtering = query.isNotEmpty() || category != null || mode != null
    BackHandler(enabled = filtering || favoritesOnly) {
        if (!filtering) favoritesOnly = false
        resetSearch()
    }

    // Keep the saved list position intact until the local snapshot and bookmarks are ready.
    val current = collection
    if (!initialized || current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val directory = snapshot?.directory ?: RadarDirectory()
    val all = snapshot?.items.orEmpty()
    val candidates = remember(all, current.saved, favoritesOnly, now) {
        radarCandidates(all, current.saved, favoritesOnly, now)
    }
    val searched = remember(candidates, query, directory) { searchRadarDeals(candidates, query, directory) }
    val results = remember(searched, category, mode) { RadarResults(searched, category, mode) }
    val feedIds = remember(all) { all.mapTo(mutableSetOf(), Deal::id) }

    Box(Modifier.fillMaxSize()) {
        CollectionList(listState) {
            item(key = "controls") {
                Column {
                    CollectionSearch(query, "搜索福利、来源或兑换码") {
                        query = it
                        listState.requestScrollToItem(0)
                    }
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryPicker(category, results.categoryCounts, directory) {
                            category = it
                            listState.requestScrollToItem(0)
                        }
                        ObtainPicker(mode, results.modeCounts) {
                            mode = it
                            listState.requestScrollToItem(0)
                        }
                        Choice("只看收藏", favoritesOnly, {
                            focus.clearFocus()
                            favoritesOnly = !favoritesOnly
                            listState.requestScrollToItem(0)
                        })
                    }
                    SyncStatus(results.matches.size, snapshot, refreshing, refreshFailed) {
                        scope.launch { refresh(manual = true) }
                    }
                    if (current.readFailed) MutedText("暂时无法读取本机收藏。")
                }
            }
            when {
                snapshot == null && refreshing && !favoritesOnly -> item { MutedText("正在加载福利…") }
                results.matches.isNotEmpty() -> items(results.matches, key = Deal::id) { deal ->
                    DealCard(
                        deal, directory, deal.id in current.saved, deal.id !in feedIds, now,
                        canSave = !current.readFailed && !saving,
                        onOpen = { open(deal.url) },
                        onSave = { toggleSaved(deal) },
                        onCopyCode = { copy("兑换码", it) },
                    )
                }
                filtering -> item {
                    CollectionMessage(
                        "没有符合筛选条件的福利", "试试其他关键词，或放宽分类和领取方式。",
                        "清空筛选", ::resetSearch,
                    )
                }
                favoritesOnly -> item {
                    CollectionMessage(
                        if (current.readFailed) "无法读取收藏" else "暂无收藏",
                        if (current.readFailed) "请稍后再试。" else "轻点福利右上角的书签，离线时也能在这里找到它。",
                        "浏览全部福利", { favoritesOnly = false },
                    ) { Mark(Glyph.Bookmark, Modifier.size(42.dp), Forest) }
                }
                else -> item {
                    CollectionMessage(
                        if (snapshot == null) "暂时无法加载福利" else "暂时没有可领取的福利",
                        "检查网络后刷新，或切换到收藏查看保存的内容。",
                        "刷新福利", { scope.launch { refresh(manual = true) } },
                    ) { Mark(Glyph.Ticket, Modifier.size(42.dp), Forest) }
                }
            }
        }
        SnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
    }

    linkToCopy?.let { url ->
        AlertDialog(
            onDismissRequest = { linkToCopy = null },
            title = { Text("暂时无法打开原文") },
            text = { Text("可以复制链接后在浏览器里打开。") },
            confirmButton = { TextButton(onClick = {
                copy("福利原文链接", url)
                linkToCopy = null
            }) { Text("复制链接") } },
            dismissButton = { TextButton(onClick = { linkToCopy = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun SyncStatus(
    count: Int,
    snapshot: RadarSnapshot?,
    refreshing: Boolean,
    failed: Boolean,
    onRefresh: () -> Unit,
) {
    val label = when {
        snapshot == null -> "资源雷达"
        snapshot.bundled -> "随包快照"
        else -> "上次同步"
    }
    val time = snapshot?.let { "  ${localDateTime.format(it.fetchedAt)}" }.orEmpty()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$count 条", style = MaterialTheme.typography.labelLarge, color = Ink)
        Column(Modifier.weight(1f)) {
            Text(label + time, style = MaterialTheme.typography.bodySmall, color = Muted)
            if (failed) {
                Text(
                    if (snapshot == null) "同步失败，请重试" else "同步失败，正在显示本地内容",
                    style = MaterialTheme.typography.bodySmall, color = Muted,
                )
            }
        }
        IconButton(
            onClick = onRefresh,
            enabled = !refreshing,
            modifier = Modifier.semantics { contentDescription = if (refreshing) "同步中" else "刷新福利" },
        ) {
            if (refreshing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Mark(Glyph.Refresh, color = Forest)
        }
    }
}
