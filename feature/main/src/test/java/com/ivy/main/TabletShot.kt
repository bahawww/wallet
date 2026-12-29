package com.ivy.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.accounts.EditAccountUi
import com.ivy.base.model.TransactionType
import com.ivy.budgets.BudgetDetailsPage
import com.ivy.budgets.BudgetPage
import com.ivy.budgets.NoteMemory
import com.ivy.home.HomeUi
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.LocalPaneSelection
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.navigation.NotificationsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.piechart.CategoriesUi
import com.ivy.planned.edit.SubPage
import com.ivy.planned.list.LanggananUi
import com.ivy.reports.ReportUi
import com.ivy.settings.MoreUi
import com.ivy.settings.SettingsActions
import com.ivy.settings.SettingsUi
import com.ivy.settings.notifications.NotificationsUi
import com.ivy.transaction.EntryDetailUi
import com.ivy.transaction.NewEntryUi
import com.ivy.transactions.TransactionsUi
import com.ivy.trends.DayUi
import com.ivy.trends.TrendsUi
import com.ivy.ui.R
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.KitDialog
import com.ivy.ui.kit.frame.KitPaneBox
import com.ivy.ui.kit.frame.KitPanes
import com.ivy.ui.kit.frame.KitPreview
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.LocalKitPreview
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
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
        tab: KitTab = KitTab.Home,
        fontScale: Float = frame.fontScale,
        selected: Screen? = null,
        content: @Composable () -> Unit,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(tab),
        open = open,
        width = width,
        height = height,
        fontScale = fontScale,
    ) {
        NavigationRoot(navigation = remember { Navigation() }) {
            CompositionLocalProvider(LocalPaneSelection provides selected) { content() }
        }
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
        wide("tablet-beranda", width = 1280, height = 800, frame = frame, selected = mealSelected()) {
            Two { Meal() }
        }

    @Test
    fun form(@TestParameter("L", "D") frame: KitFrame): Unit =
        wide("tablet-tambah", width = 1280, height = 800, frame = frame, selected = mealSelected()) {
            Two { Meal() }
            NewEntry(isTwoColumn = true)
        }

    @Test
    fun accountForm(): Unit = wide(
        picture = "tablet-form",
        width = 1280,
        height = 800,
        frame = KitFrame.D,
        selected = TransactionsScreen(accountId = TabletPages.bcaId),
    ) {
        Two { TransactionsUi(TabletPages.bca()) }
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
    fun sheet(): Unit = wide("tablet-lembar", width = 1280, height = 800, selected = mealSelected()) {
        Two { Meal() }
        DateTimeSheet(
            dateTime = LocalDateTime.of(KitFixture.Today.year, 12, KitFixture.Today.dayOfMonth, 12, 0),
            onSave = {},
            onDismiss = {},
        )
    }

    @Test
    fun menu(): Unit = wide(
        picture = "tablet-menu",
        width = 1280,
        height = 800,
        open = KitOpen(isMenu = true),
        selected = mealSelected(),
    ) {
        Two { Meal() }
    }

    private fun mealSelected(): Screen = EditTransactionScreen(TabletPages.mealId, TransactionType.EXPENSE)

    @Test
    fun account(): Unit = wide(
        picture = "tablet-akun",
        width = 1280,
        height = 800,
        selected = TransactionsScreen(accountId = TabletPages.bcaId),
    ) {
        KitPanes({ Home() }, { TransactionsUi(TabletPages.bca()) }, emptyIcon = null)
    }

    @Test
    fun category(): Unit = wide(
        picture = "tablet-kategori",
        width = 1280,
        height = 800,
        tab = KitTab.Insight,
        selected = TransactionsScreen(categoryId = TabletPages.makanId, transactionType = TransactionType.EXPENSE),
    ) {
        KitPanes(
            left = {
                CategoriesUi(
                    state = TabletPages.insight(),
                    onEvent = {},
                    onOpen = {},
                    pages = { InsightPages(selected = 0) },
                )
            },
            right = { TransactionsUi(TabletPages.makan()) },
            emptyIcon = null,
        )
    }

    @Test
    fun trend(): Unit = wide(
        picture = "tablet-tren",
        width = 1280,
        height = 800,
        frame = KitFrame.D,
        tab = KitTab.Insight,
    ) {
        KitPanes(
            left = {
                TrendsUi(
                    state = TabletPages.trends(),
                    onEvent = {},
                    pages = { InsightPages(selected = 1) },
                    held = 11,
                )
            },
            right = { DayUi(state = TabletPages.day(), onEvent = {}, onOpen = {}) },
            emptyIcon = null,
        )
    }

    @Test
    fun report(): Unit = wide(
        picture = "tablet-laporan",
        width = 1280,
        height = 800,
        tab = KitTab.Insight,
        selected = EditTransactionScreen(TabletPages.firstReportId(), TransactionType.EXPENSE),
    ) {
        KitPanes(
            left = {
                ReportUi(
                    state = TabletPages.report(),
                    pages = { InsightPages(selected = 2) },
                    onEvent = {},
                    onOpen = {},
                )
            },
            right = { Meal() },
            emptyIcon = null,
        )
    }

    @Test
    fun subscriptions(): Unit = wide(
        picture = "tablet-langganan",
        width = 1280,
        height = 800,
        tab = KitTab.More,
        selected = EditPlannedScreen(plannedPaymentRuleId = TabletPages.rentRuleId, type = TransactionType.EXPENSE),
    ) {
        KitPanes(
            left = { LanggananUi(TabletPages.bills(), onEvent = {}) },
            right = {
                SubPage(
                    state = TabletPages.rent(),
                    flyKey = null,
                    onEvent = {},
                    onSheet = {},
                    onResume = {},
                )
            },
            emptyIcon = null,
        )
    }

    @Test
    fun budget(@TestParameter("L", "D") frame: KitFrame): Unit = wide(
        picture = "tablet-budget",
        width = 1280,
        height = 800,
        frame = frame,
        tab = KitTab.More,
        selected = BudgetDetailsScreen(TabletPages.foodBudgetId),
    ) {
        KitPanes(
            left = {
                BudgetPage(
                    state = TabletPages.budgets(),
                    notes = NoteMemory(),
                    onEvent = {},
                    onBack = {},
                    onOpen = {},
                )
            },
            right = {
                BudgetDetailsPage(
                    state = TabletPages.foodBudget(),
                    notes = NoteMemory(),
                    onEvent = {},
                    onBack = {},
                    onOpen = {},
                )
            },
            emptyIcon = null,
        )
    }

    @Test
    fun more(): Unit = wide(
        picture = "tablet-lainnya",
        width = 1280,
        height = 800,
        tab = KitTab.More,
        open = KitOpen(scroll = 340),
        selected = SettingsScreen,
    ) {
        KitPanes(
            left = { MoreUi(TabletPages.more(), onOpen = {}) },
            right = { Still { SettingsPane() } },
            emptyIcon = null,
        )
    }

    @Test
    fun settings(): Unit = wide(
        picture = "tablet-setting",
        width = 1280,
        height = 800,
        tab = KitTab.More,
        open = KitOpen(scroll = 420),
        selected = NotificationsScreen,
    ) {
        KitPanes(
            left = { SettingsPane() },
            right = {
                Still {
                    NotificationsUi(
                        state = TabletPages.notifications(),
                        access = TabletPages.notificationAccess(),
                        onTap = { _, _ -> },
                        onTime = {},
                        onBack = {},
                    )
                }
            },
            emptyIcon = null,
        )
    }

    @Test
    fun empty(): Unit = wide("tablet-kosong", width = 1280, height = 800) {
        KitPanes(
            left = { HomeUi(TabletPages.emptyHome(), onEvent = {}) },
            right = null,
            emptyIcon = R.drawable.kit_bill,
        )
    }

    @Test
    fun large(): Unit = wide(
        picture = "tablet-840-besar",
        width = 840,
        height = 1100,
        fontScale = 1.3f,
        selected = EditTransactionScreen(TabletPages.mealId, TransactionType.EXPENSE),
    ) {
        Two { Meal() }
    }

    @Composable
    private fun InsightPages(selected: Int) {
        Segmented(
            items = persistentListOf(
                stringResource(R.string.k3_common_category),
                stringResource(R.string.k3_common_trend),
                stringResource(R.string.k3_common_report),
            ),
            selected = selected,
            onSelect = {},
        )
    }

    /** The scroll of a picture is the left page only. */
    @Composable
    private fun Still(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalKitPreview provides KitPreview(), content = content)
    }

    @Composable
    private fun SettingsPane() {
        SettingsUi(
            state = TabletPages.settings(),
            home = TabletFixture.home(),
            clock = "17.20",
            isNotifying = false,
            onEvent = {},
            actions = SettingsActions(onOpen = {}, onBack = {}, root = { mockk() }),
        )
    }
}
