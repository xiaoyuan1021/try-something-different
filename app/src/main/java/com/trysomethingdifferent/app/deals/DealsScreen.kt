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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trysomethingdifferent.app.ui.Butter
import com.trysomethingdifferent.app.ui.Choice
import com.trysomethingdifferent.app.ui.Eyebrow
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Lilac
import com.trysomethingdifferent.app.ui.Mint
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.Primary
import com.trysomethingdifferent.app.ui.SectionTitle
import com.trysomethingdifferent.app.ui.Tag
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException

private enum class DealFilter(val label: String) {
    CLAIMABLE("可参与"), UPCOMING("待开领"), LEADS("仅线索"), CLOSED("领完 / 过期"), PERSONAL("我的记录"), ALL("全部"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DealsScreen() {
    val context = LocalContext.current
    val store = remember(context.applicationContext) { DealStore(context.applicationContext) }
    val collection by store.collection.collectAsStateWithLifecycle(initialValue = null)
    val jobScope = rememberCoroutineScope()
    var bundled by remember { mutableStateOf<List<Deal>?>(null) }
    var bundleError by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(ZonedDateTime.now(chinaBenefitZone)) }
    var filter by rememberSaveable { mutableStateOf(DealFilter.CLAIMABLE) }
    var kind by rememberSaveable { mutableStateOf<DealKind?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var linkToCopy by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var sourceNotice by remember { mutableStateOf<String?>(null) }

    suspend fun refresh(items: List<Deal>, manual: Boolean) {
        if (updating) return
        updating = true
        sourceNotice = null
        try {
            val result = store.refreshBenefits(items, manual) ?: return
            bundled = result.deals
            sourceNotice = when (result.checked) {
                0 -> "暂时无法读取来源，显示已取得的活动。"
                result.total -> if (result.added > 0) "已读取 ${result.checked} 个来源，新增 ${result.added} 条活动。" else "已读取 ${result.checked} 个活动来源。"
                else -> "已读取 ${result.checked}/${result.total} 个来源，其余沿用已有记录。"
            }
        } catch (_: IOException) {
            sourceNotice = "刷新失败，继续显示上次记录。"
        } catch (_: JSONException) {
            sourceNotice = "来源格式暂时无法读取，继续显示上次记录。"
        } finally {
            updating = false
        }
    }

    LaunchedEffect(store) {
        val local = try {
            store.bundled()
        } catch (_: IOException) {
            bundleError = true
            emptyList()
        } catch (_: JSONException) {
            bundleError = true
            emptyList()
        }
        bundled = local
        refresh(local, manual = false)
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(chinaBenefitZone)
            delay(30_000)
        }
    }

    fun write(update: suspend () -> Unit, onSuccess: () -> Unit = {}) {
        if (busy || collection == null || collection?.readFailed == true) return
        busy = true
        notice = null
        jobScope.launch {
            try {
                update()
                onSuccess()
            } catch (_: IOException) {
                notice = "保存失败，请稍后再试。"
            } finally {
                busy = false
            }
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

    val current = collection ?: DealCollection()
    val todayDate = now.toLocalDate()
    val time = now.toLocalTime()
    val allDeals = current.personal + bundled.orEmpty()
    val missingFavorites = current.saved.size - allDeals.count { it.id in current.saved }
    val visible = remember(allDeals, query, filter, kind, favoritesOnly, todayDate, time, current.saved) {
        val terms = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        allDeals.filter { deal ->
            val saved = deal.id in current.saved
            val status = deal.statusAt(todayDate, time)
            (!favoritesOnly || saved) && (kind == null || deal.kind == kind) && terms.all(deal::matches) &&
                when (filter) {
                    DealFilter.CLAIMABLE -> status == DealStatus.CLAIMABLE
                    DealFilter.UPCOMING -> status == DealStatus.UPCOMING
                    DealFilter.LEADS -> status == DealStatus.LEAD
                    DealFilter.CLOSED -> status == DealStatus.SOLD_OUT || status == DealStatus.EXPIRED
                    DealFilter.PERSONAL -> status == DealStatus.PERSONAL
                    DealFilter.ALL -> favoritesOnly || (status != DealStatus.SOLD_OUT && status != DealStatus.EXPIRED)
                }
        }.sortedWith(compareBy({ it.statusAt(todayDate, time).ordinal }, { it.schedule.end ?: LocalDate.MAX }, { it.kind.ordinal }))
    }
    var limit by remember(filter, kind, query, favoritesOnly) { mutableIntStateOf(12) }

    Panel(color = Butter) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Eyebrow("${todayDate.monthValue}月${todayDate.dayOfMonth}日 · ${weekDayLabel(todayDate.dayOfWeek.value)}")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("羊毛清单", Modifier.weight(1f))
                Primary(
                    "记一条", { editId = PERSONAL_PREFIX + UUID.randomUUID() },
                    enabled = collection != null && !current.readFailed && !busy,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MutedText(sourceNotice ?: "饮品免单、买赠与优惠券", Modifier.weight(1f))
                TextButton(
                    onClick = { bundled?.let { items -> jobScope.launch { refresh(items, manual = true) } } },
                    enabled = bundled != null && !updating && !bundleError,
                ) { Text(if (updating) "搜集中" else "搜集优惠") }
            }
        }
    }
    OutlinedTextField(
        value = query,
        onValueChange = {
            if (query.isBlank() && it.isNotBlank()) filter = DealFilter.ALL
            query = it.take(80)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("搜索品牌、优惠或门店") },
        singleLine = true,
        trailingIcon = if (query.isNotBlank()) {
            { TextButton(onClick = { query = "" }) { Text("清空") } }
        } else null,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            DealFilter.entries.forEach { entry -> Choice(entry.label, filter == entry, { filter = entry }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Choice("不限类型", kind == null, { kind = null })
            DealKind.entries.filter { it != DealKind.OTHER }.forEach { value ->
                Choice(value.label, kind == value, { kind = value })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            MutedText("${visible.size} 条优惠")
            Choice(if (favoritesOnly) "已收藏" else "只看收藏", favoritesOnly, {
                favoritesOnly = !favoritesOnly
                if (favoritesOnly) {
                    filter = DealFilter.ALL
                    kind = null
                }
            })
        }
    }
    if (bundleError) MutedText("暂时无法读取内置优惠。")
    if (current.readFailed) MutedText("暂时无法读取本机记录，重新打开此页面可重试。")
    if (notice != null) MutedText(notice.orEmpty())
    if (favoritesOnly && missingFavorites > 0 && query.isBlank()) {
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                SectionTitle("旧版收藏 $missingFavorites 条")
                MutedText("收藏记录已保留，原活动详情目前无法展示。")
            }
        }
    }

    when {
        collection == null || bundled == null -> CircularProgressIndicator(Modifier.padding(8.dp))
        visible.isEmpty() -> Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                SectionTitle(if (favoritesOnly && current.saved.isEmpty()) "这里还没有收藏" else "暂时没有符合条件的优惠")
                if (filter != DealFilter.ALL || kind != null || query.isNotBlank()) {
                    TextButton(onClick = { filter = DealFilter.ALL; kind = null; query = "" }) { Text("清除筛选") }
                }
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            visible.take(limit).forEach { deal ->
                key(deal.id) {
                    DealCard(
                        deal, todayDate, time, deal.id in current.saved, !current.readFailed && !busy,
                        onSave = { write({ store.toggleSaved(deal.id) }) },
                        onEdit = { editId = deal.id },
                        onDelete = { deleteId = deal.id },
                        onOpen = ::open,
                    )
                }
            }
            if (visible.size > limit) TextButton(onClick = { limit += 12 }) { Text("查看更多") }
        }
    }

