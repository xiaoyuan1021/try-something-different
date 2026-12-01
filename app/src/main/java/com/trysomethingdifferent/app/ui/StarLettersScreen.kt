package com.trysomethingdifferent.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val starNight = Color(0xFF111A34)
private val starWhite = Color(0xFFFAF4ED)
private val starSoft = Color(0xFFCBC9E6)
private val starGold = Color(0xFFFFD791)
private val cardShape = RoundedCornerShape(13.dp)
private val cardGap = 7.dp

private data class MatchedTrail(val start: Int, val end: Int, val constellation: Int)

@Composable
internal fun StarLettersScreen() {
    val application = LocalContext.current.applicationContext
    val preferences = remember(application) { application.getSharedPreferences("star-letters", 0) }
    val restored = remember(preferences) { StarLettersRound.restore(preferences.getString("round", null)) }
    var round by remember(preferences) { mutableStateOf(restored ?: StarLettersRound.fresh()) }
    var reading by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmReplay by rememberSaveable { mutableStateOf(false) }
    var boardGeneration by remember { mutableIntStateOf(0) }
    var trail by remember { mutableStateOf<MatchedTrail?>(null) }

    fun save(next: StarLettersRound) {
        round = next
        preferences.edit().putString("round", next.encode()).apply()
    }

    fun newRound() {
        reading = null
        trail = null
        boardGeneration++
        save(StarLettersRound.fresh())
    }

    fun tap(index: Int) {
        val previous = round
        if (previous.isLit(index)) {
            reading = previous.cards[index]
            return
        }
        val next = previous.reveal(index)
        if (next == previous) return
        if (next.lit != previous.lit) {
            val start = requireNotNull(previous.first)
            val constellation = previous.cards[index]
            trail = MatchedTrail(start, index, constellation)
            reading = constellation
        }
        save(next)
    }

    LaunchedEffect(preferences) {
        if (restored == null) save(round)
    }
    val unpaired = round.takeIf { it.second != null }
    LaunchedEffect(unpaired) {
        if (unpaired != null) {
            delay(640)
            if (round == unpaired) save(unpaired.closeUnpaired())
        }
    }
    val trailPosition = remember { Animatable(1f) }
    LaunchedEffect(trail) {
        val active = trail ?: return@LaunchedEffect
        trailPosition.snapTo(0f)
        trailPosition.animateTo(1f, tween(740))
        if (trail == active) trail = null
    }

    val openedLetter = reading?.takeIf(round::hasLetter) ?: round.latestLetter
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 428.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            StarLettersHeader(round) {
                if (round.complete || (round.pairCount == 0 && round.first == null)) newRound()
                else confirmReplay = true
            }
            key(boardGeneration) {
                StarLettersBoard(round, trail, trailPosition, ::tap)
            }
            StarLetterReading(openedLetter?.let(letterConstellations::get), round.complete)
        }
    }

    if (confirmReplay) {
        AlertDialog(
            onDismissRequest = { confirmReplay = false },
            title = { Text("重新洗牌？") },
            text = { Text("会开始一局新的星河来信。") },
            confirmButton = { TextButton(onClick = { newRound(); confirmReplay = false }) { Text("重新洗牌") } },
            dismissButton = { TextButton(onClick = { confirmReplay = false }) { Text("继续这局") } },
        )
    }
}

