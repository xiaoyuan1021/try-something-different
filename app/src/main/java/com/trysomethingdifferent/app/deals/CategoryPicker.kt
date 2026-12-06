package com.trysomethingdifferent.app.deals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trysomethingdifferent.app.ui.Choice
import com.trysomethingdifferent.app.ui.Eyebrow
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.SectionTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryPicker(
    selected: String?, counts: Map<String, Int>, directory: RadarDirectory, onSelect: (String?) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Choice((selected?.let(directory::category) ?: "全部分类") + " ▾", selected != null, { open = true })
    if (!open) return

    var query by rememberSaveable { mutableStateOf("") }
    val groups = remember(directory, counts, query) { directory.filterGroups(counts, query) }
    val scroll = rememberLazyListState()
    LaunchedEffect(query) { scroll.scrollToItem(0) }
    fun select(key: String?) {
        onSelect(key)
        open = false
    }

    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.padding(horizontal = 12.dp).widthIn(max = 600.dp).fillMaxWidth().fillMaxHeight(.88f)) {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("筛选分类", Modifier.weight(1f))
                        TextButton(onClick = { open = false }) { Text("关闭") }
                    }
                    OutlinedTextField(
                        value = query, onValueChange = { query = it.take(80) }, singleLine = true,
                        label = { Text("搜索分类或用途") }, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = if (query.isNotEmpty()) {
                            { TextButton(onClick = { query = "" }) { Text("清空") } }
                        } else null,
                    )
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), state = scroll, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { Choice("全部分类 · ${counts.values.sum()}", selected == null, { select(null) }) }
                        items(groups) { group ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Eyebrow(group.label)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.categories.forEach { key ->
                                        Choice("${directory.category(key)} · ${counts[key] ?: 0}", selected == key, { select(key) })
                                    }
                                }
                            }
                        }
                        if (groups.isEmpty()) item { MutedText("未找到匹配的分类") }
                    }
                }
            }
        }
    }
}
