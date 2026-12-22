package com.trysomethingdifferent.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.Feedback
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SkipReason
import com.trysomethingdifferent.app.outings.OutingGuide
import com.trysomethingdifferent.app.outings.OutingGuidePanel
import com.trysomethingdifferent.app.outings.OutingPhoto
import com.trysomethingdifferent.app.outings.OutingPhotoSwitcher
import com.trysomethingdifferent.app.outings.rememberOutingGuide

@Composable
internal fun RejectDialog(onDismiss: () -> Unit, onReject: (SkipReason?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("这次不合适") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MutedText("选个原因，下次会按这个时段调整建议。")
                SkipReason.entries.forEach { reason ->
                    Secondary(reason.label(), { onDismiss(); onReject(reason) }, Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onReject(null) }) { Text("跳过") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun OutingPhotoCredit(photo: OutingPhoto) {
    val context = LocalContext.current
    var showing by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { showing = true }) { Text("照片来源与许可") }
    if (showing) AlertDialog(
        onDismissRequest = { showing = false },
        title = { Text("照片来源与许可") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(photo.caption)
                MutedText("${photo.originalTitle} · ${photo.author}")
                MutedText("随包照片已压缩，显示时可能裁切。")
                TextButton(onClick = {
                    if (!openLink(context, photo.source)) copyText(context, photo.source, "照片来源")
                }) { Text("查看原图") }
                TextButton(onClick = {
                    if (!openLink(context, photo.licenseUrl)) copyText(context, photo.licenseUrl, "照片许可")
                }) { Text(photo.license) }
            }
        },
        confirmButton = { TextButton(onClick = { showing = false }) { Text("关闭") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailScreen(state: AppState, viewModel: AppViewModel) {
    val item = state.card ?: state.attempt?.item ?: return
    val attempt = state.attempt
    val outing = if (item.scene == Scene.WEEKEND) rememberOutingGuide(item.id) else null
    var skipping by rememberSaveable(item.id) { mutableStateOf(false) }

    DetailOverview(item, outing)

    when (attempt?.status) {
        null -> DetailActions(
            first = { Secondary("这次不合适", { skipping = true }, it.heightIn(min = 52.dp)) },
            second = { Primary("就这个", viewModel::accept, it, glyph = Glyph.Check) },
        )
        AttemptStatus.PENDING -> Panel(color = Mint) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("已加入想尝试")
                MutedText("试过以后，可以在这里或「足迹」里记录感受。")
                Primary("试了", viewModel::tried, Modifier.fillMaxWidth(), glyph = Glyph.Check)
            }
        }
        AttemptStatus.COMPLETED -> Panel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("体验怎么样？")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Feedback.entries.forEach { feeling ->
                        Choice(feeling.label(), attempt.feedback == feeling, { viewModel.feedback(feeling) })
                    }
                }
                ShareExperience(item)
            }
        }
    }
    if (skipping) RejectDialog(onDismiss = { skipping = false }, onReject = viewModel::skip)

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (item.scene == Scene.WEEKEND && item.placeName != null) item.title else "第一步",
                style = MaterialTheme.typography.titleMedium, color = Ink,
            )
            Text(item.firstStep, style = MaterialTheme.typography.bodyLarge, color = Ink)
            if (item.deal != null) {
                DiningOfferDetails(item)
            } else {
                state.reason?.takeIf(String::isNotBlank)?.let { reason ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Mark(Glyph.Spark, Modifier.size(16.dp), Forest)
                        Text(reason, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            }
            if (item.scene == Scene.FOOD) {
                VerifiedFoodPhotoDetails(item)
                MenuSheetProductButton(item)
                FoodPostLink(item.id)
            }
        }
    }
    if (item.scene == Scene.WEEKEND) {
        OutingGuidePanel(item, outing, state.session?.city, state.session?.district, state.session?.outingPurpose?.label)
    }
    MapPanel(item, state.session?.city)
}

