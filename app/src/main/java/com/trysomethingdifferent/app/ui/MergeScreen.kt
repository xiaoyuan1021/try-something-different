package com.trysomethingdifferent.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

private data class MergeRound(val board: MergeBoard, val previous: MergeBoard? = null) {
    fun encode(): String = JSONObject().put("board", board.json()).apply {
        previous?.let { put("previous", it.json()) }
    }.toString()

    companion object {
        fun restore(raw: String?): MergeRound? = runCatching {
            val json = JSONObject(raw ?: return null)
            MergeRound(json.getJSONObject("board").board(), json.optJSONObject("previous")?.board())
        }.getOrNull()
    }
}

private fun MergeBoard.json() = JSONObject().put("tiles", JSONArray(tiles)).put("score", score)
private fun JSONObject.board(): MergeBoard {
    val tiles = getJSONArray("tiles")
    return MergeBoard(List(tiles.length()) { tiles.getInt(it) }, getLong("score"))
}

@Composable
internal fun MergeScreen() {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("merge2048", 0) }
    var round by remember(preferences) {
        mutableStateOf(MergeRound.restore(preferences.getString("round", null)) ?: MergeRound(MergeBoard.fresh()))
    }
    // Save even a newly dealt board, so leaving before the first swipe resumes the same round.
    fun save(next: MergeRound) {
        round = next
        preferences.edit().putString("round", next.encode()).apply()
    }
    LaunchedEffect(Unit) { if (!preferences.contains("round")) save(round) }
    fun move(direction: Slide) {
        val board = round.board.move(direction)
        if (board != round.board) save(MergeRound(board, round.board))
    }

    var confirming by rememberSaveable { mutableStateOf(false) }
    val board = round.board
    val maxTile = board.tiles.max()
    Panel(color = Mint) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("得分 ${board.score}   ·   最大方块 $maxTile", style = MaterialTheme.typography.titleMedium, color = Spruce)
            MutedText(when {
                !board.canMove -> "棋盘满了。可以撤销上一步，或者开一局新的。"
                maxTile >= 2048 -> "合出 2048 了！你可以继续往上合。"
                else -> "上下左右滑动，让相同数字相遇。"
            })
        }
    }

    val submit by rememberUpdatedState(::move)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 400.dp).fillMaxWidth().aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp)).background(Color(0xFFD7D3C4))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val start = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val origin = start.position
                            var delta = Offset.Zero
                            var released = false
                            val threshold = viewConfiguration.touchSlop
                            do {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == start.id } ?: break
                                if (change.isConsumed) break
                                delta = change.position - origin
                                released = !change.pressed
                                if (delta.getDistance() >= threshold) change.consume()
                            } while (change.pressed)
                            if (released && delta.getDistance() >= threshold) {
                                submit(if (abs(delta.x) > abs(delta.y)) {
                                    if (delta.x > 0) Slide.RIGHT else Slide.LEFT
                                } else {
                                    if (delta.y > 0) Slide.DOWN else Slide.UP
                                })
                            }
                        }
                    }.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                board.tiles.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { value ->
                            val background by animateColorAsState(tileColor(value), label = "方块")
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(background),
                                contentAlignment = Alignment.Center) {
                                if (value != 0) Text(value.toString(), fontWeight = FontWeight.Bold,
                                    fontSize = (if (value >= 1000) 22 else 28).sp,
                                    color = if (value >= 64) WhitePaper else Ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(Triple("←", "向左滑", Slide.LEFT), Triple("↑", "向上滑", Slide.UP),
            Triple("↓", "向下滑", Slide.DOWN), Triple("→", "向右滑", Slide.RIGHT)).forEach { (arrow, label, direction) ->
            OutlinedButton(onClick = { move(direction) }, modifier = Modifier.semantics { contentDescription = label }) {
                Text(arrow)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = { round.previous?.let { save(MergeRound(it)) } }, enabled = round.previous != null) { Text("撤销一步") }
        TextButton(onClick = { confirming = true }) { Text("重新开局") }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("重新开一局？") },
        text = { Text("当前棋盘和分数将清空。") },
        confirmButton = { TextButton(onClick = { save(MergeRound(MergeBoard.fresh())); confirming = false }) { Text("开新局") } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("继续玩") } },
    )
}

private fun tileColor(value: Int): Color = when (value) {
    0 -> Color(0xFFE9E5D9)
    2 -> WhitePaper
    4 -> Butter
    8 -> Citrus
    16 -> Salmon
    32 -> Color(0xFFEBA484)
    64 -> Color(0xFF995539)
    128 -> Color(0xFF956382)
    256 -> Berry
    512 -> Color(0xFF536B50)
    1024 -> Spruce
    else -> Plum
}
