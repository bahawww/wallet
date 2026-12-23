package com.ivy.accounts

import androidx.compose.ui.graphics.Color
import com.ivy.data.model.AccountId
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

class SharesOfTotalTest {
    private val first = Share(AccountId(UUID.randomUUID()), Color.Unspecified, part = 1f)
    private val second = Share(AccountId(UUID.randomUUID()), Color.Unspecified, part = 1f)

    @Test
    fun `a new account takes the space that the others give`() {
        val target = listOf(first.copy(part = 0.5f), second.copy(part = 0.5f))

        sharesBetween(listOf(first), target, 0f).map { it.part } shouldBe listOf(1f, 0f)
        sharesBetween(listOf(first), target, 0.5f).map { it.part } shouldBe listOf(0.75f, 0.25f)
        sharesBetween(listOf(first), target, 1f) shouldBe target
    }

    @Test
    fun `an account that is gone shrinks to nothing`() {
        val start = listOf(first.copy(part = 0.5f), second.copy(part = 0.5f))

        sharesBetween(start, listOf(first), 0.5f).map { it.part } shouldBe listOf(0.75f, 0.25f)
        sharesBetween(start, listOf(first), 1f) shouldBe listOf(first)
    }
}
