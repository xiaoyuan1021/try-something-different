package com.trysomethingdifferent.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

private val slideControls = listOf(
    Triple("←", "向左移动", Slide.LEFT),
    Triple("↑", "向上移动", Slide.UP),
    Triple("↓", "向下移动", Slide.DOWN),
    Triple("→", "向右移动", Slide.RIGHT),
)

@Composable
internal fun MergeScreen() {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) { context.getSharedPreferences("merge2048", 0) }
    val restored = remember(preferences) { MergeRound.restore(preferences.getString("round", null)) }
    var round by remember(preferences) { mutableStateOf(restored ?: MergeRound(MergeBoard.fresh())) }
    var highestSeen by remember(preferences) {
        mutableIntStateOf(maxOf(
            preferences.getInt("highestTea", 2),
            round.board.tiles.max(),
            round.previous?.tiles?.max() ?: 0,
        ))
    }
    var sound by remember(preferences) { mutableStateOf(preferences.getBoolean("teaSound", true)) }
    var vibration by remember(preferences) { mutableStateOf(preferences.getBoolean("teaVibration", true)) }
    var playback by remember { mutableStateOf<MergePlayback?>(null) }
    var queued by remember { mutableStateOf<Slide?>(null) }
    val feedback by rememberUpdatedState(rememberMergeFeedback(sound, vibration))

    fun save(next: MergeRound) {
        round = next
        highestSeen = maxOf(highestSeen, next.board.tiles.max())
        preferences.edit().putString("round", next.encode()).putInt("highestTea", highestSeen).apply()
    }

    fun move(direction: Slide) {
        if (playback != null) {
            queued = direction
            return
        }
        val before = round.board
        val turn = before.turn(direction) ?: return
        playback = MergePlayback(turn)
        save(MergeRound(turn.board, before))
        feedback(0)
    }

    fun reset(next: MergeRound) {
        playback = null
        queued = null
        save(next)
    }

    LaunchedEffect(preferences) {
        if (restored == null || !preferences.contains("highestTea")) save(round)
    }
    LaunchedEffect(playback) {
        val active = playback ?: return@LaunchedEffect
        active.progress.animateTo(COLLISION_FRAME, tween(durationMillis = 110, easing = FastOutSlowInEasing))
        active.turn.merges.maxOfOrNull { it.value }?.let(feedback)
        active.progress.animateTo(1f, tween(durationMillis = 135, easing = FastOutSlowInEasing))
        playback = null
        val pending = queued
        queued = null
        pending?.let(::move)
    }

    var confirming by rememberSaveable { mutableStateOf(false) }
    var showingCollection by rememberSaveable { mutableStateOf(false) }
    val board = round.board
    val maxTile = board.tiles.max()
    val canMove = remember(board) { board.canMove }
    Panel(color = Mint) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (maxTile > 0) TeaTilePreview(maxTile, Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text("本局最高", style = MaterialTheme.typography.labelMedium, color = Spruce)
                    Text(if (maxTile > 0) teaName(maxTile) else "空棋盘",
                        style = MaterialTheme.typography.titleMedium, color = Ink)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("得分", style = MaterialTheme.typography.labelMedium, color = Spruce)
                    Text(board.score.toString(), style = MaterialTheme.typography.titleLarge, color = Ink)
                }
            }
            MutedText(when {
                !canMove -> "棋盘满了。可以撤销一步，或重新开局。"
                maxTile >= 2048 -> "已经泡出星光茶盏，可以继续合成。"
                else -> "朝一个方向滑动，相同茶饮相遇就会升级。"
            }, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }

    MergeBoardView(board, playback, ::move)

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slideControls.forEach { (arrow, label, direction) ->
            OutlinedButton(
                onClick = { move(direction) },
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
                contentPadding = PaddingValues(8.dp),
            ) { Text(arrow, style = MaterialTheme.typography.titleMedium) }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = { round.previous?.let { reset(MergeRound(it)) } }, enabled = round.previous != null) {
            Text("撤销一步")
        }
        TextButton(onClick = { queued = null; confirming = true }) { Text("重新开局") }
        TextButton(onClick = { queued = null; showingCollection = true }) { Text("茶饮图鉴") }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = sound, onClick = {
            sound = !sound
            preferences.edit().putBoolean("teaSound", sound).apply()
        }, label = { Text("音效") })
        FilterChip(selected = vibration, onClick = {
            vibration = !vibration
            preferences.edit().putBoolean("teaVibration", vibration).apply()
        }, label = { Text("震动") })
    }

    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("重新开一局？") },
        text = { Text("当前棋盘和得分将清空。茶饮图鉴会保留。") },
        confirmButton = {
            TextButton(onClick = { reset(MergeRound(MergeBoard.fresh())); confirming = false }) { Text("开新局") }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("继续玩") } },
    )
    if (showingCollection) TeaCollection(highestSeen, onClose = { showingCollection = false })
}

@Composable
private fun TeaCollection(highest: Int, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("茶饮图鉴") },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().heightIn(max = 362.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(teaStages) { index, stage ->
                    val value = 2 shl index
                    val discovered = value <= highest
                    Column(
                        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                            contentDescription = "${stage.name}，${if (discovered) "已收集" else "未收集"}"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        TeaTilePreview(value, Modifier.size(48.dp).alpha(if (discovered) 1f else 0.52f))
                        Text(stage.name, style = MaterialTheme.typography.labelSmall, color = Ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("返回棋盘") } },
    )
}
