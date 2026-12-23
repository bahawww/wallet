package com.ivy.design.system

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ivy.design.system.colors.IvyColors
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class UserColorTest {
    @Test
    fun `the icon has a contrast of 3 to 1 on every color`() {
        val steps = listOf(0, 51, 102, 153, 204, 255)
        for (red in steps) for (green in steps) for (blue in steps) {
            val shown = userColor(Color(red, green, blue))
            contrast(OnUserColor, shown) shouldBeGreaterThanOrEqual 3f
        }
    }

    @Test
    fun `a color that is dark enough stays as picked`() {
        userColor(IvyColors.Purple.primary) shouldBe IvyColors.Purple.primary
    }

    private fun contrast(light: Color, dark: Color): Float =
        (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)
}
