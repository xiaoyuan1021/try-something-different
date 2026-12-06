package com.trysomethingdifferent.app.deals

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trysomethingdifferent.app.ui.Butter
import com.trysomethingdifferent.app.ui.Choice
import com.trysomethingdifferent.app.ui.Eyebrow
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Lilac
import com.trysomethingdifferent.app.ui.Mint
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.SectionTitle
import com.trysomethingdifferent.app.ui.Tag
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException

private val localDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DealsScreen() {
    val context = LocalContext.current
    val store = remember(context.applicationContext) { DealStore(context.applicationContext) }
    val collection by store.collection.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<RadarSnapshot?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshFailed by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Instant.now()) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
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

    val directory = snapshot?.directory ?: RadarDirectory()
    val current = collection ?: DealCollection()
    val all = snapshot?.items.orEmpty()
    val candidates = remember(all, current.saved, favoritesOnly, now) {
        radarCandidates(all, current.saved, favoritesOnly, now)
    }
    val searched = remember(candidates, query, directory) { searchRadarDeals(candidates, query, directory) }
    val counts = remember(searched) { searched.groupingBy(Deal::category).eachCount() }
    val matches = remember(searched, category) {
        if (category == null) searched else searched.filter { it.category == category }
    }
    val feedIds = remember(all) { all.mapTo(mutableSetOf(), Deal::id) }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(color = Butter) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Eyebrow("Freebie Radar")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("近期福利", Modifier.weight(1f))
                        TextButton(onClick = { scope.launch { refresh(manual = true) } }, enabled = initialized && !refreshing) {
                            Text(if (refreshing) "同步中" else "刷新福利")
                        }
                    }
                    snapshot?.let {
                        val label = if (it.bundled) "随包快照" else "上次同步"
                        MutedText("$label  ${localDateTime.format(it.fetchedAt)}")
                    }
                    if (refreshFailed) MutedText(if (snapshot == null) "连接资源雷达失败，请重试。" else "连接资源雷达失败，正在显示本地快照。")
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(80) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("搜索福利、来源或兑换码") }, singleLine = true,
                    trailingIcon = if (query.isNotEmpty()) {
                        { TextButton(onClick = { query = "" }) { Text("清空") } }
                    } else null,
                )
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    CategoryPicker(category, counts, directory) { category = it }
                    Choice("只看收藏", favoritesOnly, { favoritesOnly = !favoritesOnly })
                    MutedText("${matches.size} 条")
                }
                if (current.readFailed) MutedText("暂时无法读取本机收藏。")
                notice?.let { MutedText(it) }
            }
        }
        when {
            !initialized || (snapshot == null && refreshing && !favoritesOnly) -> item {
                CircularProgressIndicator(Modifier.padding(8.dp))
            }
            matches.isEmpty() -> item {
                Panel {
                    MutedText(when {
                        query.isNotBlank() || category != null -> "没有符合筛选条件的福利"
                        favoritesOnly -> "暂无收藏"
                        snapshot == null -> "暂时无法加载福利"
                        else -> "当前没有可展示的福利"
                    }, Modifier.padding(16.dp))
                }
            }
            else -> items(matches, key = Deal::id) { deal ->
                DealCard(
                    deal, directory, deal.id in current.saved, deal.id !in feedIds, now,
                    canSave = collection != null && !current.readFailed && !saving,
                    onOpen = { open(deal.url) },
                    onSave = {
                        if (!saving) {
                            saving = true
                            notice = null
                            scope.launch {
                                try {
                                    store.toggleSaved(deal)
                                } catch (_: IOException) {
                                    notice = "收藏保存失败，请重试。"
                                } catch (_: JSONException) {
                                    notice = "暂时无法读取本机收藏。"
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    },
                )
            }
        }
    }
    linkToCopy?.let { url ->
        AlertDialog(
            onDismissRequest = { linkToCopy = null },
            title = { Text("暂时无法打开原文") },
            text = { Text("可以复制链接后在浏览器里打开。") },
            confirmButton = { TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("福利原文", url))
                linkToCopy = null
                notice = "已复制链接"
            }) { Text("复制链接") } },
            dismissButton = { TextButton(onClick = { linkToCopy = null }) { Text("关闭") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DealCard(
    deal: Deal, directory: RadarDirectory, saved: Boolean, archived: Boolean, now: Instant,
    canSave: Boolean, onOpen: () -> Unit, onSave: () -> Unit,
) {
    var expanded by rememberSaveable(deal.id) { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow(directory.source(deal))
            SectionTitle(deal.title)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Tag(directory.category(deal.category), color = Lilac)
                Tag(deal.obtain.label, color = Mint)
                when {
                    deal.expiredAt(now) -> Tag("已过期")
                    archived -> Tag("历史收藏")
                    deal.publishedAt < now.minus(Duration.ofDays(7)) -> Tag("时效待确认")
                }
            }
            if (deal.summary.isNotBlank()) {
                Text(deal.summary, style = MaterialTheme.typography.bodyMedium, color = Ink,
                    maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
            }
            if (expanded) {
                MutedText("发布于 ${localDateTime.format(deal.publishedAt)}")
                deal.expiresAt?.let { MutedText("截止于 ${localDateTime.format(it)}") }
                if (deal.codes.isNotEmpty()) SelectionContainer { Text("兑换码  ${deal.codes.joinToString("、")}") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpen) { Text("查看原文") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起详情" else "资源详情") }
                TextButton(onClick = onSave, enabled = canSave) { Text(if (saved) "取消收藏" else "收藏") }
            }
        }
    }
}
