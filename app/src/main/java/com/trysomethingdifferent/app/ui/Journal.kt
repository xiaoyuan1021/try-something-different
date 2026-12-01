package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.data.Attempt
import com.trysomethingdifferent.app.data.AttemptStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HistoryScreen(state: AppState, viewModel: AppViewModel) {
    val pending = state.history.filter { it.status == AttemptStatus.PENDING }
    val completed = state.history.filter { it.status == AttemptStatus.COMPLETED }
    if (pending.isEmpty() && completed.isEmpty() && state.completedPuzzles.isEmpty()) {
        Panel(color = Lilac) {
            Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Mark(Glyph.History, Modifier.size(30.dp), Plum)
                SectionTitle("从一次尝试开始")
                MutedText("选中的建议和尝试过的事都会留在这里。")
                Primary("返回首页", viewModel::goHome, glyph = Glyph.Home)
            }
        }
    }
    if (pending.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("想尝试")
            pending.sortedByDescending { it.createdAt }.forEach { attempt -> HistoryCard(attempt) { viewModel.openAttempt(attempt.id) } }
        }
    }
    if (completed.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("试过了")
            completed.sortedByDescending { it.completedAt }.forEach { attempt -> HistoryCard(attempt) { viewModel.openAttempt(attempt.id) } }
        }
    }
    if (state.completedPuzzles.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("往期游戏记录")
            state.completedPuzzles.sortedByDescending { it.completedAt }.forEach { puzzle ->
                Panel {
                    Row(Modifier.padding(15.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                        HistoryMark(Glyph.Game, Lilac)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(puzzle.title, style = MaterialTheme.typography.titleMedium, color = Ink)
                            MutedText(formatDate(puzzle.completedAt))
                        }
                        Tag("已完成", Glyph.Check, Mint)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(attempt: Attempt, open: () -> Unit) {
    Panel(Modifier.clip(Corner).clickable(role = Role.Button, onClick = open)) {
        Row(Modifier.padding(15.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
            HistoryMark(attempt.item.scene.glyph(), attempt.item.scene.tint())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(attempt.item.title, style = MaterialTheme.typography.titleMedium, color = Ink)
                val date = formatDate(attempt.completedAt ?: attempt.createdAt)
                MutedText(attempt.feedback?.let { "$date · ${it.label()}" } ?: date)
            }
            Mark(Glyph.Arrow, color = Plum)
        }
    }
}

@Composable
private fun HistoryMark(glyph: Glyph, tint: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint), contentAlignment = Alignment.Center) {
        Mark(glyph, color = Plum)
    }
}

private fun formatDate(time: Long): String = SimpleDateFormat("M月d日 HH:mm", Locale.SIMPLIFIED_CHINESE).format(Date(time))
