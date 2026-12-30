package com.ivy.ui.kit.frame

import androidx.compose.runtime.MonotonicFrameClock
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test

class DockMotionTest {

    @Test
    fun `bar and add button share identical progress and offset across hide, show, and reversal`() = runTest {
        val motion = DockMotion(KitDock.Tabs)
        val distancePx = 120f
        val barSamples = mutableListOf<Float>()
        val addSamples = mutableListOf<Float>()
        val clock = BatchFrameClock {
            motion.barProgress shouldBe motion.addProgress
            dockTranslationY(motion.barProgress, distancePx) shouldBe
                dockTranslationY(motion.addProgress, distancePx)
            barSamples += motion.barProgress
            addSamples += motion.addProgress
        }

        withContext(clock) {
            // Tabs -> None
            moveBoth(motion, isShown = false, calm = false)
            motion.barProgress shouldBe 0f
            motion.addProgress shouldBe 0f
            barSamples.dropLast(1).forEach { isDockElementShown(isTargetShown = false, progress = it) shouldBe true }
            isDockElementShown(isTargetShown = false, progress = 0f) shouldBe false

            // None -> Tabs
            moveBoth(motion, isShown = true, calm = false)
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f

            // Mid-flight reversal: hide partway then reverse back to Tabs
            clock.stopAfter(frames = 8)
            val hiding = launch { moveBoth(motion, isShown = false, calm = false) }
            clock.waitUntilStopped()
            val midBar = motion.barProgress
            val midAdd = motion.addProgress
            hiding.cancelAndJoin()
            midBar shouldBe midAdd
            (midBar > 0f && midBar < 1f) shouldBe true

            clock.resume()
            moveBoth(motion, isShown = true, calm = false)
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f
        }
        barSamples shouldBe addSamples
    }

    @Test
    fun `add button stays completely still on AddOnly while bar moves and target changes do not restart`() = runTest {
        val motion = DockMotion(KitDock.Tabs)
        val clock = BatchFrameClock { }

        withContext(clock) {
            // Tabs -> AddOnly: only bar moves, add stays strictly at 1f on every frame
            val barOnlyClock = BatchFrameClock { motion.addProgress shouldBe 1f }
            withContext(barOnlyClock) {
                motion.moveBarTo(isShown = false, calm = false)
                motion.barProgress shouldBe 0f
                motion.addProgress shouldBe 1f

                motion.moveBarTo(isShown = true, calm = false)
                motion.barProgress shouldBe 1f
                motion.addProgress shouldBe 1f
            }

            // Tabs -> AddOnly (mid-flight) -> None: bar keeps its own run without restarting when add begins hiding
            val fullBarFrames = countFrames {
                val solo = DockMotion(KitDock.Tabs)
                solo.moveBarTo(isShown = false, calm = false)
            }
            var barFrames = 0
            val overlapClock = BatchFrameClock { if (motion.barProgress > 0f) barFrames++ }
            withContext(overlapClock) {
                overlapClock.stopAfter(frames = 8)
                val barJob = launch { motion.moveBarTo(isShown = false, calm = false) }
                overlapClock.waitUntilStopped()
                val midBar = motion.barProgress
                (midBar > 0f && midBar < 1f) shouldBe true

                overlapClock.resume()
                val addJob = launch { motion.moveAddTo(isShown = false, calm = false) }
                barJob.join()
                addJob.join()
                motion.barProgress shouldBe 0f
                motion.addProgress shouldBe 0f
            }
            barFrames shouldBe fullBarFrames - 1
        }
    }

    @Test
    fun `staying on Tabs never moves bar or add button and calm snaps immediately`() = runTest {
        val motion = DockMotion(KitDock.Tabs)
        var frames = 0
        val clock = BatchFrameClock { frames++ }

        withContext(clock) {
            moveBoth(motion, isShown = true, calm = false)
            frames shouldBe 0
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f

            moveBoth(motion, isShown = false, calm = true)
            frames shouldBe 0
            motion.barProgress shouldBe 0f
            motion.addProgress shouldBe 0f
        }
    }

    private suspend fun moveBoth(motion: DockMotion, isShown: Boolean, calm: Boolean) = coroutineScope {
        launch { motion.moveBarTo(isShown, calm) }
        launch { motion.moveAddTo(isShown, calm) }
    }

    private suspend fun countFrames(block: suspend () -> Unit): Int {
        var frames = 0
        val clock = BatchFrameClock { frames++ }
        withContext(clock) { block() }
        return frames
    }

    /** Advances frames in lockstep for every coroutine awaiting the same vsync tick. */
    private class BatchFrameClock(
        private val onFrameEnd: () -> Unit,
    ) : MonotonicFrameClock {
        private var timeNanos = 0L
        private var count = 0
        private var stopAfterFrames = Int.MAX_VALUE
        private var stopped = CompletableDeferred<Unit>()
        private var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        private val waiters = mutableListOf<CompletableDeferred<Long>>()
        private var scheduled = false

        fun stopAfter(frames: Int) {
            count = 0
            stopAfterFrames = frames
            gate = CompletableDeferred()
        }

        fun resume() {
            stopAfterFrames = Int.MAX_VALUE
            gate.complete(Unit)
        }

        suspend fun waitUntilStopped() {
            stopped.await()
            stopped = CompletableDeferred()
        }

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            val tick = CompletableDeferred<Long>()
            waiters += tick
            if (!scheduled) {
                scheduled = true
                try {
                    kotlinx.coroutines.yield()
                    if (count >= stopAfterFrames) {
                        stopped.complete(Unit)
                        gate.await()
                        kotlinx.coroutines.yield()
                    }
                    timeNanos += FrameStepNanos
                    count++
                    val batch = waiters.toList()
                    waiters.clear()
                    batch.forEach { it.complete(timeNanos) }
                } finally {
                    scheduled = false
                }
                val result = onFrame(tick.await())
                kotlinx.coroutines.yield()
                onFrameEnd()
                return result
            }
            return onFrame(tick.await())
        }
    }

    private companion object {
        const val FrameStepNanos = 16_000_000L
    }
}
