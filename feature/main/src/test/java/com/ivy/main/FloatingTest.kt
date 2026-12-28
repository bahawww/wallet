package com.ivy.main

import io.kotest.matchers.shouldNotBe
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.model.InsightPage
import com.ivy.legacy.data.model.MainTab
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.KitRoot
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test

class FloatingTest {
    private val id = UUID.randomUUID()

    @Test
    fun `Beranda has the dock of the open tab and adds an expense`() {
        val floating = floatingOn(MainScreen, MainTab.MORE)

        floating.dock shouldBe KitDock.Tabs
        floating.tab shouldBe KitTab.More
        floating.add shouldBe EditTransactionScreen(null, TransactionType.EXPENSE)
    }

    @Test
    fun `Setting has the dock and adds an expense`() {
        val floating = floatingOn(SettingsScreen, MainTab.MORE)

        floating.dock shouldBe KitDock.Tabs
        floating.tab shouldBe KitTab.More
        floating.add shouldBe EditTransactionScreen(null, TransactionType.EXPENSE)
    }

    @Test
    fun `in 3_0 the pages of Lainnya have the dock, their add button makes one of them`() {
        listOf(BudgetScreen, SavingsGoalsScreen, LoansScreen, CategoriesScreen, TemplatesScreen).forEach {
            val floating = floatingOn(it, MainTab.MORE)

            floating.dock shouldBe KitDock.Tabs
            floating.tab shouldBe KitTab.More
            floating.addLabel shouldNotBe null
        }
        // Its add button opens a sheet of the page
        floatingOn(ExchangeRatesScreen, MainTab.MORE).add shouldBe null
        floatingOn(ExchangeRatesScreen, MainTab.MORE).dock shouldBe KitDock.Tabs
    }

    @Test
    fun `in 3_0 the page of a category has only the add button`() {
        val floating = floatingOn(TransactionsScreen(categoryId = id), MainTab.HOME)

        floating.dock shouldBe KitDock.AddOnly
        floating.categoryId shouldBe id
        floatingOn(TransactionsScreen(unspecifiedCategory = true), MainTab.HOME).dock shouldBe KitDock.AddOnly
    }

    @Test
    fun `in 3_0 Akun has the dock and adds an account`() {
        val floating = floatingOn(AccountsScreen, MainTab.HOME)

        floating.dock shouldBe KitDock.Tabs
        floating.tab shouldBe KitTab.Home
        floating.add shouldBe EditAccountScreen(null)
        floating.addLabel shouldBe R.string.k3_common_new_account
    }

    @Test
    fun `what the page of an account adds is in that account`() {
        val floating = floatingOn(TransactionsScreen(accountId = id), MainTab.HOME)

        floating.dock shouldBe KitDock.AddOnly
        floating.add shouldBe EditTransactionScreen(null, TransactionType.EXPENSE, accountId = id)
        floating.accountId shouldBe id
    }

    @Test
    fun `the pages of categories add in their type and category`() {
        floatingOn(TransactionsScreen(categoryId = id, transactionType = TransactionType.INCOME), MainTab.HOME)
            .add shouldBe EditTransactionScreen(null, TransactionType.INCOME, categoryId = id)
        floatingOn(TransactionsScreen(transactionType = TransactionType.TRANSFER), MainTab.HOME)
            .add shouldBe EditTransactionScreen(null, TransactionType.TRANSFER)
        floatingOn(TransactionsScreen(categoryId = id, unspecifiedCategory = true), MainTab.HOME)
            .add shouldBe EditTransactionScreen(null, TransactionType.EXPENSE)
        floatingOn(PieChartStatisticScreen(TransactionType.INCOME, accountList = persistentListOf(id)), MainTab.HOME)
            .add shouldBe EditTransactionScreen(null, TransactionType.INCOME, accountId = id)
    }

    @Test
    fun `the add button of Kurs is left to the page`() {
        val floating = floatingOn(ExchangeRatesScreen, MainTab.HOME)

        floating.dock shouldBe KitDock.Tabs
        floating.add shouldBe null
    }

    @Test
    fun `the part of Insight gives the root`() {
        placeOn(MainScreen, MainTab.ANALYSIS, InsightPage.Trends) shouldBe KitPlace(KitRoot.Trend, dockTab = 1)
        placeOn(MainScreen, MainTab.HOME, InsightPage.Trends) shouldBe KitPlace(KitRoot.Home, dockTab = 0)
    }

    @Test
    fun `a page below a root has its tab and rises when it is a form`() {
        placeOn(AccountsScreen, MainTab.HOME, InsightPage.Categories) shouldBe KitPlace(null, dockTab = 0)
        placeOn(SettingsScreen, MainTab.HOME, InsightPage.Categories) shouldBe KitPlace(null, dockTab = 2)
        placeOn(EditAccountScreen(null), MainTab.HOME, InsightPage.Categories) shouldBe
            KitPlace(null, dockTab = 0, rises = true)
    }
}
