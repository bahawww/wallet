package com.ivy.wallet

import android.view.Display
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class FastestModeTest {
    @Test
    fun `asks for the highest refresh rate of the current resolution`() {
        val current = mode(width = 1080, height = 2400, rate = 60f)
        val fast = mode(width = 1080, height = 2400, rate = 120f)
        val otherResolution = mode(width = 1440, height = 3200, rate = 144f)

        fastestMode(current, listOf(current, otherResolution, fast)) shouldBe fast
    }

    @Test
    fun `keeps the current mode when there is no faster one`() {
        val current = mode(width = 1080, height = 2400, rate = 60f)

        fastestMode(current, emptyList()) shouldBe current
    }

    private fun mode(width: Int, height: Int, rate: Float) = mockk<Display.Mode> {
        every { physicalWidth } returns width
        every { physicalHeight } returns height
        every { refreshRate } returns rate
    }
}
