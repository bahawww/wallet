package com.ivy.piechart

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

@RunWith(TestParameterInjector::class)
class PieChartPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val typical = listOf(
        slice("Bills", 0xFF5C3DF5, 791.0, "bills"),
        slice(null, 0, 497.0),
        slice("Shisha", 0xFF12B880, 411.93, "trees"),
        slice("Food & Drink", 0xFFF57A3D, 260.03, "fooddrink"),
        slice("Gifts", 0xFFF57A3D, 160.0, "gift"),
        slice("Clothes & Jewelery Fancy", 0xFFF53D3D, 21.0, "clothes2"),
        slice("Finances, Burocracy & Governance", 0xFF3D9EF5, 1.2, "work"),
    )

    @Test
    fun `typical month`() = snapshotOf(typical)

    @Test
    fun `selected category`() = snapshotOf(typical, selected = typical[3])

    @Test
    fun `compared with a finished month`() = snapshotOf(typical, comparison = comparison(false))

    @Test
    fun `compared with the same days`() = snapshotOf(typical, comparison = comparison(true))

    @Test
    fun `comparison still loading`() =
        snapshotOf(typical, comparison = comparison(false).copy(result = null))

    @Test
    fun `one category`() = snapshotOf(typical.take(1))

    @Test
    fun `no categories`() = snapshotOf(emptyList())

    @Test
    fun `many categories on a small screen`() {
        paparazzi.unsafeUpdateConfig(SmallScreen)
        val colors = listOf(0xFF5C3DF5, 0xFF12B880, 0xFFF57A3D, 0xFFF53D99, 0xFF3D9EF5)
        snapshotOf(
            List(25) { slice("Category number ${it + 1}", colors[it % 5], 3e12 / (it + 1)) },
            comparison = comparison(true)
        )
    }

    /** Every kind of change, in the order of the categories of [typical]. */
    private fun comparison(sameDays: Boolean): ComparisonState {
        val changes = listOf(
            AmountChange.Up(23),
            AmountChange.Down(8),
            AmountChange.Same,
            AmountChange.New,
            AmountChange.Up(1200),
            AmountChange.Up(3),
        )
        return ComparisonState(
            range = ComparisonRange(
                monthValue = 2,
                sameDays = sameDays,
                range = FromToTimeRange(
                    from = Instant.parse("2020-02-01T12:00:00Z"),
                    to = Instant.parse("2020-02-20T12:00:00Z")
                )
            ),
            monthName = "February",
            result = Comparison(
                total = AmountChange.Up(23),
                difference = 400_000.0,
                categories = typical.zip(changes)
                    .associate { (slice, change) -> slice.category?.id to change }
                    .toImmutableMap()
            )
        )
    }

    private fun snapshotOf(
        slices: List<CategoryAmount>,
        selected: CategoryAmount? = null,
        comparison: ComparisonState? = null
    ) {
        val state = PieChartStatisticState(
            transactionType = TransactionType.EXPENSE,
            period = TimePeriod(month = Month(3, "March"), year = 2020),
            baseCurrency = "IDR",
            totalAmount = slices.sumOf { it.amount },
            categoryAmounts = slices.toImmutableList(),
            selectedCategory = selected?.let { SelectedCategory(it.category) },
            accountIdFilterList = persistentListOf(),
            showCloseButtonOnly = false,
            filterExcluded = false,
            transactions = persistentListOf(),
            choosePeriodModal = null,
            comparison = comparison,
            loading = false
        )
        snapshot(theme) {
            IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
                // Skips the enter animation, which has not started on the first frame
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    PieChartStatisticUi(state)
                }
            }
        }
    }

    private fun slice(name: String?, color: Long, amount: Double, icon: String? = null) =
        CategoryAmount(
            category = name?.let {
                Category(
                    name = NotBlankTrimmedString.unsafe(it),
                    color = ColorInt(color.toInt()),
                    icon = icon?.let(IconAsset::unsafe),
                    id = CategoryId(UUID.randomUUID()),
                    orderNum = 0.0,
                )
            },
            amount = amount,
            isCategoryUnspecified = name == null
        )

    private companion object {
        val SmallScreen = DeviceConfig.NEXUS_5.copy(fontScale = 1.3f)
    }
}
