package com.trysomethingdifferent.app.deals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.ui.Choice
import com.trysomethingdifferent.app.ui.CollectionSearch
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Mark
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Paper
import com.trysomethingdifferent.app.ui.Forest
import com.trysomethingdifferent.app.ui.SectionTitle
import com.trysomethingdifferent.app.ui.WhitePaper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CategoryPicker(
    selected: String?, counts: Map<String, Int>, directory: RadarDirectory, onSelect: (String?) -> Unit,
) {
    val focus = LocalFocusManager.current
    var open by rememberSaveable { mutableStateOf(false) }
    Choice((selected?.let(directory::category) ?: "全部分类") + " ▾", selected != null, {
        focus.clearFocus()
        open = true
    })
    if (!open) return

    var query by rememberSaveable { mutableStateOf("") }
    val groups = remember(directory, counts, query) { directory.filterGroups(counts, query) }
    val scroll = rememberLazyListState()
    fun select(key: String?) {
        onSelect(key)
        open = false
    }

    ModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().fillMaxHeight(.9f),
            state = scroll,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("筛选分类", Modifier.weight(1f))
                        IconButton(
                            onClick = { open = false },
                            modifier = Modifier.semantics { contentDescription = "关闭分类" },
                        ) { Mark(Glyph.Close, color = Forest) }
                    }
                    CollectionSearch(query, "搜索分类或用途") {
                        query = it
                        scroll.requestScrollToItem(0)
                    }
                    Choice("全部分类 · ${counts.values.sum()}", selected == null, { select(null) })
                }
            }
            items(groups) { group ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(group.label, style = MaterialTheme.typography.titleMedium, color = Ink)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        group.categories.forEach { key ->
                            Choice("${directory.category(key)} · ${counts[key] ?: 0}", selected == key, { select(key) })
                        }
                    }
                }
            }
            if (groups.isEmpty()) item { MutedText("没有匹配的分类，试试其他关键词。") }
        }
    }
}

@Composable
internal fun ObtainPicker(value: ObtainMode?, counts: Map<ObtainMode, Int>, onSelect: (ObtainMode?) -> Unit) {
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    Box {
        Choice((value?.label ?: "领取方式") + " ▾", value != null, {
            focus.clearFocus()
            open = true
        })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = WhitePaper) {
            val options = listOf(null) + ObtainMode.entries.filter { it in counts || it == value }
            options.forEach { mode ->
                val count = if (mode == null) counts.values.sum() else counts[mode] ?: 0
                DropdownMenuItem(
                    text = { Text("${mode?.label ?: "全部方式"} · $count") },
                    onClick = { open = false; onSelect(mode) },
                    modifier = Modifier.semantics { selected = value == mode },
                    trailingIcon = if (value == mode) { { Mark(Glyph.Check, color = Forest) } } else null,
                )
            }
        }
    }
}
