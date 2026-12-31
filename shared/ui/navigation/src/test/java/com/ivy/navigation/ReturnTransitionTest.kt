package com.ivy.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.MonotonicFrameClock
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.KitRoot
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.durationMillis
import com.ivy.ui.kit.kitMove
import com.ivy.ui.kit.transform
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test

class ReturnTransitionTest {

    @Test
    fun `returning from a More page uses full page duration and calm uses zero`() {
        val more = KitPlace(root = KitRoot.More, dockTab = 2)
        val budget = KitPlace(root = null, dockTab = 2)

        val move = kitMove(from = budget, to = more, goingBack = true, shares = false, animate = true)
        move shouldBe KitMove.Pop
        move.durationMillis() shouldBe KitTime.Page

        val calm = kitMove(from = budget, to = more, goingBack = true, shares = false, animate = false)
        calm shouldBe KitMove.None
        calm.durationMillis() shouldBe 0
    }

    @Test
    fun `returning with a shared fly keeps the page below visible from frame zero`() {
        val home = KitPlace(root = KitRoot.Home, dockTab = 0)
        val detail = KitPlace(root = null, dockTab = 0)

        val forward = kitMove(from = home, to = detail, goingBack = false, shares = true, animate = true)
        forward shouldBe KitMove.Melt

        val back = kitMove(from = detail, to = home, goingBack = true, shares = true, animate = true)
        back shouldBe KitMove.MeltBack
        back.durationMillis() shouldBe KitTime.Fly
        back.transform(tabShift = 20).targetContentEnter shouldBe EnterTransition.None
    }

    @Test
    fun `push and pop transforms mirror cleanly in RTL`() {
        KitMove.Pop.transform(tabShift = 20, isRtl = false) shouldNotBe
            KitMove.Pop.transform(tabShift = -20, isRtl = true)
        KitMove.Push.transform(tabShift = 20, isRtl = false) shouldNotBe
            KitMove.Push.transform(tabShift = -20, isRtl = true)
    }

