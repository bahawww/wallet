package com.ivy.wallet

import android.content.Intent
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class LauncherStartTest {
    private val launcher = intent(Intent.ACTION_MAIN, Intent.CATEGORY_LAUNCHER)

    @Test
    fun `the launcher does not open a second activity above one from a notification`() {
        launcher.isLauncherStartAboveAnother(isTaskRoot = false) shouldBe true
    }

    @Test
    fun `the first activity of a task stays`() {
        launcher.isLauncherStartAboveAnother(isTaskRoot = true) shouldBe false
    }

    @Test
    fun `a notification and a widget open their screen also above another activity`() {
        intent("com.wallet.louvre.ACTION_OPEN_BUDGETS", category = null)
            .isLauncherStartAboveAnother(isTaskRoot = false) shouldBe false
    }

    private fun intent(action: String, category: String?) = mockk<Intent> {
        every { this@mockk.action } returns action
        every { hasCategory(any()) } answers { firstArg<String>() == category }
    }
}
