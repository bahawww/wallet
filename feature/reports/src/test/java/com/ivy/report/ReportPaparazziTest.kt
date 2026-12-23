package com.ivy.report

import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.reports.ReportFilter
import com.ivy.reports.ReportScreenState
import com.ivy.reports.ReportUi
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@RunWith(TestParameterInjector::class)
class ReportPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val cash = Account("Cash", color = 0xFF12B880.toInt(), icon = "cash", currency = "IDR")
    private val bank = Account("Bank", color = 0xFF352A7E.toInt(), icon = "bank", currency = "IDR")
    private val food = category("Food & Drink", 0xFFF57A3D, "fooddrink")
    private val bills = category("Bills", 0xFF5C3DF5, "bills")
    private val salary = category("Salary", 0xFF3D9EF5, null)

    private val everything = ReportFilter.everything(
        baseCurrency = "IDR",
        period = TimePeriod(month = Month(3, "March"), year = 2020),
        accounts = listOf(cash, bank),
        categories = listOf(food, bills, salary)
    )
    private val narrowed = everything.copy(
        trnTypes = listOf(TransactionType.INCOME, TransactionType.EXPENSE),
        accounts = listOf(cash),
        maxAmount = 3_000_000_000_000.0,
        includeKeywords = listOf("weekly"),
        excludeKeywords = listOf("office lunch")
    )

    @Test
    fun `snapshot Report Screen`() = snapshotOf(state(narrowed))

    @Test
    fun `report with long amounts on a small screen`() {
        paparazzi.unsafeUpdateConfig(SmallScreen)
        snapshotOf(
            state(everything).copy(
                balance = -1_234_567_890_123.45,
                income = 1_000_000_000_000.0,
                expenses = 2_234_567_890_123.45,
                showTransfersAsIncExpCheckbox = true
            )
        )
    }

    @Test
    fun `snapshot Report Screen no filter`() = snapshotOf(state(filter = null))

    @Test
    fun `filter`() = snapshotOf(state(narrowed).copy(filterOverlayVisible = true))

    @Test
    fun `filter that matches nothing on a small screen`() {
        paparazzi.unsafeUpdateConfig(SmallScreen)
        snapshotOf(
            state(narrowed.copy(accounts = emptyList())).copy(filterOverlayVisible = true)
        )
    }

    private fun snapshotOf(state: ReportScreenState) = snapshot(theme) {
        IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            ReportUi(state)
        }
    }

    private fun state(filter: ReportFilter?) = ReportScreenState(
        baseCurrency = "IDR",
        balance = 9_540_000.0,
        income = 10_000_000.0,
        expenses = 460_000.0,
        filter = filter,
        accounts = persistentListOf(cash, bank),
        categories = persistentListOf(food, bills, salary),
        history = persistentListOf(
            TransactionHistoryDateDivider(LocalDate.of(2020, 3, 12), 10_000_000.0, 450_000.0),
            transaction(TransactionType.EXPENSE, "450000", "Weekly groceries", food),
            transaction(TransactionType.INCOME, "10000000", null, salary),
            TransactionHistoryDateDivider(LocalDate.of(2020, 3, 11), 0.0, 10_000.0),
            transaction(TransactionType.EXPENSE, "10000", "Weekly parking", bills),
        )
    )

    private fun transaction(
        type: TransactionType,
        amount: String,
        title: String?,
        category: Category
    ) = Transaction(
        accountId = cash.id,
        type = type,
        amount = BigDecimal(amount),
        title = title,
        categoryId = category.id.value,
        dateTime = Instant.parse("2020-03-12T12:00:00Z")
    )

    private fun category(name: String, color: Long, icon: String?) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(color.toInt()),
        icon = icon?.let(IconAsset::unsafe),
        id = CategoryId(UUID.randomUUID()),
        orderNum = 0.0,
    )

    private companion object {
        val SmallScreen = DeviceConfig.NEXUS_5.copy(fontScale = 1.3f)
    }
}
