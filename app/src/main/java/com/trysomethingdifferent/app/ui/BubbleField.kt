package com.trysomethingdifferent.app.ui

import kotlin.math.sin
import kotlin.random.Random

internal const val BUBBLE_COLOR_COUNT = 6

internal class BubbleField(private val random: Random = Random.Default) {
    private var width = 0f
    private var height = 0f
    private val floating = mutableListOf<FloatingBubble>()
    private val popping = mutableListOf<BubbleBurst>()
    val bubbles: List<FloatingBubble> get() = floating
    val bursts: List<BubbleBurst> get() = popping

    fun resize(width: Float, height: Float) {
        if (width == this.width && height == this.height) return
        this.width = width
        this.height = height
        reset()
    }

    fun reset() {
        floating.clear()
        popping.clear()
        if (width <= 0f || height <= 0f) return

        val count = (width * height / 13_000f).toInt().coerceIn(5, 12)
        repeat(count) { slot ->
            val fraction = (slot + random.between(0.25f, 0.75f)) / count
            floating += spawn(y = height * fraction)
        }
    }

    fun advance(seconds: Float) {
        if (seconds <= 0f) return
        for (index in floating.indices) {
            val bubble = floating[index]
            bubble.advance(seconds)
            if (bubble.y + bubble.radius < 0f) floating[index] = spawn()
        }
        for (burst in popping) burst.age += seconds
        popping.removeAll { it.progress >= 1f }
    }

    fun popAt(x: Float, y: Float): BubbleBurst? {
        if (x !in 0f..width || y !in 0f..height) return null
        var nearest = -1
        var nearestDistance = 24f * 24f
        for (index in floating.lastIndex downTo 0) {
            val bubble = floating[index]
            if (bubble.y + bubble.radius <= 0f || bubble.y - bubble.radius >= height) continue
            val dx = bubble.x - x
            val dy = bubble.y - y
            val distance = dx * dx + dy * dy
            if (distance <= bubble.radius * bubble.radius) return pop(index)
            if (distance < nearestDistance) {
                nearest = index
                nearestDistance = distance
            }
        }
        return pop(nearest)
    }

    fun popVisible(): BubbleBurst? = pop(floating.indexOfLast { it.y in 0f..height })

    private fun pop(index: Int): BubbleBurst? {
        if (index < 0) return null
        val bubble = floating.removeAt(index)
        val burst = BubbleBurst(bubble.x, bubble.y, bubble.radius, bubble.colorIndex)
        popping += burst
        floating.add(0, spawn())
        return burst
    }

    private fun spawn(y: Float? = null): FloatingBubble {
        val maxRadius = minOf(40f, minOf(width, height) * 0.23f)
        val radius = random.between(minOf(16f, maxRadius * 0.62f), maxRadius)
        val drift = minOf(random.between(8f, 34f), (width / 2f - radius).coerceAtLeast(0f))
        return FloatingBubble(
            anchor = random.between(radius + drift, width - radius - drift),
            y = y?.coerceIn(radius, height - radius) ?: (height + radius * random.between(0.4f, 1.35f)),
            radius = radius,
            colorIndex = random.nextInt(BUBBLE_COLOR_COUNT),
            speed = random.between(30f, 73f),
            drift = drift,
            frequency = random.between(0.75f, 1.65f),
            phase = random.between(0f, 2f * Math.PI.toFloat()),
        )
    }

    private fun Random.between(min: Float, max: Float): Float = min + nextFloat() * (max - min)
}

internal class FloatingBubble(
    private val anchor: Float,
    y: Float,
    val radius: Float,
    val colorIndex: Int,
    private val speed: Float,
    private val drift: Float,
    private val frequency: Float,
    phase: Float,
) {
    private var phase = phase
    val x: Float get() = anchor + drift * sin(phase)
    var y = y
        private set

    fun advance(seconds: Float) {
        y -= speed * seconds
        phase += frequency * seconds
    }
}

internal class BubbleBurst(val x: Float, val y: Float, val radius: Float, val colorIndex: Int) {
    var age = 0f
    val progress: Float get() = (age / 0.32f).coerceIn(0f, 1f)
}
