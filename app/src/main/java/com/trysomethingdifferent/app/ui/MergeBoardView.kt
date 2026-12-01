package com.trysomethingdifferent.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val trayBrush = Brush.verticalGradient(listOf(Color(0xFF243D37), Color(0xFF192F2C)))
private val traySlot = Color(0xFF527069).copy(alpha = 0.42f)
private val trayRim = Color(0xFFDCFAE9).copy(alpha = 0.18f)
private val brewSparkle = Color(0xFFFFEDB4)

internal const val COLLISION_FRAME = 0.58f

internal class MergePlayback(val turn: MergeTurn) {
    val progress = Animatable(0f)
}

@Composable
internal fun MergeBoardView(
    board: MergeBoard,
    playback: MergePlayback?,
    onSlide: (Slide) -> Unit,
) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    val submit by rememberUpdatedState(onSlide)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(25.dp))
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val direction = when (event.key) {
                        Key.DirectionLeft -> Slide.LEFT
                        Key.DirectionRight -> Slide.RIGHT
                        Key.DirectionUp -> Slide.UP
                        Key.DirectionDown -> Slide.DOWN
                        else -> return@onKeyEvent false
                    }
                    submit(direction)
                    true
                }.focusable()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var delta = Offset.Zero
                        var released = false
                        val threshold = maxOf(viewConfiguration.touchSlop, 12.dp.toPx())
                        do {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == first.id } ?: break
                            if (change.isConsumed) break
                            delta = change.position - first.position
                            released = !change.pressed
                            if (delta.getDistance() >= threshold) change.consume()
                        } while (change.pressed)
                        if (released && delta.getDistance() >= threshold) {
                            submit(
                                if (abs(delta.x) > abs(delta.y)) {
                                    if (delta.x > 0) Slide.RIGHT else Slide.LEFT
                                } else {
                                    if (delta.y > 0) Slide.DOWN else Slide.UP
                                },
                            )
                        }
                    }
                }.semantics {
                    contentDescription = "茶饮棋盘，四行四列"
                    collectionInfo = CollectionInfo(4, 4)
                },
        ) {
            Canvas(Modifier.matchParentSize()) { drawTray(board, playback) }
            Column(Modifier.matchParentSize().padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                board.tiles.chunked(4).forEachIndexed { row, values ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        values.forEachIndexed { column, value ->
                            Box(Modifier.weight(1f).fillMaxHeight().semantics {
                                collectionItemInfo = CollectionItemInfo(row, 1, column, 1)
                                contentDescription = if (value == 0) "空位" else "${teaName(value)}，$value"
                            })
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTray(board: MergeBoard, playback: MergePlayback?) {
    drawRoundRect(trayBrush, cornerRadius = CornerRadius(25.dp.toPx()))
    val inset = 9.dp.toPx()
    val gap = 6.dp.toPx()
    val edge = (size.width - 2f * inset - 3f * gap) / 4f
    if (edge <= 0f) return
    fun center(index: Int) = Offset(
        inset + edge / 2f + (index % 4) * (edge + gap),
        inset + edge / 2f + (index / 4) * (edge + gap),
    )

    for (index in board.tiles.indices) {
        val position = center(index) - Offset(edge / 2f, edge / 2f)
        val corner = CornerRadius(edge * 0.155f)
        drawRoundRect(traySlot, position, Size(edge, edge), corner)
        drawRoundRect(trayRim, position, Size(edge, edge), corner, style = Stroke(1.dp.toPx()))
    }

    val move = playback?.turn
    val progress = playback?.progress?.value ?: 1f
    if (move != null && progress < COLLISION_FRAME) {
        val fraction = progress / COLLISION_FRAME
        for ((from, to, value) in move.travel) {
            val origin = center(from)
            drawTeaTile(value, origin + (center(to) - origin) * fraction, edge)
        }
        return
    }

    val settling = ((progress - COLLISION_FRAME) / (1f - COLLISION_FRAME)).coerceIn(0f, 1f)
    for ((index, value) in board.tiles.withIndex()) {
        if (value == 0 || move?.merges?.any { it.index == index } == true) continue
        val zoom = if (move?.spawned == index) 0.32f + 0.68f * settling else 1f
        drawTeaTile(value, center(index), edge, zoom)
    }
    if (move != null) {
        for ((index, value) in move.merges) {
            val position = center(index)
            val pulse = sin(settling * PI).toFloat()
            drawTeaTile(value, position, edge, 1f + 0.16f * pulse)
            if (settling < 1f) drawMergeSparkles(position, edge, settling, value >= 128)
        }
    }
}

private fun DrawScope.drawMergeSparkles(origin: Offset, edge: Float, fraction: Float, rare: Boolean) {
    val rayCount = if (rare) 8 else 4
    val radius = edge * (0.33f + fraction * 0.35f)
    val color = brewSparkle.copy(alpha = (1f - fraction) * 0.92f)
    for (ray in 0 until rayCount) {
        val angle = PI * (2.0 * ray / rayCount + 0.25)
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        val center = origin + direction * radius
        val length = edge * (0.09f - 0.05f * fraction)
        drawLine(color, center, center + direction * length, 2.dp.toPx())
        if (rare) drawCircle(color, edge * 0.023f, center - direction * edge * 0.07f)
    }
}
