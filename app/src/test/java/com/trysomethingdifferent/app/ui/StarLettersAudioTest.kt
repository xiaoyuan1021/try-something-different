package com.trysomethingdifferent.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StarLettersAudioTest {
    @Test
    fun rapidFlipsPlayWithoutCuttingOffTheMatchingOrCompletionMelody() {
        val pool = FakeSoundPool()
        val audio = player(pool)
        pool.finishLoading()

        audio.play(StarCue.MATCH)
        val match = pool.activeStreams.single()
        repeat(3) { audio.play(StarCue.FLIP) }
        assertEquals(listOf(StarCue.MATCH, StarCue.FLIP, StarCue.FLIP, StarCue.FLIP), pool.started)
        assertEquals(2, pool.activeStreams.size)
        assertEquals(false, match in pool.stopped)

        audio.play(StarCue.COMPLETE)
        val celebration = pool.activeStreams.last()
        audio.play(StarCue.FLIP)
        assertEquals(true, match in pool.stopped)
        assertEquals(true, celebration in pool.activeStreams)
        assertEquals(StarCue.FLIP, pool.started.last())

        val activeBeforeMuting = pool.activeStreams.toSet()
        audio.setSoundEnabled(false)
        assertEquals(activeBeforeMuting, pool.stopped.takeLast(2).toSet())
        assertEquals(emptySet<Int>(), pool.activeStreams)
    }

    @Test
    fun enablingSoundWhilePausedWaitsForResumeAndOnlyPlaysNewCues() {
        val pool = FakeSoundPool()
        val audio = player(pool)
        pool.finishLoading()
        audio.play(StarCue.COMPLETE)

        audio.setResumed(false)
        audio.setSoundEnabled(false)
        audio.play(StarCue.MATCH)
        audio.setSoundEnabled(true)
        audio.play(StarCue.FLIP)
        audio.setResumed(true)

        assertEquals(listOf(StarCue.COMPLETE), pool.started)
        assertEquals(1, pool.stopped.size)
        assertEquals(emptySet<Int>(), pool.activeStreams)
        audio.play(StarCue.FLIP)
        assertEquals(listOf(StarCue.COMPLETE, StarCue.FLIP), pool.started)
    }

    @Test
    fun loadingKeepsTheRecentHigherPriorityCueAndDiscardsStaleCues() {
        val pool = FakeSoundPool()
        var now = 1_000L
        val audio = player(pool) { now }

        audio.play(StarCue.FLIP)
        now += 181
        pool.finishLoading(StarCue.FLIP)
        assertEquals(emptyList<StarCue>(), pool.started)

        audio.play(StarCue.COMPLETE)
        audio.play(StarCue.MATCH)
        now += 100
        pool.finishLoading(StarCue.MATCH)
        assertEquals(emptyList<StarCue>(), pool.started)
        pool.finishLoading(StarCue.COMPLETE)
        assertEquals(listOf(StarCue.COMPLETE), pool.started)
    }

    @Test
    fun loadingAllowsAFlipAndAMatchToWaitIndependently() {
        val pool = FakeSoundPool()
        val audio = player(pool)

        audio.play(StarCue.MATCH)
        audio.play(StarCue.FLIP)
        pool.finishLoading(StarCue.FLIP)
        pool.finishLoading(StarCue.MATCH)

        assertEquals(listOf(StarCue.FLIP, StarCue.MATCH), pool.started)
        assertEquals(2, pool.activeStreams.size)
    }

    @Test
    fun mutingAndPausingCancelPendingCuesEvenWhenPlaybackIsReenabledBeforeLoadCompletes() {
        val pool = FakeSoundPool()
        val audio = player(pool)

        audio.play(StarCue.FLIP)
        audio.setSoundEnabled(false)
        audio.setSoundEnabled(true)
        pool.finishLoading(StarCue.FLIP)

        audio.play(StarCue.MATCH)
        audio.setResumed(false)
        audio.setResumed(true)
        pool.finishLoading(StarCue.MATCH)

        assertEquals(emptyList<StarCue>(), pool.started)
    }

    @Test
    fun failedSampleDoesNotPlayOrKeepABlockedCuePending() {
        val pool = FakeSoundPool()
        val audio = player(pool)

        audio.play(StarCue.COMPLETE)
        pool.finishLoading(StarCue.COMPLETE, success = false)
        audio.play(StarCue.COMPLETE)
        audio.play(StarCue.MATCH)
        pool.finishLoading(StarCue.MATCH)

        assertEquals(listOf(StarCue.MATCH), pool.started)
    }

    @Test
    fun releaseStopsTheActiveStreamAndDropsLateCallbacks() {
        val pool = FakeSoundPool()
        val audio = player(pool)
        pool.finishLoading(StarCue.MATCH)
        audio.play(StarCue.MATCH)
        val stream = pool.activeStreams.single()
        audio.play(StarCue.COMPLETE)
        val lateCallback = requireNotNull(pool.listener)

        audio.release()
        lateCallback(pool.sampleFor(StarCue.COMPLETE), true)
        audio.play(StarCue.MATCH)

        assertNull(pool.listener)
        assertEquals(emptySet<Int>(), pool.activeStreams)
        assertEquals(listOf(stream), pool.stopped)
        assertEquals(1, pool.releaseCount)
        assertEquals(listOf(StarCue.MATCH), pool.started)
    }

    private fun player(pool: FakeSoundPool, nowMs: () -> Long = { 1_000L }) =
        StarLettersAudio(pool, nowMs, soundEnabled = true, resumed = true)

    private class FakeSoundPool : StarLettersSoundPool {
        var listener: ((Int, Boolean) -> Unit)? = null
            private set
        val started = mutableListOf<StarCue>()
        val stopped = mutableListOf<Int>()
        val activeStreams = linkedSetOf<Int>()
        var releaseCount = 0
            private set
        private var lastStream = 0

        override fun setLoadListener(listener: ((Int, Boolean) -> Unit)?) {
            this.listener = listener
        }

        override fun load(cue: StarCue): Int = sampleFor(cue)

        fun sampleFor(cue: StarCue): Int = 10 + cue.ordinal

        fun finishLoading(cue: StarCue, success: Boolean = true) {
            requireNotNull(listener)(sampleFor(cue), success)
        }

        fun finishLoading() {
            StarCue.entries.forEach { finishLoading(it) }
        }

        override fun play(sample: Int, priority: Int): Int {
            check(releaseCount == 0)
            check(activeStreams.size < 2)
            started += StarCue.entries.single { sampleFor(it) == sample }
            val stream = ++lastStream
            activeStreams += stream
            return stream
        }

        override fun stop(stream: Int) {
            stopped += stream
            activeStreams -= stream
        }

        override fun release() {
            releaseCount++
        }
    }
}
