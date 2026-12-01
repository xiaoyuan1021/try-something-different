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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.trysomethingdifferent.app.ui.SectionTitle
import com.trysomethingdifferent.app.ui.Tag
import java.io.IOException
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException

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
    var category by rememberSaveable { mutableStateOf<DealCategory?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var linkToCopy by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var sourceNotice by remember { mutableStateOf<String?>(null) }

    suspend fun refresh(manual: Boolean) {
        if (updating) return
        updating = true
        sourceNotice = null
        try {
            val result = store.refreshBenefits(manual) ?: return
            bundled = result.deals
            sourceNotice = when {
                result.total == 0 -> "当前没有待核对的官方活动。"
                result.checked == 0 -> "暂时无法读取官方来源，沿用已核实的活动规则和日期。"
                result.unconfirmed > 0 -> "已核对 ${result.checked}/${result.total} 个来源，${result.unconfirmed} 条活动暂未确认。"
                result.checked < result.total -> "已核对 ${result.checked}/${result.total} 个来源，其余沿用已核实规则。"
                else -> "已核对 ${result.checked} 个官方来源。"
            }
        } catch (_: IOException) {
            sourceNotice = "刷新失败，沿用已核实的活动规则和日期。"
        } catch (_: JSONException) {
            sourceNotice = "官方资料暂时无法读取，沿用已核实规则。"
        } finally {
            updating = false
        }
    }

    LaunchedEffect(store) {
        bundled = try {
            store.bundled()
        } catch (_: IOException) {
            bundleError = true
            emptyList()
        } catch (_: JSONException) {
            bundleError = true
            emptyList()
        }
        if (!bundleError) refresh(manual = false)
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(chinaBenefitZone)
            delay(30_000)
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
    val day = now.toLocalDate()
    val time = now.toLocalTime()
    val matches = remember(bundled, category, query, favoritesOnly, current.saved, day, time) {
        selectPublicDeals(bundled.orEmpty(), category, query, if (favoritesOnly) current.saved else null, day, time)
    }
    val emptyCategory = category

    Panel(color = Butter) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Eyebrow("${day.monthValue}月${day.dayOfMonth}日 · ${weekDayLabel(day.dayOfWeek.value)}")
            SectionTitle("羊毛清单")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MutedText(sourceNotice ?: "活动条件和领取方式均可查看官方规则。", Modifier.weight(1f))
                TextButton(
                    onClick = { jobScope.launch { refresh(manual = true) } },
                    enabled = bundled != null && !updating && !bundleError,
                ) { Text(if (updating) "核对中" else "刷新活动") }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Choice("全部", category == null, { category = null })
        DealCategory.entries.forEach { entry -> Choice(entry.label, category == entry, { category = entry }) }
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it.take(80) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("搜索品牌、活动或领取方式") },
        singleLine = true,
        trailingIcon = if (query.isNotBlank()) {
            { TextButton(onClick = { query = "" }) { Text("清空") } }
        } else null,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        MutedText("${matches.size} 条活动")
        Choice(if (favoritesOnly) "已收藏" else "只看收藏", favoritesOnly, { favoritesOnly = !favoritesOnly })
    }
    if (current.readFailed) MutedText("暂时无法读取本机收藏，重新打开此页面可重试。")
    notice?.let { MutedText(it) }

    when {
        bundled == null -> CircularProgressIndicator(Modifier.padding(8.dp))
        bundleError || matches.isEmpty() -> Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                SectionTitle(when {
                    bundleError -> "暂时无法读取活动"
                    favoritesOnly -> "暂无符合条件的收藏"
                    query.isNotBlank() -> "未找到匹配的活动"
                    emptyCategory != null -> "暂无已核实的${emptyCategory.label}"
                    else -> "暂无已核实的活动"
                })
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            matches.forEach { deal ->
                key(deal.id) {
                    DealCard(deal, deal.statusAt(day, time), deal.id in current.saved,
                        collection != null && !current.readFailed && !saving,
                        onSave = {
                            if (!saving) {
                                saving = true
                                notice = null
                                jobScope.launch {
                                    try {
                                        store.toggleSaved(deal.id)
                                    } catch (_: IOException) {
                                        notice = "收藏保存失败，请稍后重试。"
                                    } catch (_: JSONException) {
                                        notice = "暂时无法读取本机收藏。"
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        },
                        onOpen = ::open,
                    )
                }
            }
        }
    }
    linkToCopy?.let { url ->
        AlertDialog(
            onDismissRequest = { linkToCopy = null },
            title = { Text("暂时无法打开链接") },
            text = { Text("可以复制链接后在浏览器里打开。") },
            confirmButton = { TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("官方活动链接", url))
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
    status: DealStatus,
    saved: Boolean,
    enabled: Boolean,
    onSave: () -> Unit,
    onOpen: (String) -> Unit,
) {
    var expanded by rememberSaveable(deal.id) { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Tag(status.label, color = if (status == DealStatus.CLAIMABLE) Mint else Lilac)
                deal.category?.let { Tag(it.label) }
                if (deal.schedule.rhythm != DealRhythm.UNSCHEDULED) Tag(deal.schedule.label(), Glyph.Time, Lilac)
            }
            Eyebrow(deal.brand)
            SectionTitle(deal.title)
            Text(deal.benefit, style = MaterialTheme.typography.bodyLarge, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起详情" else "活动详情") }
                TextButton(onClick = onSave, enabled = enabled) { Text(if (saved) "取消收藏" else "收藏") }
            }
            if (expanded) {
                Eyebrow("参加条件")
                Text(deal.eligibility, style = MaterialTheme.typography.bodyMedium, color = Ink)
                if (deal.scope.isNotBlank()) MutedText("适用范围  ${deal.scope}")
                MutedText("参与渠道  ${deal.claimChannel}")
                if (deal.details.isNotBlank()) Text(deal.details, style = MaterialTheme.typography.bodyMedium, color = Ink)
                Eyebrow("操作步骤")
                deal.steps.forEachIndexed { index, step -> MutedText("${index + 1}. $step") }
                MutedText(listOfNotNull(deal.sourceLabel, deal.checkedOn?.let { "核实于 $it" }).joinToString(" · "))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    deal.sourceUrl?.let { url -> TextButton(onClick = { onOpen(url) }) { Text("查看官方规则") } }
                    deal.channelUrl?.takeIf { it != deal.sourceUrl }?.let { url ->
                        TextButton(onClick = { onOpen(url) }) { Text("打开官方入口") }
                    }
                }
            }
        }
    }
}
