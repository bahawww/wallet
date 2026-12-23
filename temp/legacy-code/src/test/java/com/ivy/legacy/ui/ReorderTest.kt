package com.ivy.legacy.ui

import com.ivy.wallet.ui.theme.components.move
import io.kotest.matchers.shouldBe
import org.junit.Test

class ReorderTest {
    @Test
    fun `moves an item and keeps the order of the others`() {
        val items = listOf("a", "b", "c", "d")

        items.move(from = 0, to = 2) shouldBe listOf("b", "c", "a", "d")
        items.move(from = 3, to = 1) shouldBe listOf("a", "d", "b", "c")
    }
}
