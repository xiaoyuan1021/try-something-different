package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.BrowseStatus
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.OutingPurpose
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.SessionContext
import com.trysomethingdifferent.app.data.outingCityKey
import com.trysomethingdifferent.app.data.spendingLimitFen
import com.trysomethingdifferent.app.data.yuanText
import com.trysomethingdifferent.app.outings.OutingPhotoGallery

private enum class BrowseOverlay { FILTERS, ADVANCED, MENU, PACKAGES }

@Composable
internal fun BrowseScreen(state: AppState, viewModel: AppViewModel) {
    val session = state.session ?: return
    val weekend = session.scene == Scene.WEEKEND
    val category = session.foodCategory ?: FoodCategory.MEAL
    val city = outingCityKey(session.city).takeUnless { state.settings.genericWeekend }
    val catalog = remember(state.availableItems, category, weekend) {
        if (weekend) emptyList() else state.availableItems.filter { it.foodCategory == category }
    }
    // A live filter change creates a new session. Only the cards and the rejection prompt
    // belong to that session, so leave the open filter sheet and its scroll position intact.
    var overlay by rememberSaveable(session.scene) { mutableStateOf<BrowseOverlay?>(null) }
    var skipping by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    val openFilters = { overlay = BrowseOverlay.FILTERS }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val short = maxHeight < 380.dp
        val compact = maxWidth.value / LocalDensity.current.fontScale < 320f
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (short) 4.dp else 8.dp)) {
            if (!short && weekend && state.outingCities.isNotEmpty()) {
                QuickSwitch(state.outingCities, city, { it }, viewModel::chooseOutingCity)
            } else if (!weekend && category != FoodCategory.MEAL) {
                QuickSwitch(FoodCategory.entries.filterNot { it == FoodCategory.MEAL }, category, { it.label }, viewModel::chooseDrinkCategory)
            }
            if (session.scene != Scene.GAME) {
                BrowseTools(
                    weekend = weekend,
                    summary = session.filterSummary(city, state.needsCity),
                    openFilters = openFilters,
                ) {
                    if (weekend) {
                        if (city in state.outingCities) {
                            TextButton(onClick = viewModel::openOutingGallery) { Text("景点图集") }
                        }
                    } else {
                        TextButton(onClick = { overlay = BrowseOverlay.MENU }, contentPadding = PaddingValues(6.dp)) {
                            Text(if (compact) "菜单" else "查菜单")
                        }
                        if (catalog.any { it.deal != null }) {
                            TextButton(onClick = { overlay = BrowseOverlay.PACKAGES }, contentPadding = PaddingValues(6.dp)) {
                                Text(if (compact) "团购" else "团购套餐")
                            }
                        }
                        if (category != FoodCategory.COFFEE) {
                            MenuPhotoSheetsButton(MenuSheetScene.forCategory(category), session.foodBrand, compact = compact)
                        }
                    }
                }
            }

            if (!state.needsCity && state.feedItems.isNotEmpty()) {
                key(session.id) {
                    RecommendationFeed(
                        state = state, viewModel = viewModel, sessionId = session.id,
                        onReject = { skipping = it }, onAdjust = openFilters,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                EmptyBrowse(state, session, viewModel, openFilters)
            }
        }
    }

    state.outingGallery?.let { gallery ->
        val places = remember(gallery) { gallery.map { it.item } }
        OutingPhotoGallery(
            city = session.city.orEmpty(), places = places,
            onOpen = viewModel::openOutingFromGallery, onDismiss = viewModel::closeOutingGallery,
        )
    }
    when (overlay) {
        BrowseOverlay.FILTERS -> FilterSheet(
            title = when {
                weekend -> "城市与条件"
                category == FoodCategory.MEAL -> "正餐筛选"
                else -> "饮品筛选"
            },
            count = state.feedItems.size,
            advancedLabel = if (weekend) "区域与预算" else "时间与预算",
            onAdvanced = { overlay = BrowseOverlay.ADVANCED },
            onDismiss = { overlay = null },
        ) {
            if (weekend) {
                FilterOptions("城市") {
                    state.outingCities.forEach { name ->
                        Choice(name, city == name, { viewModel.chooseOutingCity(name) })
                    }
                    Choice("通用活动", state.settings.genericWeekend, viewModel::useGenericWeekend)
                }
                FilterOptions("出游目的") {
                    Choice("全部目的", session.outingPurpose == null, { viewModel.chooseOutingPurpose(null) })
                    OutingPurpose.entries.forEach { purpose ->
                        Choice(purpose.label, session.outingPurpose == purpose, { viewModel.chooseOutingPurpose(purpose) })
                    }
                }
            } else {
                val presets = if (category == FoodCategory.MEAL) listOf(1500, 2500, 4000) else listOf(1000, 1500, 2500)
                val limit = session.spendingLimitFen
                FilterOptions("实付预算") {
                    Choice("不限预算", limit == null, { viewModel.chooseFoodBudget(null) })
                    for (budget in (presets + listOfNotNull(limit)).distinct().sorted()) {
                        Choice("¥${budget.yuanText()} 以内", limit == budget, { viewModel.chooseFoodBudget(budget) })
                    }
                }
                if (catalog.any { it.deal?.requiresMembership == true }) {
                    Choice("含会员价", state.settings.includeMemberOffers, viewModel::toggleMemberOffers)
                }
                val brands = remember(catalog) { catalog.mapNotNull { it.brand }.distinct().sorted() }
                FilterOptions("选择品牌") {
                    Choice("全部品牌", session.foodBrand == null, { viewModel.chooseFoodBrand(null) })
                    brands.forEach { brand ->
                        Choice(brand, session.foodBrand == brand, { viewModel.chooseFoodBrand(brand) })
                    }
                }
            }
        }
        BrowseOverlay.ADVANCED -> ConditionDialog(
            state = state,
            weekend = weekend,
            initialMinutes = session.minutes,
            initialBudgetFen = session.spendingLimitFen,
            initialCity = session.city,
            initialDistrict = session.district,
            initialNovelty = session.novelty,
            initialPlaceType = session.placeType,
            onDismiss = { overlay = BrowseOverlay.FILTERS },
            onSave = { minutes, budget, newCity, district, novelty, placeType ->
                viewModel.updateSession(minutes, budget, newCity, district, novelty, placeType)
                overlay = null
            },
        )
        BrowseOverlay.MENU, BrowseOverlay.PACKAGES -> ChainMenuBrowser(
            items = state.availableItems,
            category = category,
            initialBrand = session.foodBrand,
            includeMemberOffers = state.settings.includeMemberOffers,
            budgetFen = session.spendingLimitFen,
            dietExclusions = state.settings.dietExclusions,
            packagesOnly = overlay == BrowseOverlay.PACKAGES,
            onDismiss = { overlay = null },
        )
        null -> Unit
    }
    skipping?.let { id ->
        RejectDialog(onDismiss = { skipping = null }, onReject = { reason -> viewModel.skipFeedItem(session.id, id, reason) })
    }
}

