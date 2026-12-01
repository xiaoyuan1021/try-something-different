package com.trysomethingdifferent.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.BrowseStatus
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.Feedback
import com.trysomethingdifferent.app.data.spendingLimitFen
import com.trysomethingdifferent.app.data.yuanText
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.SkipReason
import com.trysomethingdifferent.app.data.outingCityKey
import com.trysomethingdifferent.app.outings.OutingGuide
import com.trysomethingdifferent.app.outings.OutingGuidePanel
import com.trysomethingdifferent.app.outings.OutingPhoto
import com.trysomethingdifferent.app.outings.OutingPhotoGallery
import com.trysomethingdifferent.app.outings.OutingPhotoSwitcher
import com.trysomethingdifferent.app.outings.rememberOutingGuide

@Composable
internal fun BrowseScreen(state: AppState, viewModel: AppViewModel) {
    val session = state.session ?: return
    val coffeeBudget = session.foodCategory == FoodCategory.COFFEE && session.spendingLimitFen != null
    var filtering by rememberSaveable { mutableStateOf(false) }
    var outingFilters by rememberSaveable { mutableStateOf(false) }
    var skipping by rememberSaveable(session.id) { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (session.scene) {
            Scene.FOOD -> FoodFilters(state, session, viewModel, onAdjust = { filtering = true })
            Scene.WEEKEND -> OutingFilters(
                state, session, viewModel, outingFilters, { outingFilters = it }, onAdjust = { filtering = true },
            )
            Scene.GAME -> Unit
        }
        when {
            state.needsCity -> EmptyBrowse(
                "你想去哪座城市？",
                "选一个城市看景点和美食，或先浏览通用活动。",
                "选择城市", { outingFilters = true }, viewModel::useGenericWeekend,
            )
            state.feedItems.isNotEmpty() -> key(session.id) {
                RecommendationFeed(state, viewModel, session.id, onReject = { skipping = it }, modifier = Modifier.weight(1f))
            }
            state.browseStatus == BrowseStatus.EXHAUSTED -> EmptyBrowse(
                "这组建议看完了", "可以从头看一遍，或换个条件再找。", "重新浏览", viewModel::restartBrowse,
                adjust = { filtering = true },
            )
            else -> EmptyBrowse(
                "还没有符合条件的建议",
                when {
                    coffeeBudget ->
                        "部分咖啡门店价待查。清除预算上限可以浏览这些款式。"
                    session.scene == Scene.FOOD -> "试试切换品牌、放宽预算和时长，或检查饮食排除项。"
                    else -> "可以放宽时长、预算或区域，再看看有哪些选择。"
                },
                if (coffeeBudget) "改为不限预算" else "调整条件",
                { if (coffeeBudget) viewModel.chooseFoodBudget(null) else filtering = true },
                if (session.scene == Scene.WEEKEND) viewModel::useGenericWeekend else null,
                adjust = if (coffeeBudget) ({ filtering = true }) else null,
                adjustPreferences = if (session.scene == Scene.FOOD) viewModel::openSettings else null,
            )
        }
    }

    state.outingGallery?.let { gallery ->
        val places = remember(gallery) { gallery.map { it.item } }
        OutingPhotoGallery(
            city = session.city.orEmpty(), places = places,
            onOpen = viewModel::openOutingFromGallery, onDismiss = viewModel::closeOutingGallery,
        )
    }
    if (filtering) ConditionDialog(
        state = state,
        weekend = session.scene == Scene.WEEKEND,
        initialMinutes = session.minutes,
        initialBudgetFen = session.spendingLimitFen,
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
    skipping?.let { id ->
        RejectDialog(onDismiss = { skipping = null }, onReject = { reason -> viewModel.skipFeedItem(session.id, id, reason) })
    }
}

@Composable
private fun RejectDialog(onDismiss: () -> Unit, onReject: (SkipReason?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("这次不合适") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutingFilters(
    state: AppState,
    session: SessionContext,
    viewModel: AppViewModel,
    showing: Boolean,
    onToggle: (Boolean) -> Unit,
    onAdjust: () -> Unit,
) {
    val city = outingCityKey(session.city).takeUnless { state.settings.genericWeekend }
    val curated = !state.settings.genericWeekend && city in state.outingCities
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            listOfNotNull(city, session.district, session.outingPurpose?.label).joinToString(" · ")
                .ifBlank { if (state.needsCity) "选择城市" else "通用活动" },
            Modifier.weight(1f), color = Muted, style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (curated) TextButton(onClick = viewModel::openOutingGallery) { Text("景点图集") }
        FilterButton("城市与条件") { onToggle(true) }
    }
    if (showing) AlertDialog(
        onDismissRequest = { onToggle(false) },
        title = { Text("城市与条件") },
        text = {
            Column(
                Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionTitle("城市")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.outingCities.forEach { name ->
                        Choice(name, city == name, { onToggle(false); viewModel.chooseOutingCity(name) })
                    }
                    Choice("通用活动", state.settings.genericWeekend, { onToggle(false); viewModel.useGenericWeekend() })
                }
                SectionTitle("目的")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Choice("全部目的", session.outingPurpose == null, { onToggle(false); viewModel.chooseOutingPurpose(null) })
                    OutingPurpose.entries.forEach { purpose ->
                        Choice(purpose.label, session.outingPurpose == purpose, {
                            onToggle(false); viewModel.chooseOutingPurpose(purpose)
                        })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onToggle(false); onAdjust() }) { Text("更多条件") } },
        dismissButton = { TextButton(onClick = { onToggle(false) }) { Text("关闭") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodFilters(state: AppState, session: SessionContext, viewModel: AppViewModel, onAdjust: () -> Unit) {
    val category = session.foodCategory ?: FoodCategory.MEAL
    var checkingDeals by rememberSaveable { mutableStateOf(false) }
    var choosingBrand by rememberSaveable { mutableStateOf(false) }
    var browsingMenu by rememberSaveable { mutableStateOf(false) }
    var editingFilters by rememberSaveable { mutableStateOf(false) }
    val brands = remember(state.availableItems, category) {
        state.availableItems.asSequence().filter { it.foodCategory == category }.mapNotNull { it.brand }.distinct().sorted().toList()
    }
    val hasPackages = remember(state.availableItems, category) {
        state.availableItems.any { it.foodCategory == category && it.deal != null }
    }
    if (category != FoodCategory.MEAL) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FoodCategory.entries.filterNot { it == FoodCategory.MEAL }.forEach { type ->
                Choice(type.label, category == type, {
                    if (type != category) viewModel.chooseDrinkCategory(type)
                })
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val summary = listOfNotNull(
            session.foodBrand,
            session.spendingLimitFen?.let { "¥${it.yuanText()} 以内" },
        )
        Text(summary.joinToString(" · ").ifBlank { "全部品牌" }, Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = { browsingMenu = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("查菜单") }
        if (hasPackages) {
            TextButton(onClick = { checkingDeals = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("团购套餐") }
        }
        FilterButton("餐饮筛选") { editingFilters = true }
    }
    if (editingFilters) AlertDialog(
        onDismissRequest = { editingFilters = false },
        title = { Text(if (category == FoodCategory.MEAL) "正餐筛选" else "饮品筛选") },
        text = {
            val memberOffers = remember(state.availableItems, category) {
                state.availableItems.any { it.foodCategory == category && it.deal?.requiresMembership == true }
            }
            val presets = if (category == FoodCategory.MEAL) listOf(1500, 2500, 4000) else listOf(1000, 1500, 2500)
            val customBudget = session.spendingLimitFen?.takeUnless(presets::contains)
            Column(
                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Secondary(session.foodBrand ?: "全部品牌", {
                    editingFilters = false
                    choosingBrand = true
                }, Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("不限预算", session.spendingLimitFen == null, { viewModel.chooseFoodBudget(null) })
                    for (budget in listOfNotNull(customBudget) + presets) {
                        Choice("¥${budget.yuanText()} 以内", session.spendingLimitFen == budget, { viewModel.chooseFoodBudget(budget) })
                    }
                }
                if (memberOffers) {
                    Choice("含会员价", state.settings.includeMemberOffers, { viewModel.includeMemberOffers(!state.settings.includeMemberOffers) })
                }
            }
        },
        confirmButton = { TextButton(onClick = { editingFilters = false; onAdjust() }) { Text("更多条件") } },
        dismissButton = { TextButton(onClick = { editingFilters = false }) { Text("完成") } },
    )
    if (checkingDeals || browsingMenu) ChainMenuBrowser(
        items = state.availableItems,
        category = category,
        initialBrand = session.foodBrand,
        includeMemberOffers = state.settings.includeMemberOffers,
        budgetFen = session.spendingLimitFen,
        dietExclusions = state.settings.dietExclusions,
        packagesOnly = checkingDeals,
        onDismiss = { checkingDeals = false; browsingMenu = false },
    )
    if (choosingBrand) AlertDialog(
        onDismissRequest = { choosingBrand = false },
        title = { Text("选择品牌") },
        text = {
            FlowRow(
                Modifier.fillMaxWidth().heightIn(max = 330.dp).verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for (brand in listOf(null) + brands) {
                    Choice(brand ?: "全部品牌", session.foodBrand == brand, {
                        choosingBrand = false
                        viewModel.chooseFoodBrand(brand)
                    })
                }
            }
        },
        confirmButton = { TextButton(onClick = { choosingBrand = false }) { Text("关闭") } },
    )
}

@Composable
private fun FilterButton(label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        Mark(Glyph.Filter, color = Plum)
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
    Panel(Modifier.verticalScroll(rememberScrollState()), color = Lilac) {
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
private fun RecommendationCard(
    item: RecommendationItem,
    reason: String?,
    detailGuide: OutingGuide?,
) {
    if (item.scene == Scene.WEEKEND) {
        OutingRecommendationCard(item, detailGuide, reason)
        return
    }
    Panel(color = item.scene.tint()) {
        Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(listOfNotNull(item.deal?.platform?.label?.plus("团购"), item.brand, item.foodCategory?.label).joinToString(" · ").ifBlank { item.scene.label() }, Plum)
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(WhitePaper.copy(alpha = .65f)),
                    contentAlignment = Alignment.Center,
                ) { Mark(item.scene.glyph(), Modifier.size(23.dp), Plum) }
            }
            Text(item.title, style = MaterialTheme.typography.headlineMedium, color = Ink)
            Text(item.change, style = MaterialTheme.typography.bodyMedium, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                item.minutes?.let { Tag(formatMinutes(it), Glyph.Time) } ?: Tag("时长待确认", Glyph.Time)
                Tag(if (item.brand != null) item.foodPriceCaption() else item.priceLabel(), Glyph.Money)
                Tag(item.primaryTag)
            }
            Panel(color = WhitePaper.copy(alpha = .71f)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Eyebrow("第一步", Plum)
                    Text(item.firstStep, style = MaterialTheme.typography.bodyMedium, color = Ink)
                }
            }
            if (item.deal != null) DiningOfferDetails(item)
            else if (item.brand != null && item.menuPriceFen != null) item.menuLabel?.let { MutedText(it) }
            if (!reason.isNullOrBlank() && item.deal == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mark(Glyph.Spark, Modifier.size(17.dp), Plum)
                    Text(reason, style = MaterialTheme.typography.bodySmall, color = PlumDark)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutingRecommendationCard(
    item: RecommendationItem,
    guide: OutingGuide?,
    reason: String?,
) {
    val photos = guide?.photos.orEmpty()
    val area = listOfNotNull(item.city, item.district).joinToString(" · ")
    Panel {
        Column {
            if (photos.isNotEmpty()) {
                OutingPhotoSwitcher(photos, credit = { photo ->
                    key(photo.asset) { OutingPhotoCredit(photo) }
                })
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (area.isNotBlank()) Eyebrow(area, Plum)
                Text(item.placeName ?: item.title, style = MaterialTheme.typography.headlineSmall, color = Ink)
                Text(guide?.intro ?: item.change, style = MaterialTheme.typography.bodyMedium, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.outingPurposes.forEach { Tag(it.label) }
                    item.minutes?.let { Tag(formatMinutes(it), Glyph.Time) }
                    Tag(item.priceLabel(), Glyph.Money)
                }
                if (item.placeName != null) Text(item.title, style = MaterialTheme.typography.titleMedium, color = Ink)
                MutedText(item.firstStep)
                reason?.takeIf(String::isNotBlank)?.let { MutedText(it) }
            }
        }
    }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(photo.caption)
                MutedText("${photo.originalTitle} · ${photo.author}")
                MutedText("随包照片已压缩，显示时可能裁切。")
                TextButton(onClick = {
                    if (!openLink(context, photo.source)) copyText(context, photo.source)
                }) { Text("查看原图") }
                TextButton(onClick = {
                    if (!openLink(context, photo.licenseUrl)) copyText(context, photo.licenseUrl)
                }) { Text(photo.license) }
            }
        },
        confirmButton = { TextButton(onClick = { showing = false }) { Text("关闭") } },
    )
}

@Composable
internal fun DetailScreen(state: AppState, viewModel: AppViewModel) {
    val item = state.card ?: state.attempt?.item ?: return
    val attempt = state.attempt
    val outing = if (item.scene == Scene.WEEKEND) rememberOutingGuide(item.id) else null
    var skipping by rememberSaveable { mutableStateOf(false) }
    RecommendationCard(item, state.reason, detailGuide = outing)
    if (item.scene == Scene.FOOD) {
        VerifiedFoodPhotoDetails(item)
        MenuSheetProductButton(item)
        FoodPostLink(item.id)
    }
    if (item.scene != Scene.WEEKEND) MapPanel(item, state.session?.city)

    when (attempt?.status) {
        null -> {
            Primary("就这个", viewModel::accept, Modifier.fillMaxWidth(), glyph = Glyph.Check)
            TextButton(onClick = { skipping = true }) { Text("这次不合适") }
        }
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
    if (skipping) RejectDialog(onDismiss = { skipping = false }, onReject = viewModel::skip)
    if (item.scene == Scene.WEEKEND) {
        OutingGuidePanel(item, outing, state.session?.city, state.session?.district, state.session?.outingPurpose?.label)
        MapPanel(item, state.session?.city)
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
                MutedText(if (item.menuPriceFen != null) "售价和供应以实际门店为准。" else "请在门店点单页核对价格和供应。")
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
                    val label = when {
                        item.brand == null -> "地点核对"
                        item.menuPriceFen != null -> "价格记录"
                        else -> "商品资料"
                    }
                    Text("$label $verified", style = MaterialTheme.typography.bodySmall, color = Muted)
                    item.sourceUrl?.takeIf { item.deal == null }?.let { source ->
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

internal fun openLink(context: Context, url: String): Boolean = try {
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

internal fun RecommendationItem.foodPriceCaption(): String = when {
    menuArchived -> "往期商品"
    priceHistorical && menuPriceFen != null -> "历史 ¥${menuPriceFen.yuanText()}"
    deal != null -> "整份报价 ${priceLabel()}"
    menuPriceFen != null -> "参考 ${priceLabel()}"
    minPrice != null || maxPrice != null -> "估算 ${priceLabel()}"
    else -> "价格待核对"
}

internal fun RecommendationItem.priceLabel(): String = when {
    menuPriceFen != null -> "¥${menuPriceFen.yuanText()}"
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
