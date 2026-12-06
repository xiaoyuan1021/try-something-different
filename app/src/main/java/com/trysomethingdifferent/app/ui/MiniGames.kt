package com.trysomethingdifferent.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.trysomethingdifferent.app.R
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private val bubbleColors = listOf(
    Color(0xFF8BEAC9), Color(0xFF9FB9FF), Color(0xFFFFA5C6),
    Color(0xFFFFDB89), Color(0xFFBDA4FF), Color(0xFF83DCFA),
)
private val bubbleBrushes = bubbleColors.map { tint ->
    Brush.radialGradient(
        0f to WhitePaper.copy(alpha = 0.90f),
        0.34f to tint.copy(alpha = 0.68f),
        0.72f to tint.copy(alpha = 0.24f),
        1f to tint.copy(alpha = 0.82f),
        center = Offset(-0.45f, -0.44f),
        radius = 1.56f,
    )
}
private val fieldBrush = Brush.verticalGradient(listOf(Color(0xFF192638), Color(0xFF285051)))

@Composable
internal fun GameHub(onRelax: () -> Unit, onMerge: () -> Unit, onStarLetters: () -> Unit, onGardenQueens: () -> Unit) {
    Panel(color = Salmon) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("花园皇后", Modifier.weight(1f))
                Mark(Glyph.Crown, Modifier.size(34.dp), Spruce)
            }
            MutedText("每块花田藏着一个皇冠的位置，用排除法把它们找出来。")
            Primary("进入花园", onGardenQueens, glyph = Glyph.Crown, color = Spruce)
        }
    }

    Panel(color = Lilac) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("星河来信")
            MutedText("翻开两张相同的星座卡，让夜空亮起一封信。")
            Primary("去看星星", onStarLetters, glyph = Glyph.Spark)
        }
    }

    Panel(color = Butter) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("茶饮进化 · 2048", Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TeaTilePreview(32, Modifier.size(34.dp))
                    TeaTilePreview(2048, Modifier.size(39.dp))
                }
            }
            MutedText("滑动相同茶饮，从嫩茶芽合到星光茶盏。不计时，可以撤销和续玩。")
            Primary("开玩茶饮 2048", onMerge, glyph = Glyph.Game)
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
                    BubbleArt(1, Modifier.size(24.dp))
                    BubbleArt(3, Modifier.size(19.dp))
                    BubbleArt(2, Modifier.size(27.dp))
                }
            }
            SectionTitle("戳泡泡")
            Text("戳破漂浮的彩色泡泡，新的泡泡会继续升起。", color = Ink, style = MaterialTheme.typography.bodyLarge)
            Primary("去戳泡泡", onRelax, glyph = Glyph.Arrow, color = Spruce)
        }
    }
}