@Composable
private fun <T> QuickSwitch(options: List<T>, current: T?, label: (T) -> String, select: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Mint).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val active = current == option
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .selectable(active, role = Role.Tab, onClick = { select(option) })
                    .padding(4.dp)
                    .then(if (active) Modifier.background(WhitePaper, RoundedCornerShape(14.dp)) else Modifier)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option), color = if (active) Forest else Muted,
                    style = if (active) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BrowseTools(
    weekend: Boolean, summary: String, openFilters: () -> Unit,
    actions: @Composable () -> Unit,
) {
    // Keep every action reachable even when a large font makes the row wider than the screen.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scroll = maxWidth.value / LocalDensity.current.fontScale < (if (weekend) 196f else 220f)
        val row = if (scroll) {
            Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth)
        } else Modifier.fillMaxWidth()
        Row(
            row,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = openFilters)
                    .semantics { contentDescription = if (weekend) "城市与条件" else "餐饮筛选" }
                    .padding(vertical = 4.dp).background(if (summary.isBlank()) WhitePaper else Mint, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Mark(Glyph.Filter, Modifier.size(17.dp), Forest)
                Text("筛选", style = MaterialTheme.typography.labelLarge, color = Forest)
            }
            if (summary.isNotBlank()) {
                Text(
                    summary, color = Forest, style = MaterialTheme.typography.labelMedium,
                    modifier = (if (scroll) Modifier.widthIn(max = 124.dp) else Modifier.weight(1f))
                        .clickable(role = Role.Button, onClick = openFilters)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            } else Spacer(Modifier.weight(1f))
            actions()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    title: String,
    count: Int,
    advancedLabel: String,
    onAdvanced: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = WhitePaper, contentColor = Ink,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionTitle(title)
                    MutedText(if (count == 0) "暂无匹配，试着放宽条件。" else "选好即生效，下次会保留这些条件。")
                }
                content()
            }
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Secondary(advancedLabel, onAdvanced, Modifier.weight(1f).heightIn(min = 52.dp))
                Primary(if (count == 0) "完成" else "查看 $count 条", onDismiss, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterOptions(title: String, options: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Ink, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options()
        }
    }
}

@Composable
private fun EmptyBrowse(
    state: AppState,
    session: SessionContext,
    viewModel: AppViewModel,
    openFilters: () -> Unit,
) {
    val weekend = session.scene == Scene.WEEKEND
    val exhausted = state.browseStatus == BrowseStatus.EXHAUSTED
    val hasFoodBudget = !weekend && session.spendingLimitFen != null
    Panel {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val category = if (session.scene == Scene.FOOD && session.foodCategory != FoodCategory.MEAL) Glyph.Drink
                else session.scene.glyph()
            CategoryArt(category, Modifier.size(100.dp))
            SectionTitle(when {
                state.needsCity -> "你想去哪座城市？"
                exhausted -> "这组建议看完了"
                else -> "没有找到合适的推荐"
            })
            MutedText(when {
                state.needsCity -> "选一座城市看景点和美食，也可以浏览通用活动。"
                exhausted -> "可以从头再看一遍，也可以换个条件。"
                hasFoodBudget -> "价格待核对或只有历史价格的商品不参与预算筛选。试试放宽预算，或换个品牌。"
                weekend -> "试试切换城市、出游目的，或放宽时间和预算。"
                else -> "试试更换品牌、放宽时间限制，或检查饮食排除项。"
            })
            when {
                state.needsCity -> Primary("选择城市", openFilters, glyph = Glyph.Location)
                exhausted -> Primary("重新浏览", viewModel::restartBrowse, glyph = Glyph.Refresh)
                hasFoodBudget -> Primary("改为不限预算", { viewModel.chooseFoodBudget(null) })
                else -> Primary("调整条件", openFilters, glyph = Glyph.Filter)
            }
            if (hasFoodBudget || exhausted) Secondary("调整条件", openFilters, glyph = Glyph.Filter)
            if (weekend && !state.settings.genericWeekend) {
                TextButton(onClick = viewModel::useGenericWeekend) { Text("查看通用活动") }
            } else if (!weekend && state.settings.dietExclusions.isNotEmpty()) {
                TextButton(onClick = viewModel::openSettings) { Text("修改饮食排除项") }
            }
        }
    }
}
