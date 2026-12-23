package com.ivy.navigation

import com.ivy.base.model.TransactionType
import io.kotest.matchers.shouldBe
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
}
