package com.trysomethingdifferent.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.BrowseStatus
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.Feedback
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.SkipReason
import com.trysomethingdifferent.app.outings.OutingGuidePanel

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BrowseScreen(state: AppState, viewModel: AppViewModel) {
    val session = state.session ?: return
    var filtering by rememberSaveable { mutableStateOf(false) }
    var skipping by rememberSaveable { mutableStateOf(false) }
    val card = state.card

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Scene.FOOD, Scene.WEEKEND).forEach { scene ->
                Choice(scene.label(), session.scene == scene, {
                    if (session.scene != scene) viewModel.chooseScene(scene)
                }, Modifier.weight(1f))
            }
            Choice("玩一局", false, viewModel::startGame, Modifier.weight(.79f))
        }
        if (session.scene == Scene.WEEKEND) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Choice("全部目的", session.outingPurpose == null, { viewModel.chooseOutingPurpose(null) })
                OutingPurpose.entries.forEach { purpose ->
                    Choice(purpose.label, session.outingPurpose == purpose, { viewModel.chooseOutingPurpose(purpose) })
                }
            }
        }
        if (!state.needsCity) {
            if (session.scene == Scene.FOOD) FoodFilters(state, session, viewModel, onAdjust = { filtering = true })
            if (session.scene == Scene.WEEKEND) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Novelty.entries.forEach { novelty ->
                    Choice(novelty.label(), session.novelty == novelty, {
                        if (session.novelty != novelty) {
                            viewModel.updateSession(session.minutes, session.budget, session.city, session.district, novelty, session.placeType)
                        }
                    }, Modifier.weight(1f))
                }
            }
            if (card != null && session.scene == Scene.WEEKEND) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    session.city?.takeIf { session.scene == Scene.WEEKEND }?.let { Tag(listOfNotNull(it, session.district).joinToString(" · "), Glyph.Location) }
                    session.minutes?.let { Tag(formatMinutes(it), Glyph.Time) }
                    session.budget?.takeIf { session.scene == Scene.WEEKEND }?.let { Tag("¥$it 以内", Glyph.Money) }
                    session.placeType?.takeIf { session.scene == Scene.WEEKEND }?.let { Tag(it.label()) }
                    Secondary("调整条件", { filtering = true }, glyph = Glyph.Filter)
                }
            }
        }
    }

    when {
        state.needsCity -> EmptyBrowse(
            "你想去哪座城市？",
            state.trialCity?.let { "${it}有随包提供的地点卡。其他城市可以从通用活动开始。" }
                ?: "选个城市，或先浏览通用活动。",
            "选择城市", { filtering = true }, viewModel::useGenericWeekend,
        )
        state.browseStatus == BrowseStatus.EXHAUSTED -> EmptyBrowse(
            "这组建议看完了", "可以从头看一遍，或换个条件再找。", "重新浏览", viewModel::restartBrowse,
            adjust = { filtering = true },
        )
        state.browseStatus == BrowseStatus.EMPTY || card == null -> EmptyBrowse(
            "还没有符合条件的建议",
            if (session.scene == Scene.FOOD) "试试切换品牌、放宽预算和时长，或检查饮食排除项。" else "可以放宽时长、预算或区域，再看看有哪些选择。",
            "调整条件", { filtering = true },
            if (session.scene == Scene.WEEKEND) viewModel::useGenericWeekend else null,
            adjustPreferences = if (session.scene == Scene.FOOD) viewModel::openSettings else null,
        )
        else -> {
            val presented = remember(session.id, card.id) { mutableStateOf(false) }
            RecommendationCard(card, state.reason, Modifier.onGloballyPositioned { coordinates ->
                if (!presented.value && !coordinates.boundsInWindow().isEmpty) {
                    presented.value = true
                    viewModel.presented()
                }
            })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                Primary("就这个", viewModel::accept, Modifier.weight(1f), glyph = Glyph.Check)
                Secondary("换一个", viewModel::nextCard, Modifier.weight(1f), glyph = Glyph.Refresh)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = viewModel::openDetail) { Text(if (card.scene == Scene.WEEKEND) "攻略和交通" else "查看详情") }
                TextButton(onClick = { skipping = true }) { Text("这次不合适") }
            }
        }
    }
    if (filtering) ConditionDialog(
        state = state,
        weekend = session.scene == Scene.WEEKEND,
        initialMinutes = session.minutes,
        initialBudget = session.budget,
        initialCity = session.city,
        initialDistrict = session.district,
        initialNovelty = session.novelty,
        initialPlaceType = session.placeType,
        onDismiss = { filtering = false },
        onSave = { minutes, budget, city, district, novelty, placeType ->
            viewModel.updateSession(minutes, budget, city, district, novelty, placeType)
            filtering = false
        },
    )
    if (skipping) AlertDialog(
        onDismissRequest = { skipping = false },
        title = { Text("这次不合适") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MutedText("选个原因，下次会按这个时段调整建议。")
                SkipReason.entries.forEach { reason ->
                    Secondary(reason.label(), { skipping = false; viewModel.skip(reason) }, Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClick = { skipping = false; viewModel.skip(null) }) { Text("直接换一个") } },
        dismissButton = { TextButton(onClick = { skipping = false }) { Text("取消") } },
    )
}