    @Test
    fun `edge back commit and cancel leave zero leftover offset`() = runTest {
        val edge = EdgeBack()
        val entry = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val clock = StepFrameClock()

        withContext(clock) {
            edge.start(entry, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            edge.move(BackEventCompat(80f, 120f, 0.4f, BackEventCompat.EDGE_LEFT))
            edge.progress shouldBe 0.4f

            edge.leave()
            edge.isDone shouldBe true
            edge.leaving.value shouldBe 1f

            edge.end()
            edge.isOn shouldBe false
            edge.isDone shouldBe false
            edge.progress shouldBe 0f

            // Fast gesture committed before progress advances still animates leave cleanly
            edge.start(entry, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            edge.leave()
            edge.leaving.value shouldBe 1f
            edge.end()
            edge.progress shouldBe 0f

            // Canceled gesture returns progress to zero before ending
            edge.start(entry, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            edge.move(BackEventCompat(40f, 100f, 0.3f, BackEventCompat.EDGE_LEFT))
            edge.cancel()
            edge.progress shouldBe 0f
            edge.end()
            edge.isOn shouldBe false
            edge.progress shouldBe 0f
        }
    }

    @Test
    fun `transition origin matches SeekableTransitionState on mid-flight and same-target moves`() {
        val more = ScreenEntry(MainScreen, depth = 1, id = 1)
        val budget = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val detail = ScreenEntry(LoansScreen, depth = 3, id = 3)

        // Settled at detail -> moving back to budget
        transitionOrigin(current = detail, target = detail, next = budget) shouldBe detail
        // Fast repeated back: mid-flight detail -> budget, next is more -> Seekable transitions budget -> more
        transitionOrigin(current = detail, target = budget, next = more) shouldBe budget
        // Mid-flight budget -> detail, reversing back to budget -> Seekable transitions detail -> budget
        transitionOrigin(current = budget, target = detail, next = budget) shouldBe detail
        // Mid-flight budget -> detail re-entered with same target (e.g. wide dialog) -> keep budget -> detail
        transitionOrigin(current = budget, target = detail, next = detail) shouldBe budget
    }

    @Test
    fun `edge back keeps the page below at zero offset across drag, commit, and cancel in LTR and RTL`() = runTest {
        val edge = EdgeBack()
        val entry = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val clock = StepFrameClock()
        edgeBackEnter() shouldBe EnterTransition.None

        withContext(clock) {
            for (side in listOf(BackEventCompat.EDGE_LEFT, BackEventCompat.EDGE_RIGHT)) {
                edge.start(entry, BackEventCompat(0f, 100f, 0f, side))
                edge.isOn shouldBe true
                for (p in listOf(0f, 0.2f, 0.5f, 0.8f, 1f)) {
                    edge.move(BackEventCompat(100f * p, 100f, p, side))
                    edge.isOn shouldBe true
                }
                // Commit
                edge.leave()
                edge.isOn shouldBe true
                edge.isDone shouldBe true
                edge.end()
                edge.isOn shouldBe false

                // Cancel after partial drag and leave reset
                edge.start(entry, BackEventCompat(0f, 100f, 0f, side))
                edge.move(BackEventCompat(50f, 100f, 0.5f, side))
                edge.leaving.snapTo(0.4f)
                edge.cancel()
                edge.leaving.value shouldBe 0f
                edge.progress shouldBe 0f
                edge.end()
            }
        }
    }

    @Test
    fun `interrupted edge leave does not mark edge as done`() = runTest {
        val edge = EdgeBack()
        val entry = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val clock = StepFrameClock()

        withContext(clock) {
            edge.start(entry, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            edge.end()
            edge.leave()
            edge.isDone shouldBe false
            edge.isOn shouldBe false
        }
    }

    @Test
    fun `committed edge back settles to below on tap during return and hands over on a second gesture`() = runTest {
        val edge = EdgeBack()
        val more = ScreenEntry(MainScreen, depth = 1, id = 1)
        val budget = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val loans = ScreenEntry(LoansScreen, depth = 3, id = 3)
        val clock = StepFrameClock()

        withContext(clock) {
            // While dragging (not committed), an interrupting step settles back to the dragged page
            edge.start(budget, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_RIGHT), below = more)
            edge.isLeaving shouldBe false
            settledEdgeEntry(edge) shouldBe budget

            // Once committed, a tap on another item settles to the revealed page below instead of snapping back
            edge.commit()
            edge.isLeaving shouldBe true
            settledEdgeEntry(edge) shouldBe more

            // A second gesture starting immediately takes over cleanly for the next page
            edge.start(loans, BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_RIGHT), below = budget)
            edge.isLeaving shouldBe false
            edge.isDone shouldBe false
            edge.leaving.value shouldBe 0f
            edge.page shouldBe loans
            edge.below shouldBe budget
            edge.end()
        }
    }

    private class StepFrameClock : MonotonicFrameClock {
        private var timeNanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            timeNanos += FrameStepNanos
            return onFrame(timeNanos)
        }
    }

    private companion object {
        const val FrameStepNanos = 16_000_000L
    }

    @Test
    fun `back exits keep returning screen strictly below exiting screen even when depths tie`() {
        val home = ScreenEntry(MainScreen, depth = 1, id = 1)
        val newTx = ScreenEntry(BudgetScreen, depth = 2, id = 2)
        val tiedHome = ScreenEntry(MainScreen, depth = 1, id = 3)
        val tiedNewTx = ScreenEntry(BudgetScreen, depth = 1, id = 4)

        for (backMove in listOf(KitMove.Sink, KitMove.Pop, KitMove.MeltBack)) {
            (screenTargetZIndex(newTx, home, backMove) < newTx.depth.toFloat()) shouldBe true
            (screenTargetZIndex(tiedNewTx, tiedHome, backMove) < 0f) shouldBe true
        }
        screenTargetZIndex(home, newTx, KitMove.Rise) shouldBe 2f
        screenTargetZIndex(home, newTx, KitMove.Push) shouldBe 2f
    }
}
