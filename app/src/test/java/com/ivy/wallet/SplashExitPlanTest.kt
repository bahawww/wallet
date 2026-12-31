package com.ivy.wallet

import com.ivy.ui.kit.KitTime
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.floats.shouldBeExactly
import io.kotest.matchers.shouldBe
import org.junit.Test

class SplashExitPlanTest {

    @Test
    fun `icon alpha and page alpha are never both above 0_15 across the entire exit`() {
        val steps = 1_000
        for (i in 0..steps) {
            val progress = i.toFloat() / steps
            val frame = SplashExitPlan.frameAt(progress, hasIcon = true)
            val bothHigh = frame.iconAlpha > SplashExitPlan.OverlapLimit &&
                frame.pageAlpha > SplashExitPlan.OverlapLimit
            bothHigh shouldBe false
            (frame.bgAlpha + frame.pageAlpha) shouldBeExactly 1f
        }
    }

    @Test
    fun `total exit duration stays within KitTime_Page`() {
        SplashExitPlan.TotalMillis shouldBeLessThanOrEqualTo KitTime.Page
        val start = SplashExitPlan.frameAt(0f, hasIcon = true)
        start.iconAlpha shouldBeExactly 1f
        start.iconScale shouldBeExactly 1f
        start.bgAlpha shouldBeExactly 1f
        start.pageAlpha shouldBeExactly 0f

        val iconEnd = SplashExitPlan.frameAt(
            SplashExitPlan.IconMillis.toFloat() / SplashExitPlan.TotalMillis,
            hasIcon = true,
        )
        iconEnd.iconAlpha shouldBeExactly 0f
        iconEnd.iconScale shouldBeExactly SplashExitPlan.IconEndScale
        iconEnd.bgAlpha shouldBeExactly 1f
        iconEnd.pageAlpha shouldBeExactly 0f

        val end = SplashExitPlan.frameAt(1f, hasIcon = true)
        end.iconAlpha shouldBeExactly 0f
        end.iconScale shouldBeExactly SplashExitPlan.IconEndScale
        end.bgAlpha shouldBeExactly 0f
        end.pageAlpha shouldBeExactly 1f
    }

    @Test
    fun `without an icon the background reveals immediately`() {
        val mid = SplashExitPlan.frameAt(0.5f, hasIcon = false)
        mid.iconAlpha shouldBeExactly 0f
        (mid.pageAlpha > 0.5f) shouldBe true
        (mid.bgAlpha + mid.pageAlpha) shouldBeExactly 1f
    }

    @Test
    fun `remaining icon animation wait is bounded and never negative`() {
        SplashExitPlan.remainingIconAnimationMillis(null, 500L, 1_000L, 1_000L) shouldBe 0L
        SplashExitPlan.remainingIconAnimationMillis(900L, 0L, 1_000L, 1_000L) shouldBe 0L
        SplashExitPlan.remainingIconAnimationMillis(500L, 400L, 1_000L, 1_000L) shouldBe 0L
        SplashExitPlan.remainingIconAnimationMillis(800L, 500L, 1_000L, 1_000L) shouldBe 300L
        SplashExitPlan.remainingIconAnimationMillis(1_000L, 9_000L, 1_000L, 1_000L) shouldBe 1_000L
        // Once the 1 s cold-start budget is spent, icon wait is clamped to 0 ms
        SplashExitPlan.remainingIconAnimationMillis(1_000L, 500L, 1_000L, 0L) shouldBe 0L
        SplashExitPlan.remainingIconAnimationMillis(1_000L, 500L, 1_000L, 120L) shouldBe 120L
    }
}
