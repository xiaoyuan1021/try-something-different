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
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private fun MergeRound.encode(): String = JSONObject().put("board", board.json()).put("hasWon", hasWon).apply {
    previous?.let { put("previous", it.json()) }
    endingPending?.let { put("endingPending", it.name) }
}.toString()

internal fun restoreMergeRound(raw: String?): MergeRound? = runCatching {
    val json = JSONObject(raw ?: return null)
    val board = json.getJSONObject("board").board()
    val previous = json.optJSONObject("previous")?.board()
    val round = MergeRound(board, previous)
    val won = if (json.optBoolean("hasWon")) round.copy(hasWon = true) else round
    won.restoreEnding(json.optString("endingPending"))
}.getOrNull()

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
    val restored = remember(preferences) { restoreMergeRound(preferences.getString("round", null)) }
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
    var newTier by remember { mutableIntStateOf(0) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var showingCollection by rememberSaveable { mutableStateOf(false) }
    val feedback by rememberUpdatedState(rememberMergeFeedback(sound, vibration))

    fun save(next: MergeRound) {
        round = next
        highestSeen = maxOf(highestSeen, next.board.tiles.max())
        preferences.edit().putString("round", next.encode()).putInt("highestTea", highestSeen).apply()
    }

    fun move(direction: Slide) {
        if (round.endingPending != null || confirming || showingCollection) return
        if (playback != null) {
            queued = direction
            return
        }
        val before = round.board
        val turn = before.turn(direction) ?: return
        val next = round.advance(turn.board)
        val moment = teaGameMoment(highestSeen, round, next)
        playback = MergePlayback(turn)
        save(next)
        if (moment?.ending != null) newTier = 0
        else moment?.newTier?.let { newTier = it }
        feedback(0)
    }

    fun reset(next: MergeRound) {
        playback = null
        queued = null
        newTier = 0
        save(next)
    }

    fun undo() {
        round.undo()?.let(::reset)
    }

    LaunchedEffect(preferences) {
        if (restored == null || !preferences.contains("highestTea")) save(round)
    }
    LaunchedEffect(newTier) {
        if (newTier != 0) {
            delay(GAME_MILESTONE_DURATION_MS)
            newTier = 0
        }
    }
    LaunchedEffect(playback) {
        val active = playback ?: return@LaunchedEffect
        active.progress.animateTo(COLLISION_FRAME, tween(durationMillis = 110, easing = FastOutSlowInEasing))
        active.turn.merges.maxOfOrNull { it.value }?.let(feedback)
        active.progress.animateTo(1f, tween(durationMillis = 135, easing = FastOutSlowInEasing))
        playback = null
        val pending = queued
        queued = null
        if (round.endingPending == null) pending?.let(::move)
    }

    val ending = round.endingPending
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
            if (newTier != 0 && canMove) {
                GameMilestoneBanner("泡出了${teaName(newTier)}", "已收进茶饮图鉴。", WhitePaper) {
                    TeaTilePreview(newTier, Modifier.size(30.dp))
                }
            } else {
                MutedText(when {
                    !canMove -> "棋盘满了。可以撤销一步，或重新开局。"
                    maxTile >= STAR_CUP_TILE -> "已经泡出星光茶盏，可以继续合成。"
                    else -> "朝一个方向滑动，相同茶饮相遇就会升级。"
                }, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }

    MergeBoardView(board, playback, ::move)

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slideControls.forEach { (arrow, label, direction) ->
            OutlinedButton(
                onClick = { move(direction) },
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
                enabled = ending == null,
                contentPadding = PaddingValues(8.dp),
            ) { Text(arrow, style = MaterialTheme.typography.titleMedium) }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = { if (round.endingPending == null) undo() }, enabled = round.previous != null && ending == null) {
            Text("撤销一步")
        }
        TextButton(onClick = {
            if (round.endingPending == null) {
                queued = null
                confirming = true
            }
        }, enabled = ending == null) { Text("重新开局") }
        TextButton(onClick = {
            if (round.endingPending == null) {
                queued = null
                showingCollection = true
            }
        }, enabled = ending == null) { Text("茶饮图鉴") }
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

    if (ending != null && playback == null) {
        TeaRoundCelebration(
            ending, maxTile, board.score, round.previous != null,
            onDismiss = {
                if (round.endingPending != null) {
                    queued = null
                    save(round.acknowledgeEnding())
                }
            },
            onUndo = { if (round.endingPending != null) undo() },
            onReplay = { if (round.endingPending != null) reset(MergeRound(MergeBoard.fresh())) },
        )
    } else if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("重新开一局？") },
        text = { Text("当前棋盘和得分将清空。茶饮图鉴会保留。") },
        confirmButton = {
            TextButton(onClick = { reset(MergeRound(MergeBoard.fresh())); confirming = false }) { Text("开新局") }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("继续玩") } },
    ) else if (showingCollection) TeaCollection(highestSeen, onClose = { showingCollection = false })
}

@Composable
private fun TeaRoundCelebration(
    result: TeaEnding,
    maxTile: Int,
    score: Long,
    canUndo: Boolean,
    onDismiss: () -> Unit,
    onUndo: () -> Unit,
    onReplay: () -> Unit,
) {
    val won = result != TeaEnding.BOARD_FULL
    val finished = result != TeaEnding.STAR_CUP
    GameEndingDialog(
        title = if (won) "第一盏星光茶盏" else "这一壶，慢慢泡完了",
        body = when (result) {
            TeaEnding.STAR_CUP -> "从一片嫩茶芽泡到星光落盏，先请自己喝一口。"
            TeaEnding.BOARD_FULL -> "最后一格也盛上了茶。先喝一口，棋盘会等你。"
            TeaEnding.STAR_CUP_AND_BOARD_FULL -> "星光落盏，棋盘也装满了。最后这一口，留给你慢慢喝。"
        },
        summary = "本局最高 ${teaName(maxTile)} · $score 分",
        backdrop = if (won) listOf(Forest, Spruce) else listOf(Spruce, Mint),
        onDismiss = onDismiss,
        art = { TeaTilePreview(if (won) STAR_CUP_TILE else maxTile, Modifier.size(76.dp)) },
    ) {
        if (!finished) {
            Primary("继续合成", onDismiss, Modifier.fillMaxWidth())
        } else if (canUndo) {
            Primary("撤销一步", onUndo, Modifier.fillMaxWidth())
            Secondary("重新开局", onReplay, Modifier.fillMaxWidth())
        } else {
            Primary("重新开局", onReplay, Modifier.fillMaxWidth())
        }
    }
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
