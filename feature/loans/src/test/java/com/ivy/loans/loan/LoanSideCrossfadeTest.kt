package com.ivy.loans.loan

import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeWithinPercentageOf
import io.kotest.matchers.shouldBe
import org.junit.Test

class LoanSideCrossfadeTest {

    @Test
    fun `side crossfade never produces a frame with zero alpha for both sides`() {
        for (step in 0..100) {
            val p = step / 100f
            val alphas = sideCrossfadeAlphas(p, bothHaveShape = false)
            (alphas.outAlpha + alphas.inAlpha).shouldBeWithinPercentageOf(1f, 0.01)
            (alphas.outAlpha == 0f && alphas.inAlpha == 0f) shouldBe false
        }
    }

    @Test
    fun `overlapping slips keep exiting ticket fully opaque underneath entering ticket`() {
        for (step in 0..100) {
            val p = step / 100f
            val alphas = sideCrossfadeAlphas(p, bothHaveShape = true)
            alphas.outAlpha shouldBe 1f
            alphas.inAlpha shouldBe p
            (alphas.outAlpha + alphas.inAlpha) shouldBeGreaterThanOrEqual 1f
        }
    }

    @Test
    fun `non-overlapping text alphas never show outgoing and incoming text at the same time`() {
        nonOverlapTextAlphas(0f) shouldBe CrossfadeAlphas(outAlpha = 1f, inAlpha = 0f)
        nonOverlapTextAlphas(1f) shouldBe CrossfadeAlphas(outAlpha = 0f, inAlpha = 1f)
        for (step in 0..100) {
            val alphas = nonOverlapTextAlphas(step / 100f)
            (alphas.outAlpha == 0f || alphas.inAlpha == 0f) shouldBe true
        }
    }

    @Test
    fun `shared slot draws at most one paper with rest shadow alpha and smooth height`() {
        SharedSlotPaperCount shouldBe 1
        SharedSlotShadowAlpha shouldBe 1f
        interpolatedSlotHeight(72f, 112f, 0f) shouldBe 72f
        interpolatedSlotHeight(72f, 112f, 0.5f) shouldBe 92f
        interpolatedSlotHeight(72f, 112f, 1f) shouldBe 112f
        // Fast reversal from mid-way moves smoothly back toward start height
        interpolatedSlotHeight(72f, 112f, 0.3f).shouldBeWithinPercentageOf(84f, 0.01)
    }

    @Test
    fun `single-side slot fades paper and content together and reverses cleanly`() {
        for (step in 0..20) {
            val p = step / 20f
            singleSideVisibility(p, isBorrowSide = true) shouldBe p
            singleSideVisibility(p, isBorrowSide = false).shouldBeWithinPercentageOf(1f - p, 0.01)
        }
    }
}
