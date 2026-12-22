package com.trysomethingdifferent.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.data.FoodCategory
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayLabel = DateTimeFormatter.ofPattern("yyyy年M月d日  EEEE", Locale.SIMPLIFIED_CHINESE)
private val hourLabel = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun HistoryScreen(state: AppState, viewModel: AppViewModel) {
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(JournalGroup.ALL) }
    val index = remember(state.history, state.completedPuzzles) { JournalIndex(state.history, state.completedPuzzles) }
    val matches = remember(index, query) { index.search(query) }
    val counts = remember(matches) { matches.groupingBy(JournalEntry::group).eachCount() }
    val byDay = remember(matches, group) {
        matches.filter { group == JournalGroup.ALL || it.group == group }.groupBy { it.time.toLocalDate() }
    }

    fun showAll() {
        focus.clearFocus()
        group = JournalGroup.ALL
        query = ""
        listState.requestScrollToItem(0)
    }
    BackHandler(enabled = query.isNotEmpty() || group != JournalGroup.ALL, onBack = ::showAll)

    CollectionList(listState) {
        if (state.history.isEmpty() && state.completedPuzzles.isEmpty()) {
            item {
                CollectionMessage(
                    "还没有足迹",
                    "在推荐里点「就这个」，把想试的美食和去处记下来。试过以后，还能回来选个感受。",
                    "去发现",
                    viewModel::goHome,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-12).dp), verticalAlignment = Alignment.Bottom) {
                        CategoryArt(Glyph.Food, Modifier.size(76.dp).rotate(-10f))
                        CategoryArt(Glyph.Weekend, Modifier.size(96.dp))
                        CategoryArt(Glyph.Drink, Modifier.size(76.dp).rotate(10f))
                    }
                }
            }
            return@CollectionList
        }
        item(key = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CollectionSearch(query, "搜索名称、品牌或城市") {
                    query = it
                    listState.requestScrollToItem(0)
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    JournalGroup.entries.forEach { tab ->
                        if (tab == JournalGroup.GAME && state.completedPuzzles.isEmpty()) return@forEach
                        val count = if (tab == JournalGroup.ALL) matches.size else counts[tab] ?: 0
                        Choice("${tab.label}  $count", tab == group, {
                            focus.clearFocus()
                            group = tab
                            listState.requestScrollToItem(0)
                        })
                    }
                }
            }
        }
        if (byDay.isEmpty()) item {
            CollectionMessage(
                "这里还没有记录",
                if (query.isNotBlank()) "试试更短的关键词，或查看全部足迹。" else when (group) {
                    JournalGroup.PENDING -> "选中一条新建议，就能在这里找到它。"
                    JournalGroup.COMPLETED -> "在详情里点「试了」，就能把这次体验记在这里。"
                    else -> "查看其他分组里的记录。"
                },
                "查看全部足迹",
                ::showAll,
            )
        }
        byDay.forEach { (day, entries) ->
            item(key = "date:$day", contentType = "day") {
                Text(
                    dayLabel.format(day),
                    modifier = Modifier.padding(top = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = Muted,
                )
            }
            items(entries, key = JournalEntry::key, contentType = { "entry" }) { entry ->
                HistoryCard(entry) { id ->
                    focus.clearFocus()
                    viewModel.openAttempt(id)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryCard(entry: JournalEntry, onOpen: (String) -> Unit) {
    val attempt = entry.attempt
    val item = attempt?.item
    val glyph = when {
        item == null -> Glyph.Game
        item.foodCategory != null && item.foodCategory != FoodCategory.MEAL -> Glyph.Drink
        else -> item.scene.glyph()
    }
    val status = when (entry.group) {
        JournalGroup.GAME -> "已通关"
        JournalGroup.COMPLETED -> attempt?.feedback?.label() ?: "试过了"
        else -> "想尝试"
    }
    val modifier = if (attempt == null) Modifier else Modifier.clip(Corner).clickable(
        role = Role.Button, onClickLabel = "查看详情", onClick = { onOpen(attempt.id) },
    )
    Panel(modifier) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryArt(glyph, Modifier.size(52.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = Ink)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val done = entry.group != JournalGroup.PENDING
                    Tag(status, if (done) Glyph.Check else null, if (done) Mint else Butter)
                    val detail = listOfNotNull(item?.brand ?: item?.city, hourLabel.format(entry.time))
                    Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
            if (attempt != null) Mark(Glyph.Arrow, Modifier.size(18.dp), Forest)
        }
    }
}
