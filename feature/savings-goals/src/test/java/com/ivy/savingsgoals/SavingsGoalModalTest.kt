package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.testing.runAsyncTest
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test

class SavingsGoalModalTest {
    private val bank = Account(name = "Bank", color = 0, currency = "USD", id = UUID.randomUUID())
    private val wallet = Account(name = "Wallet", color = 0, currency = "IDR", id = UUID.randomUUID())

    @Test
    fun `a closing sheet keeps the account of the goal it saved`() {
        val sheet = Sheet(
            SavingsGoalsState(
                goals = persistentListOf(),
                accounts = persistentListOf(bank, wallet),
                hideBalance = false,
                editing = SavingsGoalEdit(null),
                baseCurrency = "IDR",
            )
        )

        sheet.runAsyncTest { offered ->
            offered() shouldBe listOf(bank, wallet)

            // Saved: the sheet closes, then the reload brings the new goal
            sheet.state = sheet.state.copy(editing = null)
            offered()
            sheet.state = sheet.state.copy(goals = persistentListOf(goal(bank)))
            offered() shouldBe listOf(bank, wallet)

            // The next new goal is not offered that account
            sheet.state = sheet.state.copy(editing = SavingsGoalEdit(null))
            offered() shouldBe listOf(wallet)
        }
    }

    @Test
    fun `a new goal starts with a color that no other goal has`() {
        val state = SavingsGoalsState(
            goals = persistentListOf(),
            accounts = persistentListOf(bank, wallet),
            hideBalance = false,
            editing = SavingsGoalEdit(null),
            baseCurrency = "IDR",
        )

        newGoalColor(state) shouldBe GoalPalette[0]
        val goals = persistentListOf(goal(bank, GoalPalette[1]), goal(wallet, GoalPalette[0]))
        newGoalColor(state.copy(goals = goals)) shouldBe GoalPalette[2]
    }

    private class Sheet(initial: SavingsGoalsState) : ComposeViewModel<List<Account>, Unit>() {
        var state by mutableStateOf(initial)

        @Composable
        override fun uiState(): List<Account> = rememberOfferedAccounts(state)

        override fun onEvent(event: Unit): Unit = Unit
    }

    private fun goal(account: Account, color: Int = GoalPalette[0]) = SavingsGoalItem(
        accountId = account.id,
        name = "Holiday",
        color = color,
        icon = null,
        accountName = account.name,
        currency = "USD",
        target = 1_000.0,
        saved = 0.0,
        deadline = null,
        perMonth = null,
    )
}
