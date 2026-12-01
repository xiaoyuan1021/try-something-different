package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trysomethingdifferent.app.data.chinaDate
import com.trysomethingdifferent.app.data.fitsBudget
import com.trysomethingdifferent.app.data.matchesDiningCity
import com.trysomethingdifferent.app.data.hasCurrentOffer
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem

@Composable
internal fun ChainMenuBrowser(
    items: List<RecommendationItem>,
    category: FoodCategory,
    initialBrand: String?,
    budgetFen: Int?,
    includeMemberOffers: Boolean,
    city: String?,
    dietExclusions: Set<String>,
    onDismiss: () -> Unit,
    packagesOnly: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var allBrands by rememberSaveable { mutableStateOf(initialBrand == null) }
    var dealsOnly by rememberSaveable { mutableStateOf(false) }
    var verifiedOnly by rememberSaveable { mutableStateOf(false) }
    var includeUnknownStores by rememberSaveable { mutableStateOf(true) }
    var cheapestFirst by rememberSaveable { mutableStateOf(false) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val brand = initialBrand.takeUnless { allBrands }
    val today = chinaDate(System.currentTimeMillis())
    val eligible = remember(items, category, dietExclusions, budgetFen, today, city, includeMemberOffers, packagesOnly, includeUnknownStores) {
        items.filter { item ->
            item.brand != null && item.foodCategory == category && item.dietTags.none(dietExclusions::contains) &&
                (includeMemberOffers || item.deal?.requiresMembership != true) && item.fitsBudget(budgetFen) &&
                (if (packagesOnly) item.deal != null else item.hasCurrentOffer(today)) &&
                (item.matchesDiningCity(city) || (packagesOnly && includeUnknownStores && item.deal?.cities?.isEmpty() == true))
        }
    }
    val results = remember(eligible, brand, query, verifiedOnly, cheapestFirst, dealsOnly) {
        val terms = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
        val matching = eligible.filter { item ->
            (brand == null || item.brand == brand) &&
                (!dealsOnly || item.deal != null) &&
                (!verifiedOnly || item.menuPriceFen != null) &&
                terms.all { term -> item.title.contains(term, ignoreCase = true) || item.brand.orEmpty().contains(term, ignoreCase = true) }
        }
        if (cheapestFirst) {
            matching.sortedWith(compareBy({ !it.hasCurrentOffer(today) }, { it.menuPriceFen ?: Int.MAX_VALUE }, { it.title }))
        } else {
            matching.sortedWith(compareBy({ !it.hasCurrentOffer(today) }, { it.deal == null }, { it.brand }, { it.menuPriceFen == null }, { it.title }))
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.padding(horizontal = 16.dp).widthIn(max = 600.dp).fillMaxWidth().fillMaxHeight(.91f)) {
            Panel {
                Column(
                    Modifier.fillMaxHeight().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (packagesOnly) "${category.label}团购套餐" else "${category.label}菜单",
                                style = MaterialTheme.typography.titleLarge,
                                color = Ink,
                            )
                            MutedText("${brand ?: "全部品牌"} · ${results.size} 项")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.semantics { contentDescription = if (packagesOnly) "关闭套餐" else "关闭菜单" },
                        ) { Mark(Glyph.Close, color = Plum) }
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        item {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                label = { Text(if (packagesOnly) "搜索品牌或套餐" else "搜索品牌或商品") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            )
                        }
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (initialBrand != null) Choice("跨品牌", allBrands, { allBrands = !allBrands })
                                if (packagesOnly) {
                                    if (city != null) Choice("含门店待核对", includeUnknownStores, { includeUnknownStores = !includeUnknownStores })
                                } else {
                                    Choice("只看团购", dealsOnly, { dealsOnly = !dealsOnly })
                                    Choice("有公开价格", verifiedOnly, { verifiedOnly = !verifiedOnly })
                                }
                                Choice("按公开价排序", cheapestFirst, { cheapestFirst = !cheapestFirst })
                            }
                        }
                        if (results.isEmpty()) item {
                            MutedText(if (packagesOnly) "当前条件下没有收录套餐，可调整品牌、城市或预算。" else "没有找到匹配的商品。试试修改关键词或筛选条件。", Modifier.padding(vertical = 12.dp))
                        }
                        items(results, key = { it.id }) { item ->
                            val expanded = expandedId == item.id
                            ChainMenuRow(item, expanded, currentOffer = item.hasCurrentOffer(today)) { expandedId = item.id.takeUnless { expanded } }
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
            Text(item.title, color = Ink, style = MaterialTheme.typography.titleSmall)
            MutedText(listOfNotNull(item.brand, item.deal?.platform?.label?.plus("团购"), "历史报价".takeUnless { currentOffer }).joinToString(" · "))
        }
        Text(item.foodPriceCaption(), color = Plum, style = MaterialTheme.typography.labelLarge)
    }
    if (expanded) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (item.deal != null) {
                DiningOfferDetails(item)
                return@Column
            }
            item.menuLabel?.let { MutedText(it) }
            if (item.menuPriceFen != null) MutedText("售价和供应以实际门店为准。")
            else MutedText("请在门店点单页核对价格和供应。")
            if (item.menuPriceFen != null) item.verifiedOn?.let { MutedText("价格记录 $it") }
            item.sourceUrl?.let { source ->
                TextButton(onClick = { sourceFailed = !openLink(context, source) }) { Text("查看来源") }
                if (sourceFailed) MutedText("暂时无法打开来源链接。")
            }
        }
    }
}
