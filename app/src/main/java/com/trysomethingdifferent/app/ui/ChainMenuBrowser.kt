package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.chinaDate
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChainMenuBrowser(
    items: List<RecommendationItem>,
    category: FoodCategory?,
    initialBrand: String?,
    budgetFen: Int?,
    includeMemberOffers: Boolean,
    dietExclusions: Set<String>,
    onDismiss: () -> Unit,
    packagesOnly: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable(category) { mutableStateOf(category) }
    var brand by rememberSaveable(initialBrand) { mutableStateOf(initialBrand) }
    var dealsOnly by rememberSaveable { mutableStateOf(false) }
    var verifiedOnly by rememberSaveable { mutableStateOf(false) }
    var cheapestFirst by rememberSaveable { mutableStateOf(false) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showingFilters by rememberSaveable { mutableStateOf(false) }
    val coffeeBrands = remember(items, category, packagesOnly) {
        if (category == FoodCategory.COFFEE && !packagesOnly) {
            items.asSequence().filter { it.foodCategory == category }.mapNotNull { it.brand }
                .distinct().sorted().toList()
        } else emptyList()
    }
    val today = chinaDate(System.currentTimeMillis())
    val index = remember(items, section, dietExclusions, budgetFen, today, includeMemberOffers, packagesOnly) {
        ChainMenuIndex(items, section, dietExclusions, budgetFen, today, includeMemberOffers, packagesOnly)
    }
    val search = query.trim()
    val results = remember(index, brand, search, verifiedOnly, cheapestFirst, dealsOnly) {
        index.search(search, brand, verifiedOnly, dealsOnly, cheapestFirst)
    }
    val listState = rememberLazyListState()
    val queryOptions by rememberUpdatedState(listOf(
        search, brand, verifiedOnly, cheapestFirst, dealsOnly, section,
    ))
    LaunchedEffect(listState) {
        snapshotFlow { queryOptions }.drop(1).collectLatest { listState.scrollToItem(0) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val focus = LocalFocusManager.current
        val compact = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 366f
        Box(Modifier.padding(horizontal = 10.dp).widthIn(max = 600.dp).fillMaxWidth().fillMaxHeight(.94f)) {
            Panel {
                Column(
                    Modifier.fillMaxHeight().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (category == null) "查菜单" else if (packagesOnly) "${category.label}团购套餐" else "${category.label}菜单",
                                style = MaterialTheme.typography.titleLarge,
                                color = Ink,
                            )
                            MutedText(if (compact && brand == null) "${results.size} 项"
                                else "${brand ?: "全部品牌"} · ${results.size} 项")
                        }
                        if (!packagesOnly && category != null && category != FoodCategory.COFFEE) {
                            MenuPhotoSheetsButton(MenuSheetScene.forCategory(category), brand, compact = compact)
                        }
                        val filtersActive = cheapestFirst || dealsOnly || verifiedOnly || brand != initialBrand
                        TextButton(
                            onClick = { focus.clearFocus(); showingFilters = !showingFilters },
                            modifier = Modifier.semantics { stateDescription = if (showingFilters) "已展开" else "已收起" },
                        ) {
                            Text(if (showingFilters) "收起" else if (filtersActive) "筛选中" else "筛选")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.semantics { contentDescription = if (packagesOnly) "关闭套餐" else "关闭菜单" },
                        ) { Mark(Glyph.Close, color = Forest) }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; expandedId = null },
                        shape = Corner,
                        leadingIcon = { Mark(Glyph.Search, color = Muted) },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) showingFilters = false },
                        label = { Text(if (packagesOnly) "搜索品牌或套餐" else "搜索品牌或商品") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }, modifier = Modifier.semantics {
                                    contentDescription = "清空搜索"
                                }) { Mark(Glyph.Close, color = Forest) }
                            }
                        } else null,
                    )
                    if (category == null) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (option in listOf(null) + FoodCategory.entries) {
                                Choice(option?.label ?: "全部", section == option, {
                                    focus.clearFocus()
                                    section = option
                                    dealsOnly = false
                                    expandedId = null
                                })
                            }
                        }
                    }
                    if (showingFilters) {
                        FlowRow(
                            Modifier.fillMaxWidth().heightIn(max = 172.dp).verticalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (coffeeBrands.isNotEmpty()) {
                                for (coffeeBrand in listOf(null) + coffeeBrands) {
                                    Choice(coffeeBrand ?: "全部品牌", brand == coffeeBrand, { brand = coffeeBrand })
                                }
                            } else if (initialBrand != null) {
                                Choice("跨品牌", brand == null, { brand = initialBrand.takeIf { brand == null } })
                            }
                            if (!packagesOnly) {
                                if (index.hasPackages) Choice("只看团购", dealsOnly, { dealsOnly = !dealsOnly })
                                Choice("有公开价格", verifiedOnly, { verifiedOnly = !verifiedOnly })
                            }
                            Choice("按公开价排序", cheapestFirst, { cheapestFirst = !cheapestFirst })
                        }
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), state = listState) {
                        if (results.isEmpty()) item {
                            MutedText(if (packagesOnly) "当前条件下没有收录套餐，可调整品牌或预算。" else "没有找到匹配的商品。试试修改关键词或筛选条件。", Modifier.padding(vertical = 12.dp))
                            if (query.isNotEmpty() || dealsOnly || verifiedOnly || brand != null || section != category) {
                                TextButton(onClick = {
                                    focus.clearFocus()
                                    query = ""
                                    section = category
                                    brand = null
                                    dealsOnly = false
                                    verifiedOnly = false
                                    cheapestFirst = false
                                    expandedId = null
                                }) { Text("清空搜索与筛选") }
                            }
                        }
                        items(results, key = { it.item.id }, contentType = { it.item.deal != null }) { listing ->
                            val item = listing.item
                            val expanded = expandedId == item.id
                            ChainMenuRow(item, expanded, listing.currentOffer) {
                                focus.clearFocus()
                                expandedId = item.id.takeUnless { expanded }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChainMenuRow(item: RecommendationItem, expanded: Boolean, currentOffer: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    var sourceFailed by rememberSaveable { mutableStateOf(false) }
    HorizontalDivider(color = Line)
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = if (expanded) "收起价格信息" else "查看价格信息", onClick = onToggle)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, color = Ink, style = MaterialTheme.typography.titleMedium)
            MutedText(listOfNotNull(item.brand, item.deal?.platform?.label?.plus("团购"), "历史报价".takeUnless { currentOffer }).joinToString(" · "))
            if (!expanded) item.deal?.let {
                Text(it.scope, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(item.foodPriceCaption(), color = Forest, style = MaterialTheme.typography.labelLarge)
    }
    if (expanded) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VerifiedFoodPhotoDetails(item)
            MenuSheetProductButton(item)
            if (item.deal != null) {
                DiningOfferDetails(item)
                return@Column
            }
            item.menuLabel?.let { MutedText(it) }
            if (item.menuPriceFen != null) MutedText("售价和供应以实际门店为准。")
            else MutedText("请在门店点单页核对价格和供应。")
            if (item.menuPriceFen != null) item.verifiedOn?.let { MutedText("价格记录 $it") }
            FoodPostLink(item.id)
            item.sourceUrl?.let { source ->
                TextButton(onClick = { sourceFailed = !openLink(context, source) }) { Text("查看来源") }
                if (sourceFailed) MutedText("暂时无法打开来源链接。")
            }
        }
    }
}