@Composable
private fun FoodFilters(state: AppState, session: SessionContext, viewModel: AppViewModel, onAdjust: () -> Unit) {
    val category = session.foodCategory ?: FoodCategory.MEAL
    val brands = remember(state.availableItems, category) {
        state.availableItems.filter { it.foodCategory == category }.mapNotNull { it.brand }.distinct()
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FoodCategory.entries.forEach { type ->
            Choice(type.label, category == type, { if (type != category) viewModel.chooseFoodCategory(type) }, Modifier.weight(1f))
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Choice("全部品牌", session.foodBrand == null, { viewModel.chooseFoodBrand(null) })
        for (brand in brands) Choice(brand, session.foodBrand == brand, { viewModel.chooseFoodBrand(brand) })
    }
    val presets = if (category == FoodCategory.MEAL) listOf(15, 25, 40) else listOf(10, 15, 25)
    val customBudget = session.budget?.takeUnless(presets::contains)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Choice("不限预算", session.budget == null, { viewModel.chooseFoodBudget(null) })
            for (budget in listOfNotNull(customBudget) + presets) {
                Choice("¥$budget 以内", session.budget == budget, { viewModel.chooseFoodBudget(budget) })
            }
        }
        IconButton(onClick = onAdjust, modifier = Modifier.semantics { contentDescription = "调整条件" }) {
            Mark(Glyph.Filter, color = Plum)
        }
    }
}

@Composable
private fun EmptyBrowse(
    title: String,
    guidance: String,
    action: String,
    onAction: () -> Unit,
    generic: (() -> Unit)? = null,
    adjust: (() -> Unit)? = null,
    adjustPreferences: (() -> Unit)? = null,
) {
    Panel(color = Lilac) {
        Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Mark(Glyph.Spark, Modifier.size(29.dp), Plum)
            SectionTitle(title)
            MutedText(guidance)
            Primary(action, onAction, glyph = Glyph.Arrow)
            generic?.let { Secondary("查看通用活动", it) }
            adjust?.let { Secondary("调整条件", it, glyph = Glyph.Filter) }
            adjustPreferences?.let { Secondary("修改饮食排除项", it, glyph = Glyph.Settings) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecommendationCard(item: RecommendationItem, reason: String?, modifier: Modifier = Modifier) {
    Panel(modifier, color = item.scene.tint()) {
        Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(listOfNotNull(item.brand, item.foodCategory?.label).joinToString(" · ").ifBlank { item.scene.label() }, Plum)
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(WhitePaper.copy(alpha = .65f)),
                    contentAlignment = Alignment.Center,
                ) { Mark(item.scene.glyph(), Modifier.size(23.dp), Plum) }
            }
            Text(item.title, style = MaterialTheme.typography.headlineMedium, color = Ink)
            Text(item.change, style = MaterialTheme.typography.bodyMedium, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                item.minutes?.let { Tag(formatMinutes(it), Glyph.Time) } ?: Tag("时长待确认", Glyph.Time)
                Tag(if (item.brand != null) "参考 ${item.priceLabel()}" else item.priceLabel(), Glyph.Money)
                Tag(item.primaryTag)
                item.outingPurposes.forEach { Tag(it.label) }
            }
            Panel(color = WhitePaper.copy(alpha = .71f)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Eyebrow("第一步", Plum)
                    Text(item.firstStep, style = MaterialTheme.typography.bodyMedium, color = Ink)
                }
            }
            if (!reason.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mark(Glyph.Spark, Modifier.size(17.dp), Plum)
                    Text(reason, style = MaterialTheme.typography.bodySmall, color = PlumDark)
                }
            }
        }
    }
}