@Composable
internal fun RelaxScreen() {
    var poppedCount by rememberSaveable { mutableIntStateOf(0) }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    var milestone by remember { mutableStateOf<BubbleMilestone?>(null) }
    val density = LocalDensity.current.density
    val context = LocalContext.current.applicationContext
    val haptics = LocalHapticFeedback.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val field = remember { BubbleField() }
    val sprites = remember(density) { renderBubbleSprites(density) }
    // Mutating the simulation invalidates just the canvas, outside of composition and layout.
    val fieldFrame = remember(field) { mutableStateOf(field, neverEqualPolicy()) }
    var sound by remember { mutableStateOf<BubbleAudio?>(null) }
    DisposableEffect(context) {
        val audio = BubbleAudio(context)
        sound = audio
        onDispose { audio.release() }
    }

    val confirmPop by rememberUpdatedState { burst: BubbleBurst ->
        val previous = poppedCount
        poppedCount++
        bubbleGameMoment(previous, poppedCount)?.let { milestone = it }
        fieldFrame.value = field
        haptics.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackType.Confirm
            else HapticFeedbackType.VirtualKey,
        )
        if (soundEnabled && lifecycleState == Lifecycle.State.RESUMED) sound?.play(burst.radius)
    }
    val popVisible = {
        field.popVisible()?.also(confirmPop) != null
    }

    LaunchedEffect(milestone) {
        if (milestone != null) {
            delay(GAME_MILESTONE_DURATION_MS)
            milestone = null
        }
    }

    LaunchedEffect(field, lifecycleState) {
        if (lifecycleState != Lifecycle.State.RESUMED) {
            sound?.stopActive()
            return@LaunchedEffect
        }
        var previous = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                field.advance(((now - previous) / 1_000_000_000f).coerceAtMost(0.05f))
                previous = now
                fieldFrame.value = field
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("已戳破 $poppedCount", Modifier.weight(1f), color = Ink, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                soundEnabled = !soundEnabled
                if (!soundEnabled) sound?.stopActive()
            }) {
                Text(if (soundEnabled) "音效开" else "音效关")
            }
            TextButton(onClick = {
                field.reset()
                fieldFrame.value = field
                poppedCount = 0
                milestone = null
            }) {
                Text("重来")
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            Canvas(
                Modifier.fillMaxSize()
                    .clip(Corner)
                    .background(fieldBrush)
                    .onSizeChanged { size ->
                        field.resize(size.width / density, size.height / density)
                        fieldFrame.value = field
                    }
                    .pointerInput(field, density) {
                        awaitPointerEventScope {
                            while (true) {
                                for (press in awaitPointerEvent().changes) {
                                    if (!press.changedToDown()) continue
                                    val touch = press.position
                                    val burst = field.popAt(touch.x / density, touch.y / density) ?: continue
                                    press.consume()
                                    confirmPop(burst)
                                }
                            }
                        }
                    }
                    .onKeyEvent {
                        if (it.type == KeyEventType.KeyUp && (it.key == Key.Enter || it.key == Key.Spacebar)) {
                            popVisible()
                        } else false
                    }
                    .focusable()
                    .semantics {
                        contentDescription = "漂浮泡泡游戏区域"
                        onClick("戳破一个泡泡", popVisible)
                    },
            ) {
                val drawing = fieldFrame.value
                for (bubble in drawing.bubbles) {
                    drawBubbleSprite(sprites[bubble.colorIndex], Offset(bubble.x * density, bubble.y * density), bubble.radius * density)
                }
                for (burst in drawing.bursts) {
                    drawBurst(burst.colorIndex, Offset(burst.x * density, burst.y * density), burst.radius * density, burst.progress)
                }
            }
            milestone?.let { reward ->
                GameMilestoneBanner(
                    reward.title, "已戳破 ${reward.count} 个。还可以慢慢玩。", WhitePaper,
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 304.dp),
                ) {
                    Canvas(Modifier.size(30.dp)) { drawBubbleSprite(sprites[3], center, size.minDimension * 0.46f) }
                }
            }
        }
    }
}

@Composable
private fun BubbleArt(colorIndex: Int, modifier: Modifier) {
    Canvas(modifier) { drawBubble(colorIndex, center, size.minDimension * 0.46f) }
}

private fun renderBubbleSprites(density: Float): List<ImageBitmap> {
    val side = (80f * density).roundToInt().coerceIn(64, 256)
    val viewport = Size(side.toFloat(), side.toFloat())
    val drawScope = CanvasDrawScope()
    // Keep one sprite per colour. The translucent shading and highlights are painted once.
    return bubbleColors.indices.map { index ->
        ImageBitmap(side, side).also { bitmap ->
            drawScope.draw(Density(density), LayoutDirection.Ltr, BitmapCanvas(bitmap), viewport) {
                drawBubble(index, center, side / 2f)
            }
        }
    }
}

private fun DrawScope.drawBubbleSprite(sprite: ImageBitmap, center: Offset, radius: Float) {
    val diameter = (radius * 2f).roundToInt().coerceAtLeast(1)
    drawImage(
        image = sprite,
        dstOffset = IntOffset((center.x - diameter / 2f).roundToInt(), (center.y - diameter / 2f).roundToInt()),
        dstSize = IntSize(diameter, diameter),
        filterQuality = FilterQuality.Low,
    )
}

