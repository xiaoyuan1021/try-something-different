package com.trysomethingdifferent.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val plots = listOf(
    Color(0xFFBED8AE), Color(0xFFFFC3A2), Color(0xFFABD6EB), Color(0xFFCDBBE7),
    Color(0xFFEFDC94), Color(0xFFEFB5C2), Color(0xFF92CFC8), Color(0xFFB5C1EB),
)
private val conflictColor = Color(0xFF972B33)

@Composable
internal fun GardenQueensScreen() {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { context.getSharedPreferences("garden-queens", Context.MODE_PRIVATE) }
    var round by remember(preferences) {
        mutableStateOf(GardenRound.restore(preferences.getString("round", null)) ?: GardenRound.fresh())
    }
    val puzzle = round.puzzle
    val levelIndex = gardenPuzzles.indexOf(puzzle)
    var hint by rememberSaveable(puzzle.id) { mutableStateOf<Int?>(null) }
    var confirmRestart by rememberSaveable(puzzle.id) { mutableStateOf(false) }

    fun save(next: GardenRound) {
        hint = null
        confirmRestart = false
        round = next
        preferences.edit().putString("round", next.encode()).apply()
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 448.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("第 ${levelIndex + 1} / ${gardenPuzzles.size} 关", Modifier.weight(1f))
                Text("皇冠 ${round.crowns.size} / ${puzzle.size}", color = Spruce, style = MaterialTheme.typography.labelLarge)
            }
            MutedText("每行、每列、每块花田各放一顶皇冠。皇冠之间不能相邻，斜角也算。")
            GardenBoard(round, hint) { cell -> save(round.tap(cell)) }

            if (round.solved) {
                val last = levelIndex == gardenPuzzles.lastIndex
                Panel(color = Mint) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(if (last) "全部花田已完成" else "这一关的皇冠找齐了")
                        Primary(if (last) "从第一关再玩" else "下一关", {
                            val nextIndex = (levelIndex + 1) % gardenPuzzles.size
                            save(GardenRound.fresh(gardenPuzzles[nextIndex]))
                        }, glyph = Glyph.Arrow, color = Spruce)
                    }
                }
            } else {
                val cell = hint
                val message = when {
                    cell != null -> {
                        val where = "第 ${cell / puzzle.size + 1} 行第 ${cell % puzzle.size + 1} 列"
                        if (round.cells[cell] == GardenMark.CROWN) "移开${where}的皇冠。" else "${where}可以放皇冠。"
                    }
                    round.clashes.isNotEmpty() -> "红框里的皇冠互相冲突，点皇冠可以移除。"
                    else -> "点一下标 ×，再点放皇冠，第三次清空。"
                }
                Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (cell == null && round.clashes.isNotEmpty()) conflictColor else Ink,
                    style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Secondary("提示一步", onClick = { hint = round.hintCell() }, glyph = Glyph.Spark)
                    TextButton(onClick = { confirmRestart = true }, enabled = round.cells.any { it != GardenMark.EMPTY }) {
                        Text("重开本关")
                    }
                }
            }
            Text("关卡设计 · ${puzzle.author}", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("重开这一关？") },
            text = { Text("这块棋盘上的皇冠和标记将被清空。") },
            confirmButton = { TextButton(onClick = { save(GardenRound.fresh(puzzle)) }) { Text("重开") } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("继续玩") } },
        )
    }
}

@Composable
private fun GardenBoard(round: GardenRound, hint: Int?, onTap: (Int) -> Unit) {
    val puzzle = round.puzzle
    val n = puzzle.size
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).border(2.dp, Spruce, shape)
        .semantics { collectionInfo = CollectionInfo(n, n) }) {
        Column(Modifier.fillMaxSize()) {
            repeat(n) { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    repeat(n) { col ->
                        val cell = row * n + col
                        val region = puzzle.regions[cell]
                        val mark = round.cells[cell]
                        val clash = cell in round.clashes
                        val markName = when (mark) {
                            GardenMark.EMPTY -> "空格"
                            GardenMark.CROSS -> "已排除"
                            GardenMark.CROWN -> "皇冠"
                        }
                        Box(
                            Modifier.weight(1f).fillMaxHeight().background(plots[region - 'A'])
                                .clickable(enabled = !round.solved, role = Role.Button) { onTap(cell) }
                                .semantics {
                                    contentDescription = "第 ${row + 1} 行第 ${col + 1} 列，${region} 区"
                                    stateDescription = if (clash) "皇冠冲突" else markName
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (cell in puzzle.labelCells) {
                                Text(region.toString(), Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp)
                                    .clearAndSetSemantics {}, color = Spruce, fontSize = 10.sp, lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold)
                            }
                            when (mark) {
                                GardenMark.EMPTY -> Unit
                                GardenMark.CROSS -> Mark(Glyph.Close, Modifier.fillMaxSize(.35f), Spruce)
                                GardenMark.CROWN -> Mark(Glyph.Crown, Modifier.fillMaxSize(.66f), if (clash) conflictColor else Spruce)
                            }
                            if (clash || cell == hint) {
                                Box(Modifier.matchParentSize().padding(3.dp).border(
                                    2.dp, if (cell == hint) Spruce else conflictColor, RoundedCornerShape(5.dp),
                                ))
                            }
                        }
                    }
                }
            }
        }
        // Heavier boundaries and a letter per plot keep the regions legible without relying on color.
        Canvas(Modifier.matchParentSize()) {
            val step = size.width / n
            val thin = 1.dp.toPx()
            val thick = 2.5.dp.toPx()
            val gridColor = Spruce.copy(alpha = .24f)
            for (row in 0 until n) for (col in 0 until n) {
                val cell = row * n + col
                val topLeft = Offset(col * step, row * step)
                if (col > 0) {
                    val edge = puzzle.regions[cell] != puzzle.regions[cell - 1]
                    drawLine(if (edge) Spruce else gridColor, topLeft, topLeft + Offset(0f, step), if (edge) thick else thin)
                }
                if (row > 0) {
                    val edge = puzzle.regions[cell] != puzzle.regions[cell - n]
                    drawLine(if (edge) Spruce else gridColor, topLeft, topLeft + Offset(step, 0f), if (edge) thick else thin)
                }
            }
        }
    }
}
