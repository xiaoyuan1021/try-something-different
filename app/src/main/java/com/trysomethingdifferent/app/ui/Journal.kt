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
                MutedText("选中的建议、尝试过的事和完成的游戏都会留在这里。")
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
            SectionTitle("玩过的题")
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

@Composable
internal fun GameScreen(state: AppState, viewModel: AppViewModel) {
    val puzzle = state.puzzle
    if (puzzle == null) {
        Panel(color = Lilac) {
            Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("暂时没有可用题目")
                Primary("重试", viewModel::startDeduction, glyph = Glyph.Refresh)
                Secondary("返回首页", viewModel::goHome)
            }
        }
        return
    }

    var selectedOption by rememberSaveable(puzzle.id) { mutableStateOf<String?>(null) }
    val submitted = state.submittedOptionId
    Panel(color = Lilac) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("三句话找矛盾", Plum)
                Tag("约 3 分钟", Glyph.Time)
            }
            Text(puzzle.title, style = MaterialTheme.typography.headlineMedium, color = Ink)
            Text("看完三条证词，选出唯一自相矛盾的一项。", style = MaterialTheme.typography.bodyMedium, color = Ink)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        SectionTitle("证词")
        Panel {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                puzzle.statements.forEachIndexed { index, statement ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Tag((index + 1).toString(), color = Lilac)
                        Text(statement, Modifier.weight(1f).padding(top = 3.dp), style = MaterialTheme.typography.bodyMedium, color = Ink)
                    }
                }
            }
        }
    }

    if (submitted != null) {
        val correct = puzzle.correctOptionId == submitted
        Panel(color = if (correct) Mint else Butter) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("本局结束", Plum)
                SectionTitle(if (correct) "答对了" else "来看看答案")
                Text(puzzle.explanation, style = MaterialTheme.typography.bodyLarge, color = Ink)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(if (submitted == null) "请选择一项" else "答案选项")
        puzzle.options.forEachIndexed { index, option ->
            val chosen = (submitted ?: selectedOption) == option.id
            val correct = submitted != null && puzzle.correctOptionId == option.id
            val label = ('A' + index).toString()
            val indicator = when {
                correct -> "正确答案"
                submitted != null && chosen -> "你的选择"
                else -> null
            }
            val optionClick = if (submitted == null) {
                Modifier.clickable(role = Role.RadioButton) { selectedOption = option.id }.semantics { selected = chosen }
            } else Modifier
            Panel(Modifier.clip(Corner).then(optionClick), color = when {
                correct -> Mint
                submitted != null && chosen -> Salmon
                chosen -> Lilac
                else -> WhitePaper
            }) {
                Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(label, color = if (chosen && submitted == null) WhitePaper else Paper)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(option.text, style = MaterialTheme.typography.bodyMedium, color = Ink)
                        indicator?.let { Eyebrow(it, Plum) }
                    }
                    if (correct || (chosen && submitted == null)) Mark(Glyph.Check, color = Plum)
                }
            }
        }
    }

    if (submitted == null) {
        Primary("提交答案", { selectedOption?.let(viewModel::submit) }, Modifier.fillMaxWidth(), glyph = Glyph.Check, enabled = selectedOption != null)
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Secondary("返回首页", viewModel::goHome, Modifier.weight(1f), glyph = Glyph.Home)
            Primary("再玩一题", viewModel::nextPuzzle, Modifier.weight(1f), glyph = Glyph.Arrow)
        }
    }
}
