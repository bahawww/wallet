package com.ivy.navigation

import com.ivy.base.model.TransactionType
import com.ivy.ui.motion.ContainerKeys
import io.kotest.matchers.shouldBe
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
    fun `an opened screen moves above the one that opened it`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)

        val (main, settings) = navigation.change
        navigation.change.upper shouldBe settings
        navigation.change.isMoving(settings) shouldBe true
        navigation.change.isMoving(main) shouldBe false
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
        navigation.change.isMoving(settings) shouldBe true
        navigation.change.isMoving(main) shouldBe false
    }

    @Test
    fun `a replaced screen stays still under the new one`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(EditTransactionScreen(null, TransactionType.EXPENSE))
        val replaced = navigation.change.to

        navigation.back()
        navigation.navigateTo(EditPlannedScreen(null, TransactionType.EXPENSE))

        navigation.change.isMoving(replaced) shouldBe false
        navigation.change.isMoving(navigation.change.to) shouldBe true
    }

    @Test
    fun `the first screen does not move`() {
        navigation.navigateTo(MainScreen)

        navigation.change.isMoving(navigation.change.to) shouldBe false
    }

    @Test
    fun `a screen opened after a back stack reset goes above the old one`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)
        navigation.resetBackStack()

        navigation.navigateTo(OnboardingScreen)

        navigation.change.upper?.screen shouldBe OnboardingScreen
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
        navigation.change.isMoving(first) shouldBe false
    }

    @Test
    fun `only the screen right below grows a container into the opened one`() {
        val transaction = UUID.randomUUID()
        val key = ContainerKeys.transaction(transaction)
        navigation.navigateTo(MainScreen)
        val main = navigation.change.to
        navigation.navigateTo(SearchScreen)
        val search = navigation.change.to
        navigation.change.openedFrom(main) shouldBe ContainerKeys.Search

        navigation.navigateTo(EditTransactionScreen(transaction, TransactionType.EXPENSE))
        val editor = navigation.change.to

        navigation.change.openedFrom(search) shouldBe key
        navigation.change.openedFrom(editor) shouldBe null
        navigation.change.openedFrom(main) shouldBe null

        navigation.back()

        navigation.change.openedFrom(search) shouldBe key
        navigation.change.openedFrom(editor) shouldBe null
    }
}
