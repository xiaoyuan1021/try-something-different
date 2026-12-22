package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun GameHub(onRelax: () -> Unit, onMerge: () -> Unit, onStarLetters: () -> Unit, onGardenQueens: () -> Unit) {
    val context = LocalContext.current.applicationContext
    fun savedRound(game: String) = context.getSharedPreferences(game, 0).getString("round", null)
    val garden = remember(context) { GardenRound.restore(savedRound("garden-queens")) }
    val letters = remember(context) { StarLettersRound.restore(savedRound("star-letters")) }
    val tea = remember(context) { restoreMergeRound(savedRound("merge2048")) }

    GameEntry("花园皇后", "推理出每顶皇冠的位置。",
        garden?.let { "第 ${gardenPuzzles.indexOf(it.puzzle) + 1} 关 · 已放 ${it.crowns.size} 顶" }
            ?: "逻辑推理 · ${gardenPuzzles.size} 关", Mint, onGardenQueens) {
        Column(Modifier.rotate(-8f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val colors = listOf(WhitePaper, Citrus, Salmon, Color(0xFFA2D0FF))
            listOf("001", "211", "233").forEachIndexed { y, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    line.forEachIndexed { x, tile ->
                        Box(Modifier.size(22.dp).background(colors[tile.digitToInt()], RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center) {
                            if (x == 1 && y == 1) Mark(Glyph.Crown, Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
    GameEntry("星河来信", "配对星座，收集夜空来信。",
        letters?.let { "已收集 ${it.pairCount} / $STAR_LETTER_PAIRS 封" } ?: "记忆配对 · $STAR_LETTER_PAIRS 封信",
        Glyph.Game.categoryTint, onStarLetters) {
        Canvas(Modifier.size(74.dp).rotate(8f).background(Color(0xFF19345A), Corner)) {
            drawConstellation(letterConstellations[1], lit = true)
        }
    }
    GameEntry("茶饮进化 · 2048", "滑动合并，解锁下一杯。",
        tea?.let { "本局 ${it.board.score} 分" } ?: "滑动合成 · 12 阶茶饮", Butter, onMerge) {
        TeaTilePreview(2048, Modifier.size(76.dp).rotate(-8f))
    }
    GameEntry("戳泡泡", "多指连戳，听水滴变调。",
        "指尖解压 · 不计时", Color(0xFFDCEFFA), onRelax) {
        Box(Modifier.size(80.dp).background(Color(0xFF214C53), CircleShape)) {
            BubbleArt(1, Modifier.size(45.dp).align(Alignment.CenterStart))
            BubbleArt(3, Modifier.size(32.dp).align(Alignment.TopEnd))
            BubbleArt(2, Modifier.size(38.dp).align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun GameEntry(
    name: String,
    description: String,
    progress: String,
    color: Color,
    onOpen: () -> Unit,
    art: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 128.dp).clip(Corner).background(color)
            .clickable(role = Role.Button, onClickLabel = "打开$name", onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle(name)
            Text(description, color = Ink, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(progress, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = Forest)
                Mark(Glyph.Arrow, Modifier.size(16.dp), Forest)
            }
        }
        art()
    }
}
