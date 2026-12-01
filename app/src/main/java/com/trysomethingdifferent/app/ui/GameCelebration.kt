package com.trysomethingdifferent.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun GameMilestoneBanner(
    title: String,
    detail: String,
    background: Color,
    modifier: Modifier = Modifier,
    art: @Composable () -> Unit,
) {
    val entrance = remember(title) { Animatable(0f) }
    LaunchedEffect(entrance) { entrance.animateTo(1f, tween(210, easing = FastOutSlowInEasing)) }
    Surface(
        modifier.graphicsLayer {
            alpha = entrance.value
            translationY = (1f - entrance.value) * 8.dp.toPx()
        }.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = Corner,
        color = background,
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            art()
            Column(Modifier.weight(1f, fill = false)) {
                Text(title, color = Ink, style = MaterialTheme.typography.titleSmall)
                Text(detail, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun GameEndingDialog(
    title: String,
    body: String,
    summary: String,
    backdrop: List<Color>,
    onDismiss: () -> Unit,
    art: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(Modifier.widthIn(max = 392.dp).fillMaxWidth().semantics { paneTitle = title }, shape = Corner, color = Paper) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(Modifier.fillMaxWidth().height(110.dp).clip(Corner).background(Brush.linearGradient(backdrop)),
                    contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val glow = Color.White.copy(alpha = .21f)
                        drawCircle(glow, size.height * .34f, center)
                        drawLetterSpark(Offset(size.width * .18f, size.height * .46f), 9.dp.toPx(), Color.White.copy(alpha = .74f))
                        drawLetterSpark(Offset(size.width * .82f, size.height * .28f), 7.dp.toPx(), Color.White.copy(alpha = .80f))
                        drawLetterSpark(Offset(size.width * .74f, size.height * .72f), 4.dp.toPx(), Color.White.copy(alpha = .66f))
                    }
                    art()
                }
                Text(title, Modifier.semantics { heading() }, color = Ink, style = MaterialTheme.typography.headlineSmall)
                Text(body, color = Ink, style = MaterialTheme.typography.bodyMedium)
                Text(summary, color = Muted, style = MaterialTheme.typography.labelLarge)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) { actions() }
            }
        }
    }
}
