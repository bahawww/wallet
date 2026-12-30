package com.ivy.ui.kit.frame

import androidx.compose.runtime.MonotonicFrameClock
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.cancelAndJoin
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
        val clock = RecordingFrameClock {
            motion.barProgress shouldBe motion.addProgress
            dockTranslationY(motion.barProgress, distancePx) shouldBe
                dockTranslationY(motion.addProgress, distancePx)
            barSamples += motion.barProgress
            addSamples += motion.addProgress
        }

        withContext(clock) {
            // Tabs -> None
            motion.moveTo(KitDock.None, calm = false)
            motion.barProgress shouldBe 0f
            motion.addProgress shouldBe 0f
            // Visible throughout the whole slide, hidden only once progress reaches 0
            barSamples.dropLast(1).forEach { isDockElementShown(isTargetShown = false, progress = it) shouldBe true }
            isDockElementShown(isTargetShown = false, progress = 0f) shouldBe false

            // None -> Tabs
            motion.moveTo(KitDock.Tabs, calm = false)
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f

            // Mid-flight reversal: hide partway then reverse back to Tabs
            clock.resetAndStopAfter(frames = 8)
            val hiding = launch { motion.moveTo(KitDock.None, calm = false) }
            clock.waitUntilStopped()
            val midBar = motion.barProgress
            val midAdd = motion.addProgress
            hiding.cancelAndJoin()
            midBar shouldBe midAdd
            (midBar > 0f && midBar < 1f) shouldBe true

            clock.resetAndStopAfter(frames = Int.MAX_VALUE)
            motion.moveTo(KitDock.Tabs, calm = false)
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f
        }
        barSamples shouldBe addSamples
    }

    @Test
    fun `staying on Tabs never moves bar or add button and calm snaps immediately`() = runTest {
        val motion = DockMotion(KitDock.Tabs)
        var frames = 0
        val clock = RecordingFrameClock { frames++ }

        withContext(clock) {
            motion.moveTo(KitDock.Tabs, calm = false)
            frames shouldBe 0
            motion.barProgress shouldBe 1f
            motion.addProgress shouldBe 1f

            motion.moveTo(KitDock.None, calm = true)
            frames shouldBe 0
            motion.barProgress shouldBe 0f
            motion.addProgress shouldBe 0f
        }
    }

    private class RecordingFrameClock(
        private val onFrameSample: () -> Unit,
    ) : MonotonicFrameClock {
        private var timeNanos = 0L
        private var count = 0
        var stopAfterFrames: Int = Int.MAX_VALUE
        private var stopped = kotlinx.coroutines.CompletableDeferred<Unit>()

        fun resetAndStopAfter(frames: Int) {
            count = 0
            stopAfterFrames = frames
        }

        suspend fun waitUntilStopped() {
            stopped.await()
            stopped = kotlinx.coroutines.CompletableDeferred()
        }

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            if (count >= stopAfterFrames) {
                stopped.complete(Unit)
                kotlinx.coroutines.awaitCancellation()
            }
            timeNanos += FrameStepNanos
            count++
            val result = onFrame(timeNanos)
            onFrameSample()
            return result
        }
    }

    private companion object {
        const val FrameStepNanos = 16_000_000L
    }
}
