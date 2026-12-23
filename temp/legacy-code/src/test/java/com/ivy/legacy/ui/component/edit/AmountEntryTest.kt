package com.ivy.legacy.ui.component.edit

import androidx.compose.runtime.mutableStateOf
import io.kotest.matchers.shouldBe
import org.junit.Test

class AmountEntryTest {
    @Test
    fun `only the first key after the keypad opens starts a new number`() {
        val reported = mutableListOf<Double>()
        val entry = AmountEntry(
            draftState = mutableStateOf(null),
            openState = mutableStateOf(true),
            firstKeyState = mutableStateOf(true),
            reportEachKey = true,
            onAmountChange = { reported += it }
        )

        entry.replace("5")
        entry.isFirstKey shouldBe true
        entry.type("1")
        entry.isFirstKey shouldBe false
        entry.close()

        entry.isFirstKey shouldBe true
        reported shouldBe listOf(5.0, 1.0)
    }
}
