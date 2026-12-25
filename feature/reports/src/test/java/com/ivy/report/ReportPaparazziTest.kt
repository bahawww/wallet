package com.ivy.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.system.sheet
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.reports.FilterForm
import com.ivy.reports.ReportFilter
import com.ivy.reports.ReportScreenState
import com.ivy.reports.ReportTotal
import com.ivy.reports.ReportUi
import com.ivy.reports.ShowMatches
import com.ivy.reports.toDraft
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import com.ivy.wallet.ui.theme.modal.SheetGrabber
import com.ivy.wallet.ui.theme.modal.SheetShape
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class ReportPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val bca = account("BCA", "bank")
    private val savings = account("Dana darurat", "safe")
    private val goPay = account("GoPay", "account")
    private val cash = account("Tunai", "cash")

    private val food = category("Makan", "restaurant")
    private val shopping = category("Belanja", "shopping")
    private val bills = category("Tagihan", "bills")
    private val transport = category("Transport", "transport")
    private val leisure = category("Hiburan", "game")
    private val salary = category("Gaji", "work")

    private val accounts = persistentListOf(bca, savings, goPay, cash)
    private val categories = persistentListOf(food, shopping, bills, transport, leisure, salary)

    private val everything = ReportFilter.everything(
        baseCurrency = "IDR",
        period = TimePeriod(month = Month(12, "Desember"), year = 2020),
        accounts = accounts,
        categories = categories
    )
    private val meals = everything.copy(
        trnTypes = listOf(TransactionType.EXPENSE),
        categories = listOf(food)
    )

    @Before
    fun setup() {
        Locale.setDefault(Indonesian)
        paparazzi.unsafeUpdateConfig(Phone)
        hideZeroDecimalsOfIdr = true
    }

    @After
    fun tearDown() {
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun `report of the month`() = snapshotOf(monthReport())

    @Test
    fun `report with filters`() = snapshotOf(mealReport())

    @Test
    fun `report with filters on a small screen`() {
        paparazzi.unsafeUpdateConfig(SmallPhone)
        snapshotOf(mealReport())
    }

    @Test
    fun `no matches`() = snapshotOf(
        state(meals.copy(accounts = listOf(savings)), ReportTotal.Nothing)
    )

    @Test
    fun `no transactions yet`() = snapshotOf(
        state(everything, ReportTotal.Nothing).copy(hasTransactions = false)
    )

    @Test
    fun `filter sheet`() = snapshotOfSheet(mealReport().copy(draft = meals.draft(), matches = 22))

    @Test
    fun `filter sheet on a small screen`() {
        paparazzi.unsafeUpdateConfig(SmallPhone)
        snapshotOfSheet(mealReport().copy(draft = meals.draft(), matches = 22))
    }

    @Test
    fun `filter sheet that matches nothing`() = snapshotOfSheet(
        mealReport().copy(
            draft = meals.draft().copy(
                minAmount = 1_000_000.0,
                includeKeywords = listOf("kopi"),
                excludeKeywords = listOf("kantor")
            ),
            matches = 0
        )
    )

    private fun ReportFilter.draft() = toDraft(this@ReportPaparazziTest.accounts, this@ReportPaparazziTest.categories)

    private fun snapshotOf(state: ReportScreenState) = snapshot(theme) {
        IvyWalletPreview(ivyTheme()) {
            ReportUi(
                state = state,
                pages = {
                    ConnectedChoice(
                        options = Pages,
                        selected = Pages.last(),
                        onSelect = {},
                        label = { it }
                    )
                },
                onEvent = {}
            )
        }
    }

    /** The window of a sheet is not part of a screenshot, so this draws what is in it. */
    private fun snapshotOfSheet(state: ReportScreenState) = snapshot(theme) {
        IvyWalletPreview(ivyTheme()) {
            Box(Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    shape = SheetShape,
                    color = MaterialTheme.colorScheme.sheet
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { SheetContent(state) }
                }
            }
        }
    }

    @Composable
    private fun ColumnScope.SheetContent(state: ReportScreenState) {
        SheetGrabber()
        FilterForm(state = state, draft = state.draft ?: return, onEvent = {})
        Box(Modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 20.dp)) {
            ShowMatches(matches = state.matches) {}
        }
    }

    private fun ivyTheme() = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT

    private fun monthReport() = state(
        filter = everything,
        total = ReportTotal(ReportTotal.Kind.Difference, 5_720_000.0),
        history = listOf(
            day(24, -45_500),
            expense("Warung Bu Sri", food, goPay, 24, 28_000),
            expense("Gojek", transport, goPay, 24, 17_500),
            day(23, 9_913_600),
            expense("Indomaret", shopping, cash, 23, 86_400),
            Transaction(
                accountId = bca.id,
                toAccountId = savings.id,
                type = TransactionType.TRANSFER,
                amount = BigDecimal(1_750_000),
                toAmount = BigDecimal(1_750_000),
                title = "Simpan ke Dana darurat",
                dateTime = at(23)
            ),
            Transaction(
                accountId = bca.id,
                type = TransactionType.INCOME,
                amount = BigDecimal(10_000_000),
                title = "Gaji Desember",
                categoryId = salary.id.value,
                dateTime = at(23)
            ),
            day(22, -144_000),
            expense("CGV", leisure, bca, 22, 120_000),
            expense("Kopi Kenangan", food, goPay, 22, 24_000),
        )
    )

    private fun mealReport() = state(
        filter = meals,
        total = ReportTotal(ReportTotal.Kind.Expenses, 1_280_000.0),
        history = listOf(
            day(24, -28_000),
            expense("Warung Bu Sri", food, goPay, 24, 28_000),
            day(22, -24_000),
            expense("Kopi Kenangan", food, goPay, 22, 24_000),
            day(21, -32_000),
            expense("Nasi Padang Sederhana", food, cash, 21, 32_000),
            day(20, -148_000),
            expense("Bakmi GM", food, bca, 20, 148_000),
            day(19, -24_000),
            expense("Kopi Kenangan", food, goPay, 19, 24_000),
        )
    )

    private fun state(
        filter: ReportFilter,
        total: ReportTotal,
        history: List<TransactionHistoryItem> = emptyList()
    ) = ReportScreenState(
        baseCurrency = "IDR",
        total = total,
        filter = filter,
        accounts = accounts,
        categories = categories,
        history = history.toImmutableList()
    )

    private fun day(day: Int, total: Long) = TransactionHistoryDateDivider(
        date = LocalDate.of(2020, 12, day),
        income = total.coerceAtLeast(0).toDouble(),
        expenses = -total.coerceAtMost(0).toDouble()
    )

    private fun expense(title: String, category: Category, account: Account, day: Int, amount: Long) =
        Transaction(
            accountId = account.id,
            type = TransactionType.EXPENSE,
            amount = BigDecimal(amount),
            title = title,
            categoryId = category.id.value,
            dateTime = at(day)
        )

    private fun at(day: Int) = Instant.parse("2020-12-${day}T05:00:00Z")

    private fun account(name: String, icon: String) =
        Account(name = name, color = 0, icon = icon, currency = "IDR")

    private fun category(name: String, icon: String) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = IconAsset.unsafe(icon),
        id = CategoryId(UUID.randomUUID()),
        orderNum = 0.0,
    )

    private companion object {
        val Indonesian = Locale("in", "ID")
        val Pages: ImmutableList<String> = persistentListOf("Kategori", "Tren", "Laporan")

        /** The size of the mockup. */
        val Phone = DeviceConfig.PIXEL_6_PRO.copy(
            screenWidth = 824,
            screenHeight = 1784,
            density = Density.XHIGH,
            xdpi = 320,
            ydpi = 320,
            locale = "in",
            softButtons = false
        )
        val SmallPhone = Phone.copy(screenWidth = 720, screenHeight = 1560, fontScale = 1.3f)
    }
}
