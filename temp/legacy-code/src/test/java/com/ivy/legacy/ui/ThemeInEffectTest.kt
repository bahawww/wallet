package com.ivy.legacy.ui

import com.ivy.base.legacy.Theme
import com.ivy.legacy.ui.component.inEffect
import io.kotest.matchers.shouldBe
import org.junit.Test

class ThemeInEffectTest {
    @Test
    fun `without a chosen theme the picker marks what the system shows`() {
        Theme.AUTO.inEffect(systemDark = true) shouldBe Theme.DARK
        Theme.AUTO.inEffect(systemDark = false) shouldBe Theme.LIGHT
    }

    @Test
    fun `a chosen theme is marked whatever the system shows`() {
        Theme.LIGHT.inEffect(systemDark = true) shouldBe Theme.LIGHT
        Theme.DARK.inEffect(systemDark = false) shouldBe Theme.DARK
    }
}