@Composable
private fun DetailActions(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 274.dp * LocalDensity.current.fontScale) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailOverview(item: RecommendationItem, guide: OutingGuide?) {
    val photos = guide?.photos.orEmpty()
    val cover = rememberFoodCover(item)
    val subtitle = listOfNotNull(
        item.deal?.platform?.label?.plus("团购"), item.brand, item.foodCategory?.label, item.city, item.district,
    ).joinToString(" · ").ifBlank { item.scene.label() }
    Panel {
        Column {
            if (photos.isNotEmpty()) {
                OutingPhotoSwitcher(photos, credit = { photo ->
                    key(photo.asset) { OutingPhotoCredit(photo) }
                })
            } else if (cover != null) {
                FoodFeedCover(cover, item.title, Modifier.fillMaxWidth().height(180.dp))
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow(subtitle, Forest)
                        if (cover != null) Text(cover.caption, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(
                            item.recommendationTitle, Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium, color = Ink,
                        )
                    }
                    if (photos.isEmpty() && cover == null && LocalDensity.current.fontScale <= 1.3f) {
                        CategoryArt(item.categoryGlyph, Modifier.size(68.dp))
                    }
                }
                RecommendationFacts(item)
                if (item.outingPurposes.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.outingPurposes.forEach { Tag(it.label, color = Mist) }
                    }
                }
                Text(guide?.intro ?: item.change, style = MaterialTheme.typography.bodyLarge, color = Ink)
            }
        }
    }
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
            }) { Text("分享") }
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
    if (keyword == null && item.placeName == null && item.scene != Scene.WEEKEND && item.brand == null) return
    var unavailable by rememberSaveable { mutableStateOf<String?>(null) }
    var copied by rememberSaveable { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mark(Glyph.Location, color = Forest)
                Text(item.placeName ?: if (item.brand == null) "地图搜索" else "门店与来源", style = MaterialTheme.typography.titleMedium, color = Ink)
            }
            val area = listOfNotNull(item.city, item.district, item.placeType?.label()).joinToString(" · ")
            if (area.isNotBlank()) MutedText(area)
            if (item.brand != null) {
                item.menuLabel?.let { MutedText(it) }
                MutedText(if (item.menuPriceFen != null) "售价和供应以实际门店为准。" else "请在门店点单页核对价格和供应。")
            }
            if (item.scene == Scene.WEEKEND) {
                MutedText("建议时长为活动停留时间。往返路程与营业状态可在地图查看。")
            }
            if (item.placeName == null && keyword != null) MutedText(keyword)
            if (keyword != null) {
                DetailActions(
                    first = { modifier ->
                        Secondary("打开地图", {
                            if (!openLink(context, "geo:0,0?q=${Uri.encode(keyword)}")) unavailable = keyword
                        }, modifier, glyph = Glyph.Map)
                    },
                    second = { modifier ->
                        val label = if (copied) "已复制" else if (item.placeName != null) "复制地点名" else "复制关键词"
                        Secondary(label, {
                            copyText(context, item.placeName ?: keyword)
                            copied = true
                        }, modifier, glyph = Glyph.Copy)
                    },
                )
            } else if (item.placeName != null) {
                Secondary(if (copied) "已复制" else "复制地点名", { copyText(context, item.placeName); copied = true }, glyph = Glyph.Copy)
            } else {
                MutedText("这张建议暂缺地图关键词，可以先从卡片上的第一步开始。")
            }
            item.verifiedOn?.let { verified ->
                Column {
                    val label = when {
                        item.brand == null -> "地点核对"
                        item.menuPriceFen != null -> "价格记录"
                        else -> "商品资料"
                    }
                    Text("$label $verified", style = MaterialTheme.typography.bodySmall, color = Muted)
                    item.sourceUrl?.takeIf { item.deal == null }?.let { source ->
                        TextButton(onClick = { if (!openLink(context, source)) unavailable = source }) { Text("查看来源") }
                    }
                }
            }
        }
    }
    unavailable?.let { value ->
        val source = value == item.sourceUrl
        AlertDialog(
            onDismissRequest = { unavailable = null },
            title = { Text(if (source) "暂时打不开来源" else "暂时打不开地图") },
            text = {
                Text(if (source) "可以复制链接，稍后在浏览器里打开。" else "可以复制「$value」，稍后在地图里搜索。")
            },
            confirmButton = {
                TextButton(onClick = {
                    copyText(context, value, if (source) "来源链接" else "地图关键词")
                    if (!source) copied = true
                    unavailable = null
                }) { Text(if (source) "复制链接" else "复制关键词") }
            },
            dismissButton = { TextButton(onClick = { unavailable = null }) { Text("返回") } },
        )
    }
}

internal fun openLink(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun copyText(context: Context, value: String, label: String = "地图关键词") {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, value))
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
