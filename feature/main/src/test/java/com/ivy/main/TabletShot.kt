package com.ivy.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.accounts.EditAccountUi
import com.ivy.base.model.TransactionType
import com.ivy.home.HomeUi
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.transaction.EntryDetailUi
import com.ivy.transaction.NewEntryUi
import com.ivy.transactions.TransactionsUi
import com.ivy.ui.kit.frame.KitDialog
import com.ivy.ui.kit.frame.KitPaneBox
import com.ivy.ui.kit.frame.KitPanes
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.UUID

/** The pictures `tablet-*` of docs/wallet-3/gambar that the rail, one pane and the dialogs make. */
@RunWith(TestParameterInjector::class)
class TabletShot : KitShot() {

    private fun wide(
        picture: String,
        width: Int,
        height: Int,
        frame: KitFrame = KitFrame.L,
        open: KitOpen = KitOpen(),
        content: @Composable () -> Unit,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Home),
        open = open,
        width = width,
        height = height,
    ) {
        NavigationRoot(navigation = remember { Navigation() }) { content() }
    }

    @Composable
    private fun Home(): Unit = HomeUi(TabletFixture.home(), onEvent = {})

    @Composable
    private fun Single(): Unit = KitPaneBox(KitSide.Only) { Home() }

    @Composable
    private fun Two(right: @Composable () -> Unit): Unit = KitPanes({ Home() }, right, emptyIcon = null)

    @Composable
    private fun Meal(): Unit = EntryDetailUi(
        screen = EditTransactionScreen(initialTransactionId = UUID(0, 1), type = TransactionType.EXPENSE),
        state = TabletFixture.meal(),
    )

    @Composable
    private fun NewEntry(isTwoColumn: Boolean) {
        KitDialog(isTwoColumn = isTwoColumn, onDismiss = {}) {
            NewEntryUi(
                screen = EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE),
                state = TabletFixture.newEntry(),
                entry = rememberKitEntry(0, value = 28_000.0, currency = KitFixture.Currency),
            )
        }
    }

    @Test
    fun upright(): Unit = wide("tablet-tegak", width = 800, height = 1280) { Single() }

    @Test
    fun folded(): Unit = wide("tablet-lipat", width = 673, height = 841) { Single() }

    @Test
    fun foldedForm(): Unit = wide("tablet-lipat-tambah", width = 673, height = 841) {
        Single()
        NewEntry(isTwoColumn = false)
    }

    @Test
    fun sideways(): Unit = wide("tablet-mendatar", width = 892, height = 412) { Single() }

    @Test
    fun sidewaysForm(): Unit = wide("uji-mendatar", width = 892, height = 412) {
        NewEntry(isTwoColumn = true)
    }

    @Test
    fun home(@TestParameter("L", "D") frame: KitFrame): Unit =
        wide("tablet-beranda", width = 1280, height = 800, frame = frame) { Two { Meal() } }

    @Test
    fun form(@TestParameter("L", "D") frame: KitFrame): Unit =
        wide("tablet-tambah", width = 1280, height = 800, frame = frame) {
            Two { Meal() }
            NewEntry(isTwoColumn = true)
        }

    @Test
    fun accountForm(): Unit = wide("tablet-form", width = 1280, height = 800, frame = KitFrame.D) {
        Two { TransactionsUi(TabletFixture.bca()) }
        KitDialog(isTwoColumn = false, onDismiss = {}) {
            val bca = KitFixture.account("bca")
            EditAccountUi(
                id = KitFixtureDomain.accountId(bca.id),
                name = bca.name,
                color = bca.color.toInt(),
                icon = bca.icon,
                balance = bca.balance.toDouble(),
                others = KitFixture.Accounts.filter { it.id != bca.id }
                    .map { it.name to it.color.toInt() }
                    .toImmutableList(),
            )
        }
    }

    @Test
    fun sheet(): Unit = wide("tablet-lembar", width = 1280, height = 800) {
        Two { Meal() }
        DateTimeSheet(
            dateTime = LocalDateTime.of(KitFixture.Today.year, 12, KitFixture.Today.dayOfMonth, 12, 0),
            onSave = {},
            onDismiss = {},
        )
    }

    @Test
    fun menu(): Unit = wide("tablet-menu", width = 1280, height = 800, open = KitOpen(isMenu = true)) {
        Two { Meal() }
    }
}