    editId?.takeIf { collection != null }?.let { id ->
        key(id) {
            DealEditor(
                id = id,
                existing = current.personal.firstOrNull { it.id == id },
                busy = busy,
                onDismiss = { if (!busy) editId = null },
                onSave = { deal -> write({ store.save(deal) }) {
                    editId = null
                    filter = DealFilter.PERSONAL
                    kind = null
                    favoritesOnly = false
                    query = ""
                    notice = "已保存到本机"
                } },
                error = notice,
            )
        }
    }
    deleteId?.takeIf { collection != null }?.let { id ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleteId = null },
            title = { Text("删除这条记录？") },
            text = {
                Column {
                    Text("记录和对应的收藏都会从本机移除。")
                    notice?.let { Text(it) }
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                write({ store.delete(id) }) { deleteId = null; notice = "已删除" }
            }) { Text("删除") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { deleteId = null }) { Text("取消") } },
        )
    }
    linkToCopy?.let { url ->
        AlertDialog(
            onDismissRequest = { linkToCopy = null },
            title = { Text("暂时无法打开链接") },
            text = { Text("可以复制链接后在浏览器里打开。") },
            confirmButton = { TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("优惠链接", url))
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
    deal: Deal,
    today: LocalDate,
    time: LocalTime,
    saved: Boolean,
    enabled: Boolean,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val status = deal.statusAt(today, time)
    val ended = status == DealStatus.EXPIRED || status == DealStatus.SOLD_OUT
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Tag(status.label, color = when (status) {
                    DealStatus.CLAIMABLE -> Mint
                    DealStatus.SOLD_OUT, DealStatus.EXPIRED, DealStatus.LEAD -> Butter
                    else -> Lilac
                })
                if (deal.kind != DealKind.OTHER) Tag(deal.kind.label)
                if (deal.schedule.rhythm != DealRhythm.UNSCHEDULED) Tag(deal.schedule.label(), Glyph.Time, Lilac)
            }
            Eyebrow(deal.brand)
            SectionTitle(deal.title)
            if (deal.benefit.isNotBlank()) {
                Text(deal.benefit, style = MaterialTheme.typography.bodyLarge, color = Ink)
            }
            if (deal.eligibility.isNotBlank()) {
                Eyebrow("领取条件")
                Text(deal.eligibility, style = MaterialTheme.typography.bodyMedium, color = Ink)
            }
            if (deal.scope.isNotBlank()) MutedText("适用范围  ${deal.scope}")
            if (deal.claimChannel.isNotBlank()) MutedText("领取渠道  ${deal.claimChannel}")
            if (deal.steps.isNotEmpty()) {
                Eyebrow("领取步骤")
                deal.steps.forEachIndexed { index, step -> MutedText("${index + 1}. $step") }
            }
            if (deal.details.isNotBlank()) Text(deal.details, style = MaterialTheme.typography.bodyMedium, color = Ink)
            if (deal.evidence != DealEvidence.PERSONAL) MutedText(listOfNotNull(
                deal.sourceLabel.ifBlank { deal.evidence.label },
                deal.checkedOn?.let { if (deal.collector == "community") "线索发布 $it" else "记录日期 $it" },
            ).joinToString(" · "))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onSave, enabled = enabled) { Text(if (saved) "取消收藏" else "收藏") }
                deal.channelUrl?.takeIf { !ended }?.let { url ->
                    val text = when (deal.evidence) {
                        DealEvidence.OFFICIAL -> if (status == DealStatus.UPCOMING) "查看开领规则" else "打开领取渠道"
                        DealEvidence.REFERENCE -> "去官方核对"
                        DealEvidence.PERSONAL -> "打开链接"
                    }
                    TextButton(onClick = { onOpen(url) }) { Text(text) }
                }
                deal.sourceUrl?.takeIf { ended || it != deal.channelUrl }?.let { url ->
                    TextButton(onClick = { onOpen(url) }) { Text("查看来源") }
                }
                if (deal.evidence == DealEvidence.PERSONAL) {
                    TextButton(onClick = onEdit, enabled = enabled) { Text("编辑") }
                    TextButton(onClick = onDelete, enabled = enabled) { Text("删除") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DealEditor(
    id: String,
    existing: Deal?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Deal) -> Unit,
    error: String?,
) {
    var brand by rememberSaveable { mutableStateOf(existing?.brand.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var details by rememberSaveable { mutableStateOf(existing?.details.orEmpty()) }
    var link by rememberSaveable { mutableStateOf(existing?.channelUrl.orEmpty()) }
    var rhythm by rememberSaveable { mutableStateOf(existing?.schedule?.rhythm ?: DealRhythm.UNSCHEDULED) }
    var days by rememberSaveable { mutableIntStateOf(existing?.schedule?.weekDays.orEmpty().sumOf { 1 shl (it - 1) }) }
    var monthDay by rememberSaveable { mutableStateOf(existing?.schedule?.monthDay?.toString().orEmpty()) }
    var start by rememberSaveable { mutableStateOf(existing?.schedule?.start?.toString().orEmpty()) }
    var end by rememberSaveable { mutableStateOf(existing?.schedule?.end?.toString().orEmpty()) }
    val parsedStart = dateOrNull(start.trim())
    val parsedEnd = if (end.isBlank()) parsedStart else dateOrNull(end.trim())
    val parsedMonthDay = monthDay.toIntOrNull()?.takeIf { it in 1..31 }
    val parsedLink = dealHttpsUrl(link)
    val schedule = when (rhythm) {
        DealRhythm.WEEKLY -> DealSchedule(rhythm, weekDays = (1..7).filterTo(linkedSetOf()) { days and (1 shl (it - 1)) != 0 }).takeIf { days != 0 }
        DealRhythm.MONTHLY -> parsedMonthDay?.let { DealSchedule(rhythm, monthDay = it) }
        DealRhythm.DATE_RANGE -> if (parsedStart != null && parsedEnd != null && parsedEnd >= parsedStart) {
            DealSchedule(rhythm, start = parsedStart, end = parsedEnd)
        } else null
        DealRhythm.UNSCHEDULED -> DealSchedule()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "记一条优惠" else "编辑优惠") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(brand, { brand = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("品牌或店名") }, singleLine = true)
                OutlinedTextField(title, { title = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("优惠名称") }, singleLine = true)
                OutlinedTextField(details, { details = it.take(360) }, Modifier.fillMaxWidth(), label = { Text("优惠说明（选填）") }, maxLines = 4)
                Eyebrow("时间安排")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DealRhythm.entries.forEach { value -> Choice(value.label, value == rhythm, { rhythm = value }) }
                }
                when (rhythm) {
                    DealRhythm.WEEKLY -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..7).forEach { day ->
                            val bit = 1 shl (day - 1)
                            Choice(weekDayLabel(day), days and bit != 0, { days = days xor bit })
                        }
                    }
                    DealRhythm.MONTHLY -> OutlinedTextField(
                        monthDay, { monthDay = it.filter { c -> c in '0'..'9' }.take(2) }, Modifier.fillMaxWidth(),
                        label = { Text("每月几日（1–31）") }, singleLine = true,
                        isError = monthDay.isNotBlank() && parsedMonthDay == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    DealRhythm.DATE_RANGE -> {
                        OutlinedTextField(start, { start = it.take(10) }, Modifier.fillMaxWidth(),
                            label = { Text("开始日期（年-月-日）") }, singleLine = true, isError = start.isNotBlank() && parsedStart == null)
                        OutlinedTextField(end, { end = it.take(10) }, Modifier.fillMaxWidth(),
                            label = { Text("结束日期（单日可留空）") }, singleLine = true, isError = end.isNotBlank() && schedule == null)
                    }
                    DealRhythm.UNSCHEDULED -> Unit
                }
                OutlinedTextField(
                    link, { link = it.take(2048) }, Modifier.fillMaxWidth(), label = { Text("HTTPS 链接（选填）") },
                    singleLine = true, isError = link.isNotBlank() && parsedLink == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                error?.takeIf { it.contains("失败") }?.let { MutedText(it) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && brand.isNotBlank() && title.isNotBlank() && schedule != null && (link.isBlank() || parsedLink != null),
                onClick = {
                    val selectedSchedule = schedule ?: return@TextButton
                    onSave(Deal(id, brand.trim(), title.trim(), details.trim(), selectedSchedule, DealEvidence.PERSONAL, channelUrl = parsedLink))
                },
            ) { Text("保存") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } },
    )
}
