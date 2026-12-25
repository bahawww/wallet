package com.ivy.accounts

import com.ivy.legacy.data.model.AccountData
import io.kotest.matchers.shouldBe
import org.junit.Test

class AccountGroupsTest {
    @Test
    fun `the accounts keep the order of the user and the parts go from large to small`() {
        val cash = data("Cash", 700.0)
        val bank = data("Bank", 8_000.0)
        val hidden = data("Hidden", 90_000.0, includeInBalance = false)

        val groups = accountGroups(listOf(cash, hidden, bank), "IDR")

        groups.inTotal shouldBe listOf(cash, bank)
        groups.excluded shouldBe listOf(hidden)
        groups.partOf shouldBe mapOf(bank.id to 0, cash.id to 1)
    }

    @Test
    fun `the smallest of many accounts share the last part`() {
        val accounts = listOf(50.0, 40.0, 30.0, 20.0, 10.0).map { data("Account $it", it) }

        val groups = accountGroups(accounts, "IDR")

        accounts.map { groups.partOf[it.id] } shouldBe listOf(0, 1, 2, 3, 3)
    }

    @Test
    fun `one account with money is no strip`() {
        val groups = accountGroups(listOf(data("Bank", 8_000.0), data("Cash", 0.0)), "IDR")

        groups.parts shouldBe emptyList()
        groups.partOf shouldBe emptyMap()
    }

    @Test
    fun `a debt is not in the strip`() {
        val debt = data("Credit card", -500.0)

        val groups = accountGroups(listOf(data("Bank", 8_000.0), data("Cash", 100.0), debt), "IDR")

        groups.partOf[debt.id] shouldBe null
    }

    private val AccountData.id get() = account.id.value

    private fun data(name: String, balance: Double, includeInBalance: Boolean = true) = AccountData(
        account = account(name, includeInBalance),
        balance = balance,
        balanceBaseCurrency = null,
        monthlyExpenses = 0.0,
        monthlyIncome = 0.0
    )
}
