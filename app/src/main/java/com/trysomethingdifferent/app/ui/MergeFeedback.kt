package com.trysomethingdifferent.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.trysomethingdifferent.app.R

private enum class TeaCue(val sample: Int) {
    Slide(R.raw.tea_slide),
    Merge(R.raw.tea_merge_low),
    Double(R.raw.tea_merge_medium),
    Rare(R.raw.tea_merge_high),
}

@Composable
internal fun rememberMergeFeedback(sound: Boolean, vibration: Boolean): (Int) -> Unit {
    val context = LocalContext.current.applicationContext
    val haptics = LocalHapticFeedback.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var samples by remember { mutableStateOf<MergeAudio?>(null) }
    DisposableEffect(context, sound) {
        val enabled = if (sound) MergeAudio(context) else null
        samples = enabled
        onDispose { enabled?.release() }
    }
    return feedback@{ value ->
        if (lifecycleState != Lifecycle.State.RESUMED) return@feedback
        val cue = when {
            value >= 256 -> TeaCue.Rare
            value >= 32 -> TeaCue.Double
            value > 0 -> TeaCue.Merge
            else -> TeaCue.Slide
        }
        if (sound) samples?.play(cue, value)
        if (vibration) {
            val type = when (cue) {
                TeaCue.Slide -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackType.SegmentFrequentTick
                    else HapticFeedbackType.TextHandleMove
                TeaCue.Merge -> HapticFeedbackType.VirtualKey
                TeaCue.Double -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackType.Confirm
                    else HapticFeedbackType.LongPress
                TeaCue.Rare -> HapticFeedbackType.LongPress
            }
            haptics.performHapticFeedback(type)
        }
    }
}

private class MergeAudio(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build(),
    ).build()
    private val ready = mutableSetOf<Int>()
    private var released = false
    private val samples: Map<TeaCue, Int>

    init {
        pool.setOnLoadCompleteListener { _, sample, status -> if (!released && status == 0) ready.add(sample) }
        samples = TeaCue.entries.associateWith { pool.load(context, it.sample, 1) }
    }

    fun play(cue: TeaCue, value: Int) {
        val sample = samples.getValue(cue)
        if (released || sample !in ready) return
        // Both the chord and its pitch communicate the higher tiers.
        val pitch = if (value == 0) 1f else 0.96f + (Integer.numberOfTrailingZeros(value) % 3) * 0.07f
        val volume = if (cue == TeaCue.Slide) 0.55f else 0.78f
        pool.play(sample, volume, volume, if (cue == TeaCue.Slide) 1 else 2, 0, pitch)
    }

    fun release() {
        released = true
        pool.release()
    }
}
