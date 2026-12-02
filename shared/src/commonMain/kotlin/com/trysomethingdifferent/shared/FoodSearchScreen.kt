package com.trysomethingdifferent.shared

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

private val termSeparator = Regex("[\\s　]+")

internal fun searchFoodItems(items: List<FoodItem>, query: String, category: FoodCategory?): List<FoodItem> {
    val terms = query.trim().split(termSeparator).filter(String::isNotEmpty)
    return items.filter { item ->
        (category == null || item.category == category) && terms.all { term ->
            item.brand.contains(term, ignoreCase = true) || item.title.contains(term, ignoreCase = true)
        }
    }
}

@Composable
internal fun FoodSearchScreen(catalog: FoodCatalog, onShowImages: (FoodItem) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val category = FoodCategory.entries.firstOrNull { it.name == categoryName }
    val results = remember(catalog, query, category) { searchFoodItems(catalog.items, query, category) }
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f).testTag("foodSearchField"),
                label = { Text("品牌或商品名称") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            )
            if (query.isNotEmpty()) {
                TextButton(onClick = { query = "" }, modifier = Modifier.testTag("foodSearchClearQuery")) {
                    Text("清除")
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (listOf(null) + FoodCategory.entries).forEach { choice ->
                FilterChip(
                    selected = choice == category,
                    onClick = {
                        categoryName = choice?.name
                        focus.clearFocus()
                    },
                    modifier = Modifier.testTag("foodSearchCategory-${choice?.name ?: "all"}"),
                    label = { Text(choice?.label ?: "全部") },
                )
            }
        }
        if (results.isEmpty()) {
            Text("没有找到匹配的商品", modifier = Modifier.testTag("foodSearchEmpty"))
            if (query.isNotEmpty() || category != null) {
                TextButton(onClick = {
                    query = ""
                    categoryName = null
                    focus.clearFocus()
                }, modifier = Modifier.testTag("foodSearchReset")) { Text("重置搜索和分类") }
            }
        } else {
            Text("共 ${results.size} 款", style = MaterialTheme.typography.labelMedium)
            key(query, categoryName) {
                LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(results, key = { it.id }) { item ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${item.brand} · ${item.category.label}", style = MaterialTheme.typography.labelMedium)
                            Text(item.title, Modifier.testTag("foodSearchTitle-${item.id}"),
                                style = MaterialTheme.typography.titleMedium)
                            Text(item.priceLabel, style = MaterialTheme.typography.bodyMedium)
                            if (item.sheets.isNotEmpty() || item.photo != null) {
                                TextButton(onClick = {
                                    focus.clearFocus()
                                    onShowImages(item)
                                }, modifier = Modifier.testTag("foodSearchImages-${item.id}")) {
                                    Text(when {
                                        item.sheets.isEmpty() -> "查看实拍"
                                        item.photo == null -> "查看菜单图鉴"
                                        else -> "查看实拍和图鉴"
                                    })
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
