package com.trysomethingdifferent.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

private const val BUBBLE_GRID_SIZE = 4
private const val BUBBLE_COUNT = BUBBLE_GRID_SIZE * BUBBLE_GRID_SIZE
private val bubbleColors = listOf(Lilac, Butter, Salmon, Mint)

@Composable
internal fun GameHub(onDeduction: () -> Unit, onRelax: () -> Unit) {
    Panel(color = Lilac) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow("推理")
                Mark(Glyph.Game, Modifier.size(32.dp), Plum)
            }
            SectionTitle("三句话找矛盾")
            Text("读完三条证词，找出对不上的那一句。", color = Ink, style = MaterialTheme.typography.bodyLarge)
            Primary("开始推理", onDeduction, glyph = Glyph.Arrow)
        }
    }

    Panel(color = Mint) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow("解压", Spruce)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    BubbleArt(Lilac, 0f, Modifier.size(25.dp))
                    BubbleArt(Butter, 0f, Modifier.size(25.dp))
                    BubbleArt(Salmon, 0f, Modifier.size(25.dp))
                }
            }
            SectionTitle("戳泡泡")
            Text("一板 16 个泡泡，轻轻点一下就破。按自己的节奏玩。", color = Ink, style = MaterialTheme.typography.bodyLarge)
            Primary("去戳泡泡", onRelax, glyph = Glyph.Arrow, color = Spruce)
        }
    }
}

@Composable
internal fun RelaxScreen(onExit: () -> Unit) {
    var poppedMask by rememberSaveable { mutableIntStateOf(0) }
    val poppedCount = Integer.bitCount(poppedMask)
    val complete = poppedCount == BUBBLE_COUNT
    val haptics = LocalHapticFeedback.current

    Panel(color = Mint) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Eyebrow("戳泡泡", Spruce)
            SectionTitle(if (complete) "这一板戳完了" else "点一下，戳破一个")
            Text(
                "已戳 $poppedCount / $BUBBLE_COUNT",
                color = Ink,
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { poppedCount.toFloat() / BUBBLE_COUNT },
                modifier = Modifier.fillMaxWidth(),
                color = Spruce,
                trackColor = WhitePaper,
            )
        }
    }

    Panel {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(BUBBLE_GRID_SIZE) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(BUBBLE_GRID_SIZE) { column ->
                        val index = row * BUBBLE_GRID_SIZE + column
                        val bit = 1 shl index
                        val popped = poppedMask and bit != 0
                        BubbleCell(
                            index = index,
                            popped = popped,
                            tint = bubbleColors[(row + column) % bubbleColors.size],
                            modifier = Modifier.weight(1f),
                            onPop = {
                                if (poppedMask and bit == 0) {
                                    poppedMask = poppedMask or bit
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (complete) {
        Primary("再来一板", { poppedMask = 0 }, Modifier.fillMaxWidth(), glyph = Glyph.Refresh)
    } else if (poppedCount > 0) {
        Secondary("重来", { poppedMask = 0 }, Modifier.fillMaxWidth(), glyph = Glyph.Refresh)
    }
    Secondary("返回游戏", onExit, Modifier.fillMaxWidth(), glyph = Glyph.Back)
}

@Composable
private fun BubbleCell(
    index: Int,
    popped: Boolean,
    tint: Color,
    modifier: Modifier,
    onPop: () -> Unit,
) {
    val transition by animateFloatAsState(
        targetValue = if (popped) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "bubble pop",
    )
    Box(
        modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(Paper)
            .clickable(enabled = !popped, role = Role.Button, onClickLabel = "戳破", onClick = onPop)
            .semantics {
                contentDescription = "第 ${index + 1} 个泡泡"
                stateDescription = if (popped) "已戳破" else "未戳破"
            },
        contentAlignment = Alignment.Center,
    ) {
        BubbleArt(tint, transition, Modifier.fillMaxWidth().aspectRatio(1f))
    }
}

@Composable
private fun BubbleArt(tint: Color, transition: Float, modifier: Modifier) {
    Canvas(modifier) {
        val baseRadius = size.minDimension * 0.42f
        val remaining = 1f - transition
        val radius = baseRadius * (1f - 0.5f * transition)
        drawCircle(
            color = Line.copy(alpha = transition),
            radius = baseRadius * 0.62f,
            style = Stroke(width = baseRadius * 0.05f),
        )
        if (remaining > 0f) {
            drawCircle(
                color = tint.copy(alpha = 0.48f * remaining),
                radius = radius,
                center = center + Offset(0f, size.minDimension * 0.035f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WhitePaper, tint, tint.copy(alpha = 0.9f), Plum.copy(alpha = 0.35f)),
                    center = center - Offset(radius * 0.24f, radius * 0.3f),
                    radius = radius * 1.35f,
                ),
                radius = radius,
                alpha = remaining,
            )
            drawCircle(
                color = WhitePaper.copy(alpha = 0.85f * remaining),
                radius = radius * 0.13f,
                center = center - Offset(radius * 0.34f, radius * 0.34f),
            )
        }
    }
}