private fun DrawScope.drawBubble(colorIndex: Int, center: Offset, radius: Float) {
    val tint = bubbleColors[colorIndex]
    withTransform({
        translate(center.x, center.y)
        scale(radius, radius, pivot = Offset.Zero)
    }) {
        drawCircle(bubbleBrushes[colorIndex], radius = 1f, center = Offset.Zero)
        drawCircle(tint.copy(alpha = 0.86f), radius = 0.975f, center = Offset.Zero, style = Stroke(0.05f))
        drawArc(
            WhitePaper.copy(alpha = 0.56f), startAngle = 201f, sweepAngle = 74f, useCenter = false,
            topLeft = Offset(-0.81f, -0.81f), size = Size(1.62f, 1.62f), style = Stroke(0.065f),
        )
        drawCircle(WhitePaper.copy(alpha = 0.83f), radius = 0.115f, center = Offset(-0.35f, -0.4f))
        drawCircle(WhitePaper.copy(alpha = 0.36f), radius = 0.061f, center = Offset(0.47f, 0.39f))
    }
}

private fun DrawScope.drawBurst(colorIndex: Int, center: Offset, radius: Float, progress: Float) {
    val tint = bubbleColors[colorIndex]
    val remaining = 1f - progress
    val spread = 1f - remaining * remaining
    drawCircle(
        color = tint.copy(alpha = 0.9f * remaining),
        radius = radius * (0.88f + 0.8f * spread),
        center = center,
        style = Stroke(radius * (0.035f + 0.06f * remaining)),
    )
    drawCircle(WhitePaper.copy(alpha = remaining * remaining * 0.55f), radius * 0.58f, center)
    repeat(8) { index ->
        val angle = (index + colorIndex * 0.19f) * (Math.PI.toFloat() / 4f)
        val distance = radius * (0.75f + spread * if (index % 2 == 0) 1.4f else 0.97f)
        val position = center + Offset(cos(angle) * distance, sin(angle) * distance)
        drawCircle(tint.copy(alpha = remaining), radius * 0.125f * remaining, position)
    }
}

private const val BUBBLE_VOICES = 4
private const val BUBBLE_COMBO_WINDOW_MS = 360L
// Each source peaks below 47%, leaving headroom for four overlapping pops.
private const val BUBBLE_POP_VOLUME = 0.45f
private val bubbleComboPitch = floatArrayOf(1f, 1.025f, 1.05f, 1.08f, 1.06f, 1.03f)

private class BubbleAudio(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(BUBBLE_VOICES)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        ).build()
    private val ready = mutableSetOf<Int>()
    private val samples: IntArray
    private val streams = IntArray(BUBBLE_VOICES)
    private var streamSlot = 0
    private var nextSample = 0
    private var comboStep = 0
    private var lastPopAt = -BUBBLE_COMBO_WINDOW_MS - 1L

    init {
        pool.setOnLoadCompleteListener { _, sample, status -> if (status == 0) ready.add(sample) }
        samples = intArrayOf(
            pool.load(context, R.raw.bubble_pop, 1),
            pool.load(context, R.raw.bubble_pop_alt, 1),
        )
    }

    fun play(radius: Float) {
        val sample = samples[nextSample].takeIf { it in ready } ?: samples.firstOrNull { it in ready } ?: return
        val now = SystemClock.elapsedRealtime()
        comboStep = if (now - lastPopAt <= BUBBLE_COMBO_WINDOW_MS) (comboStep + 1) % bubbleComboPitch.size else 0
        lastPopAt = now
        val sizePitch = (1.26f - radius * 0.011f).coerceIn(0.82f, 1.11f)
        val stream = pool.play(sample, BUBBLE_POP_VOLUME, BUBBLE_POP_VOLUME, 1, 0, sizePitch * bubbleComboPitch[comboStep])
        if (stream != 0) {
            streams[streamSlot] = stream
            streamSlot = (streamSlot + 1) % streams.size
            nextSample = (nextSample + 1) % samples.size
        }
    }

    fun stopActive() {
        streams.forEach { if (it != 0) pool.stop(it) }
        streams.fill(0)
        lastPopAt = -BUBBLE_COMBO_WINDOW_MS - 1L
    }

    fun release() {
        pool.setOnLoadCompleteListener(null)
        pool.release()
    }
}
