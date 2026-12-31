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
}
