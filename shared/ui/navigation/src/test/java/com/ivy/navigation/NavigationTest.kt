package com.ivy.navigation

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import java.util.UUID
import org.junit.Test

class NavigationTest {
    private val navigation = Navigation()

    @Test
    fun `opening the current screen again does not add it to the back stack`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)
        navigation.navigateTo(SettingsScreen)

        navigation.back() shouldBe true

        navigation.currentScreen shouldBe MainScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `the same screen can be opened again after a back stack reset`() {
        val editTransaction = EditTransactionScreen(null, TransactionType.EXPENSE)
        navigation.navigateTo(editTransaction)
        navigation.resetBackStack()

        navigation.navigateTo(editTransaction)

        navigation.currentScreen shouldBe editTransaction
        navigation.backStackEmpty() shouldBe true
    }

    @Test
    fun `the saved state of a screen is not found by one that opens after the app was ended`() {
        val ids = List(50) { Navigation().apply { navigateTo(MainScreen) }.change.to?.id }

        ids.distinct().size shouldBe ids.size
    }

    @Test
    fun `a list that another screen picked does not get what is added there`() {
        val id = UUID.randomUUID()
        val picked = listOf(mockk<Transaction>())

        TransactionsScreen(accountId = id).canAdd shouldBe true
        TransactionsScreen(categoryId = id).canAdd shouldBe true
        TransactionsScreen(categoryId = id, transactions = picked).canAdd shouldBe false
        TransactionsScreen(categoryId = id, unspecifiedCategory = true).canAdd shouldBe false
        TransactionsScreen(unspecifiedCategory = true).canAdd shouldBe false
    }

    @Test
    fun `an opened screen moves above the one that opened it`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)

        val (main, settings) = navigation.change
        navigation.change.upper shouldBe settings
        navigation.change.awayPlaceOf(settings) shouldBe OutOfSight
        navigation.change.awayPlaceOf(main) shouldBe Covered
    }

    @Test
    fun `going back at once returns to the same entry below the one that leaves`() {
        navigation.navigateTo(MainScreen)
        val main = navigation.change.to
        navigation.navigateTo(SettingsScreen)
        val settings = navigation.change.to

        navigation.back()

        navigation.change shouldBe ScreenChange(from = settings, to = main)
        navigation.change.upper shouldBe settings
        navigation.change.awayPlaceOf(settings) shouldBe OutOfSight
        navigation.change.awayPlaceOf(main) shouldBe Covered
    }

    @Test
    fun `a screen on its way out goes on when another one opens in its place`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(EditTransactionScreen(null, TransactionType.EXPENSE))
        val replaced = navigation.change.to

        navigation.back()
        navigation.navigateTo(EditPlannedScreen(null, TransactionType.EXPENSE))

        navigation.change.awayPlaceOf(replaced) shouldBe OutOfSight
        navigation.change.awayPlaceOf(navigation.change.to) shouldBe OutOfSight
    }

    @Test
    fun `the first screen does not move`() {
        navigation.navigateTo(MainScreen)

        navigation.change.awayPlaceOf(navigation.change.to) shouldBe InPlace
    }

    @Test
    fun `a screen opened after a back stack reset goes above the old one`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)
        navigation.resetBackStack()

        navigation.navigateTo(OnboardingScreen())

        navigation.change.upper?.screen shouldBe OnboardingScreen()
        navigation.back() shouldBe false
    }

    @Test
    fun `the same screen opened twice is a new entry each time`() {
        val expense = { EditTransactionScreen(null, TransactionType.EXPENSE) }
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(expense())
        val first = navigation.change.to

        navigation.back()
        navigation.navigateTo(expense())

        (navigation.change.to == first) shouldBe false
        (navigation.change.to?.id == first?.id) shouldBe false
    }

    @Test
    fun `a screen covered twice stays below both`() {
        navigation.navigateTo(MainScreen)
        val main = navigation.change.to
        navigation.navigateTo(AccountsScreen)
        navigation.navigateTo(SettingsScreen)

        navigation.change.awayPlaceOf(main) shouldBe Covered
    }

    @Test
    fun `only a screen that can be reached by going back is open`() {
        navigation.navigateTo(MainScreen)
        val main = checkNotNull(navigation.change.to)
        navigation.navigateTo(SettingsScreen)
        val settings = checkNotNull(navigation.change.to)
        navigation.isOpen(main) shouldBe true
        navigation.isOpen(settings) shouldBe true

        navigation.back()

        navigation.isOpen(main) shouldBe true
        navigation.isOpen(settings) shouldBe false
    }

    @Test
    fun `only a new transaction or payment rises`() {
        EditTransactionScreen(null, TransactionType.EXPENSE).rises shouldBe true
        EditTransactionScreen(UUID.randomUUID(), TransactionType.EXPENSE).rises shouldBe false
        EditPlannedScreen(null, TransactionType.EXPENSE).rises shouldBe true
        SettingsScreen.rises shouldBe false
    }
}
