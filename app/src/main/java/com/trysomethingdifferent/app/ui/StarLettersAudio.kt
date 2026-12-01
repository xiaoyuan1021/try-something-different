package com.trysomethingdifferent.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.trysomethingdifferent.app.R

internal enum class StarCue(val priority: Int) {
    FLIP(1),
    MATCH(2),
    COMPLETE(3);

    val channel: Int get() = if (this == FLIP) 0 else 1
}

@Composable
internal fun rememberStarLettersAudio(soundEnabled: Boolean): StarLettersAudio? {
    if (LocalInspectionMode.current) return null

    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var audio by remember(context, lifecycle) { mutableStateOf<StarLettersAudio?>(null) }
    DisposableEffect(context, lifecycle) {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            onDispose {}
        } else {
            val player = StarLettersAudio(
                backend = AndroidStarLettersSoundPool(context),
                nowMs = SystemClock::uptimeMillis,
                soundEnabled = soundEnabled,
                resumed = lifecycle.currentState == Lifecycle.State.RESUMED,
            )
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> player.setResumed(true)
                    Lifecycle.Event.ON_PAUSE -> player.setResumed(false)
                    Lifecycle.Event.ON_DESTROY -> player.release()
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            audio = player
            onDispose {
                lifecycle.removeObserver(observer)
                player.release()
            }
        }
    }
    SideEffect { audio?.setSoundEnabled(soundEnabled) }
    return audio
}

@MainThread
internal class StarLettersAudio(
    private val backend: StarLettersSoundPool,
    private val nowMs: () -> Long,
    private var soundEnabled: Boolean,
    private var resumed: Boolean,
) {
    private data class PendingCue(val cue: StarCue, val expiresAt: Long)

    private val loadedSamples = mutableMapOf<Int, Boolean>()
    private val samples: Map<StarCue, Int>
    private val pendingCues = arrayOfNulls<PendingCue>(SOUND_CHANNELS)
    private val activeStreams = IntArray(SOUND_CHANNELS)
    private var released = false

    init {
        backend.setLoadListener(::onSampleLoaded)
        samples = StarCue.entries.associateWith(backend::load)
    }

    fun play(cue: StarCue) {
        if (!soundEnabled || !resumed || released) return
        val sample = samples.getValue(cue)
        val loaded = loadedSamples[sample]
        if (sample == 0 || loaded == false) return

        val now = nowMs()
        val channel = cue.channel
        val waiting = pendingCues[channel]
        if (waiting != null && now < waiting.expiresAt && cue.priority < waiting.cue.priority) return
        pendingCues[channel] = null
        if (loaded == true) {
            start(cue, sample)
        } else {
            pendingCues[channel] = PendingCue(cue, now + LOAD_GRACE_MS)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        soundEnabled = enabled
        if (!enabled) stopActive()
    }

    fun setResumed(resumed: Boolean) {
        this.resumed = resumed
        if (!resumed) stopActive()
    }

    fun release() {
        if (released) return
        released = true
        stopActive()
        backend.setLoadListener(null)
        backend.release()
    }

    private fun onSampleLoaded(sample: Int, success: Boolean) {
        if (released) return
        loadedSamples[sample] = success
        val waiting = pendingCues.firstOrNull { it != null && samples.getValue(it.cue) == sample } ?: return
        pendingCues[waiting.cue.channel] = null
        if (success && nowMs() < waiting.expiresAt) start(waiting.cue, sample)
    }

    private fun start(cue: StarCue, sample: Int) {
        val channel = cue.channel
        val previous = activeStreams[channel]
        if (previous != 0) backend.stop(previous)
        activeStreams[channel] = backend.play(sample, cue.priority)
    }

    private fun stopActive() {
        pendingCues.fill(null)
        activeStreams.filter { it != 0 }.forEach(backend::stop)
        activeStreams.fill(0)
    }
}

// Short flips and reward melodies can play together. At most one of each is tracked.
private const val SOUND_CHANNELS = 2
// A tap may arrive before decoding finishes. Drop it if the feedback would be noticeably late.
private const val LOAD_GRACE_MS = 180L

internal interface StarLettersSoundPool {
    // Load completion is delivered asynchronously on the main thread.
    fun setLoadListener(listener: ((sample: Int, success: Boolean) -> Unit)?)
    fun load(cue: StarCue): Int
    fun play(sample: Int, priority: Int): Int
    fun stop(stream: Int)
    fun release()
}

private class AndroidStarLettersSoundPool(private val context: Context) : StarLettersSoundPool {
    private val pool = SoundPool.Builder()
        .setMaxStreams(SOUND_CHANNELS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    override fun setLoadListener(listener: ((sample: Int, success: Boolean) -> Unit)?) {
        pool.setOnLoadCompleteListener(
            listener?.let { callback ->
                SoundPool.OnLoadCompleteListener { _, sample, status -> callback(sample, status == 0) }
            },
        )
    }

    override fun load(cue: StarCue): Int {
        val resource = when (cue) {
            StarCue.FLIP -> R.raw.star_letters_flip
            StarCue.MATCH -> R.raw.star_letters_match
            StarCue.COMPLETE -> R.raw.star_letters_complete
        }
        return pool.load(context, resource, 1)
    }

    override fun play(sample: Int, priority: Int): Int = pool.play(sample, 1f, 1f, priority, 0, 1f)

    override fun stop(stream: Int) = pool.stop(stream)

    override fun release() = pool.release()
}