@Composable
internal fun DetailScreen(state: AppState, viewModel: AppViewModel) {
    val item = state.card ?: state.attempt?.item ?: return
    val attempt = state.attempt
    RecommendationCard(item, state.reason)
    MapPanel(item, state.session?.city)

    when (attempt?.status) {
        null -> Primary("就这个", viewModel::accept, Modifier.fillMaxWidth(), glyph = Glyph.Check)
        AttemptStatus.PENDING -> Panel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("已加入想尝试")
                MutedText("体验后可以回来补记，历史里也能找到这张卡。")
                Primary("试了", viewModel::tried, Modifier.fillMaxWidth(), glyph = Glyph.Check)
            }
        }
        AttemptStatus.COMPLETED -> Panel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                SectionTitle("体验怎么样？")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Feedback.entries.forEach { feeling ->
                        Choice(feeling.label(), attempt.feedback == feeling, { viewModel.feedback(feeling) }, Modifier.weight(1f))
                    }
                }
                ShareExperience(item)
            }
        }
    }
    if (item.scene == Scene.WEEKEND) OutingGuidePanel(
        item, state.session?.city, state.session?.district, state.session?.outingPurpose?.label,
    )
}

@Composable
private fun ShareExperience(item: RecommendationItem) {
    val context = LocalContext.current
    var preview by rememberSaveable { mutableStateOf(false) }
    val shareText = if (item.familiarPlaceId == null) "今天有一点不同。我试了「${item.title}」。"
    else "今天有一点不同。我在熟悉的店里试了没点过的一样东西。"
    Secondary("预览分享文字", { preview = true }, glyph = Glyph.Share)
    if (preview) AlertDialog(
        onDismissRequest = { preview = false },
        title = { Text("分享尝试") },
        text = { Text(shareText) },
        confirmButton = {
            TextButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "分享尝试"))
                preview = false
            }) { Text("调用系统分享") }
        },
        dismissButton = { TextButton(onClick = { preview = false }) { Text("取消") } },
    )
}

