package com.ivy.main

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.model.MainTab
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.NotificationsScreen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.dialogHasTwoColumns
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitLayout
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.kitIsLow
import com.ivy.ui.kit.frame.kitLayout
import com.ivy.ui.kit.frame.kitLeftPaneWidth
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.UUID

class TabletLayoutTest {

    private fun layout(width: Int, height: Int): KitLayout = kitLayout(DpSize(width.dp, height.dp))

    @Test
    fun `dock below 600, one pane to 839, two panes from 840`() {
        layout(599, 900) shouldBe KitLayout.Phone
        layout(600, 900) shouldBe KitLayout.Rail
        layout(839, 900) shouldBe KitLayout.Rail
        layout(840, 900) shouldBe KitLayout.TwoPane
    }

    @Test
    fun `a window lower than 480 has one pane and its dialogs take it all`() {
        layout(900, 479) shouldBe KitLayout.Rail
        layout(900, 480) shouldBe KitLayout.TwoPane
        kitIsLow(DpSize(900.dp, 479.dp)) shouldBe true
        kitIsLow(DpSize(900.dp, 480.dp)) shouldBe false
        kitIsLow(DpSize(412.dp, 440.dp)) shouldBe false
    }

    @Test
    fun `the left pane is 36 percent beside the rail, from 360 to 440`() {
        kitLeftPaneWidth(840.dp) shouldBe 360.dp
        kitLeftPaneWidth(1280.dp) shouldBe 432.dp
        kitLeftPaneWidth(1600.dp) shouldBe 440.dp
    }

    @Test
    fun `a form with keys has two columns in a wide or low window`() {
        val form = EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
        dialogHasTwoColumns(form, DpSize(1280.dp, 800.dp)) shouldBe true
        dialogHasTwoColumns(form, DpSize(673.dp, 841.dp)) shouldBe false
        dialogHasTwoColumns(form, DpSize(892.dp, 412.dp)) shouldBe true
        dialogHasTwoColumns(EditAccountScreen(null), DpSize(1280.dp, 800.dp)) shouldBe false
    }

    @Test
    fun `the rail lights the tab of the page and its button is that of the topmost page that has one`() {
        val floating = floatingOnRail(
            listOf(MainScreen, SettingsScreen, BudgetScreen, NotificationsScreen),
            MainTab.MORE,
        )
        floating.tab shouldBe KitTab.More
        floating.add shouldBe floatingOn(BudgetScreen, MainTab.MORE).add
        floating.dock shouldBe KitDock.AddOnly
    }

    @Test
    fun `a dialog does not count for the rail`() {
        val account = TransactionsScreen(accountId = UUID(0, 1))
        val floating = floatingOnRail(listOf(MainScreen, account, EditAccountScreen(null)), MainTab.HOME)

        floating shouldBe floatingOnRail(listOf(MainScreen, account), MainTab.HOME)
        floating.tab shouldBe KitTab.Home
        floating.accountId shouldBe UUID(0, 1)
    }

    @Test
    fun `no rail on a full screen`() {
        floatingOnRail(listOf(DisclaimerScreen()), MainTab.HOME).tab shouldBe null
    }
}