@Composable
private fun StarLettersHeader(round: StarLettersRound, onReplay: () -> Unit) {
    val background = Brush.linearGradient(listOf(starNight, Color(0xFF2A254C), Color(0xFF244658)))
    Box(Modifier.fillMaxWidth().clip(Corner).background(background)) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color(0xFF9F87F1).copy(alpha = .11f), size.width * .27f, Offset(size.width * .90f, size.height * .35f))
            drawCircle(Color(0xFF80EBDC).copy(alpha = .07f), size.width * .20f, Offset(size.width * .91f, size.height * .95f))
            drawLetterSpark(Offset(size.width * .81f, size.height * .62f), 10.dp.toPx(), starGold.copy(alpha = .62f))
            drawLetterSpark(Offset(size.width * .89f, size.height * .78f), 5.dp.toPx(), starSoft.copy(alpha = .58f))
            drawCircle(starSoft.copy(alpha = .58f), 1.dp.toPx(), Offset(size.width * .74f, size.height * .80f))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (round.complete) "八封信，都已送达。" else "翻开两张牌，找出相同的星座。",
                    Modifier.weight(1f), color = starWhite,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onReplay) { Text(if (round.complete) "再玩一局" else "重玩", color = starGold) }
            }
            Row(
                Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Canvas(Modifier.size(width = 105.dp, height = 14.dp)) {
                    repeat(STAR_LETTER_PAIRS) { index ->
                        val spark = Offset((index + .50f) * size.width / STAR_LETTER_PAIRS, size.height / 2f)
                        val lit = round.hasLetter(index)
                        val hue = if (lit) letterConstellations[index].light else starSoft.copy(alpha = .36f)
                        drawLetterSpark(spark, if (lit) 5.4.dp.toPx() else 3.3.dp.toPx(), hue)
                    }
                }
                Text(
                    "已点亮 ${round.pairCount} / $STAR_LETTER_PAIRS",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = starSoft, style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun StarLettersBoard(
    round: StarLettersRound,
    trail: MatchedTrail?,
    trailPosition: Animatable<Float, AnimationVector1D>,
    onTap: (Int) -> Unit,
) {
    Box(Modifier.fillMaxWidth().semantics {
        contentDescription = "星座牌局"
        collectionInfo = CollectionInfo(rowCount = STAR_LETTER_ROWS, columnCount = STAR_LETTER_ROWS)
    }) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(cardGap)) {
            repeat(STAR_LETTER_ROWS) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(cardGap)) {
                    repeat(STAR_LETTER_ROWS) { col ->
                        val index = row * STAR_LETTER_ROWS + col
                        StarLetterCard(
                            index = index,
                            constellation = letterConstellations[round.cards[index]],
                            match = round.isLit(index),
                            faceUp = round.faceUp(index),
                            onTap = { onTap(index) },
                            modifier = Modifier.weight(1f).aspectRatio(1.08f),
                        )
                    }
                }
            }
        }
        if (trail != null) Canvas(Modifier.matchParentSize()) {
            val progress = trailPosition.value
            if (progress >= 1f) return@Canvas
            val gap = cardGap.toPx()
            val cellWidth = (size.width - gap * (STAR_LETTER_ROWS - 1)) / STAR_LETTER_ROWS
            val cellHeight = (size.height - gap * (STAR_LETTER_ROWS - 1)) / STAR_LETTER_ROWS
            fun cardCenter(index: Int): Offset = Offset(
                (cellWidth + gap) * (index % STAR_LETTER_ROWS) + cellWidth / 2f,
                (cellHeight + gap) * (index / STAR_LETTER_ROWS) + cellHeight / 2f,
            )
            val start = cardCenter(trail.start)
            val end = cardCenter(trail.end)
            val reveal = (progress * 2.30f).coerceAtMost(1f)
            val opacity = (1f - progress).coerceAtMost(.82f)
            val beacon = start + (end - start) * reveal
            val light = letterConstellations[trail.constellation].light
            drawLine(light.copy(alpha = opacity * .24f), start, beacon, 8.dp.toPx(), StrokeCap.Round)
            drawLine(light.copy(alpha = opacity), start, beacon, 2.dp.toPx(), StrokeCap.Round)
            drawLetterSpark(beacon, (6f + 6f * opacity).dp.toPx(), starWhite.copy(alpha = opacity))
        }
    }
}

@Composable
private fun StarLetterCard(
    index: Int,
    constellation: LetterConstellation,
    match: Boolean,
    faceUp: Boolean,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val flip by animateFloatAsState(if (faceUp) 1f else 0f, tween(230, easing = FastOutSlowInEasing), label = "星座翻牌")
    val shown = flip >= .50f
    val name = when {
        match -> "第 ${index + 1} 张，${constellation.name}，已配对"
        faceUp -> "第 ${index + 1} 张，${constellation.name}，已翻开"
        else -> "第 ${index + 1} 张，未翻开"
    }
    Box(
        modifier.semantics { contentDescription = name }
            .clip(cardShape)
            .clickable(
                enabled = match || !faceUp, role = Role.Button,
                onClickLabel = if (match) "重读来信" else "翻开星座牌",
                onClick = onTap,
            ),
    ) {
        val cardColor = if (shown && match) constellation.light else starSoft
        Column(
            Modifier.fillMaxSize().graphicsLayer {
                rotationY = (if (flip < .5f) flip else flip - 1f) * 180f
                cameraDistance = 74f * density
            }.clip(cardShape).background(
                Brush.linearGradient(if (shown) listOf(starNight, Color(0xFF262646))
                    else listOf(Color(0xFF30324F), Color(0xFF242744))),
            ).border(1.dp, cardColor.copy(alpha = if (shown && match) .66f else .34f), cardShape)
                .clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (shown) {
                Canvas(Modifier.fillMaxWidth(.79f).weight(1f).padding(top = 4.dp)) { drawConstellation(constellation, match) }
                Text(constellation.name, Modifier.padding(bottom = 4.dp), color = constellation.light,
                    fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    val extent = size.minDimension
                    val envelope = Size(extent * .45f, extent * .30f)
                    val start = center - Offset(envelope.width / 2f, envelope.height / 2f)
                    val thread = starSoft.copy(alpha = .57f)
                    drawRoundRect(thread, start, envelope, CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                    drawLine(thread, start + Offset(3.dp.toPx(), 3.dp.toPx()), center, 1.dp.toPx())
                    drawLine(thread, start + Offset(envelope.width - 3.dp.toPx(), 3.dp.toPx()), center, 1.dp.toPx())
                    drawLetterSpark(center, extent * .082f, starGold)
                }
            }
        }
    }
}

@Composable
private fun StarLetterReading(letter: LetterConstellation?, complete: Boolean) {
    val status = if (letter == null) "每对星座都藏着一封来信。" else letter.message
    Row(
        Modifier.fillMaxWidth().clip(Corner).background(Color(0xFFF4EAF5))
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 13.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(starNight)) {
            if (letter != null) drawConstellation(letter, true)
            else drawLetterSpark(center, size.minDimension * .25f, starGold)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                letter?.let { "${it.name}的来信" } ?: "星河邮筒",
                color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            )
            Text(status, color = Ink, style = MaterialTheme.typography.bodySmall)
            if (complete) Text("点亮的星座可以重读。", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