@Composable
private fun MapPanel(item: RecommendationItem, sessionCity: String?) {
    val context = LocalContext.current
    val verifiedPlace = item.placeName != null || item.city != null
    val genericCity = sessionCity.takeIf { item.scene == Scene.WEEKEND && !verifiedPlace }
    val keyword = item.mapKeyword?.let { listOfNotNull(genericCity, it).joinToString(" ") }
    if (keyword == null && item.placeName == null && item.scene != Scene.WEEKEND) return
    var mapFailed by rememberSaveable { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mark(Glyph.Location, color = Plum)
                Text(item.placeName ?: "地图搜索", style = MaterialTheme.typography.titleMedium, color = Ink)
            }
            val area = listOfNotNull(item.city, item.district, item.placeType?.label()).joinToString(" · ")
            if (area.isNotBlank()) MutedText(area)
            if (item.brand != null) {
                item.menuLabel?.let { MutedText(it) }
                MutedText("参考价格和供应情况以门店点单页为准。")
            }
            if (item.scene == Scene.WEEKEND) {
                MutedText("建议时长为活动停留时间。往返路程与营业状态可在地图查看。")
            }
            if (item.placeName == null && keyword != null) MutedText(keyword)
            if (keyword != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secondary("打开地图", {
                        mapFailed = !openLink(context, "geo:0,0?q=${Uri.encode(keyword)}")
                    }, Modifier.weight(1f), glyph = Glyph.Map)
                    Secondary(if (copied) "已复制" else if (item.placeName != null) "复制地点名" else "复制关键词", {
                        copyText(context, item.placeName ?: keyword)
                        copied = true
                    }, Modifier.weight(1f), glyph = Glyph.Copy)
                }
            } else if (item.placeName != null) {
                Secondary(if (copied) "已复制" else "复制地点名", { copyText(context, item.placeName); copied = true }, glyph = Glyph.Copy)
            } else {
                MutedText("这张建议暂缺地图关键词，可以先从卡片上的第一步开始。")
            }
            item.verifiedOn?.let { verified ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (item.brand == null) "地点核对 $verified" else "菜单核对 $verified", style = MaterialTheme.typography.bodySmall, color = Muted)
                    item.sourceUrl?.let { source ->
                        TextButton(onClick = { mapFailed = !openLink(context, source) }) { Text("查看来源") }
                    }
                }
            }
        }
    }
    if (mapFailed) AlertDialog(
        onDismissRequest = { mapFailed = false },
        title = { Text("暂时打不开外部应用") },
        text = { Text(keyword?.let { "可以复制「$it」，稍后在地图里搜索。" } ?: "可以先在卡片中查看地点和活动信息。") },
        confirmButton = {
            TextButton(onClick = {
                keyword?.let { copyText(context, it); copied = true }
                mapFailed = false
            }) { Text(if (keyword == null) "知道了" else "复制关键词") }
        },
        dismissButton = { if (keyword != null) TextButton(onClick = { mapFailed = false }) { Text("返回") } },
    )
}

private fun openLink(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun copyText(context: Context, value: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("地图关键词", value))
}

private fun RecommendationItem.priceLabel(): String = when {
    minPrice == 0 && maxPrice == 0 -> "免费"
    minPrice != null && maxPrice != null && minPrice == maxPrice -> "约 ¥$minPrice"
    minPrice != null && maxPrice != null -> "¥$minPrice–$maxPrice"
    maxPrice != null -> "预计 ¥$maxPrice 以内"
    minPrice != null -> "¥$minPrice 起"
    else -> "费用待确认"
}

internal fun Scene.label(): String = when (this) {
    Scene.FOOD -> "今天吃什么"
    Scene.WEEKEND -> "周末去哪"
    Scene.GAME -> "玩一局"
}

internal fun Scene.tint(): Color = when (this) {
    Scene.FOOD -> Butter
    Scene.WEEKEND -> Mint
    Scene.GAME -> Lilac
}

internal fun Scene.glyph(): Glyph = when (this) {
    Scene.FOOD -> Glyph.Food
    Scene.WEEKEND -> Glyph.Weekend
    Scene.GAME -> Glyph.Game
}

internal fun Novelty.label(): String = when (this) {
    Novelty.SAFE -> "稳一点"
    Novelty.DIFFERENT -> "换一点"
    Novelty.BOLD -> "大胆一点"
}

internal fun PlaceType.label(): String = when (this) {
    PlaceType.INDOOR -> "室内"
    PlaceType.OUTDOOR -> "室外"
}

internal fun Feedback.label(): String = when (this) {
    Feedback.AGAIN -> "还想再来"
    Feedback.NEUTRAL -> "一般"
    Feedback.DISLIKE -> "不喜欢"
}

private fun SkipReason.label(): String = when (this) {
    SkipReason.FAR -> "太远"
    SkipReason.NO_TIME -> "来不及"
    SkipReason.OVER_BUDGET -> "超预算"
}
