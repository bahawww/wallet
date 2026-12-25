package com.ivy.piechart

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.time.LocalDate
import java.util.Locale
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class CategoriesPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val month = listOf(
        categoryAmount("Makan", 1_280_000.0, 0xFFE67B45, "restaurant"),
        categoryAmount("Belanja", 945_000.0, 0xFF14CC9E, "groceries"),
        categoryAmount("Tagihan", 850_000.0, 0xFF6B4DFF, "bills"),
        categoryAmount("Transport", 612_000.0, 0xFF457BE6, "transport"),
        categoryAmount("Hiburan", 573_000.0, 0xFFFF4CA6, "game"),
    )
    private val salary = listOf(categoryAmount("Gaji", 10_000_000.0, 0xFF45E67B, "work"))

    @Before
    fun setup() {
        // The strings and the numbers of the design
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        hideZeroDecimalsOfIdr = true
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6_PRO.copy(locale = "in"))
    }

    @After
    fun tearDown() {
        Locale.setDefault(Locale.US)
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun month() = snapshotOf(state(month, salary))

    @Test
    fun `selected category`() = snapshotOf(state(month, salary, selected = month[1].key))

    @Test
    fun `no transaction yet`() = snapshotOf(state(emptyList(), emptyList(), hasTransactions = false))

    @Test
    fun `month without spending`() = snapshotOf(state(emptyList(), salary, hideIncome = true))

    @Test
    fun `month without transactions`() = snapshotOf(state(emptyList(), emptyList()))

    @Test
    fun `many categories`() = manyCategories().let {
        snapshotOf(state(it, salary, selected = it[9].key))
    }

    @Test
    fun `small screen with large text`() {
        paparazzi.unsafeUpdateConfig(Small)
        snapshotOf(state(month, salary, selected = month[1].key))
    }

    @Test
    fun `long names and amounts on a small screen`() {
        paparazzi.unsafeUpdateConfig(Small)
        hideZeroDecimalsOfIdr = false
        val factor = 9_000_000.0
        snapshotOf(state(manyCategories().map { it.copy(amount = it.amount * factor) }, salary))
    }

    @Test
    fun `one account`() = snapshotOf(state(month, salary, selected = month[2].key), isTab = false)

    private fun manyCategories(): List<CategoryAmount> {
        val picked = listOf(0xFF14CC9E, 0xFFFF4060, 0xFFFFF799, 0xFFAAF2E0, 0xFFF29F30, 0xFF6B4DFF, 0xFFFFCCD5)
        val names = listOf(
            "Makanan dan minuman",
            "Tagihan",
            "Transport",
            "Bahan makanan dan kebutuhan rumah",
            "Hiburan",
            "Belanja",
            "Hadiah",
        )
        return names.mapIndexed { index, name ->
            categoryAmount(name, 900_000.0 / (index + 1), picked[index], orderNum = index.toDouble())
        } + categoryAmount(null, 98_000.0) + List(6) {
            categoryAmount("Kategori ${it + 8}", 60_000.0 / (it * it + 1), picked[it], orderNum = it + 7.0)
        }
    }

    private fun state(
        expenses: List<CategoryAmount>,
        income: List<CategoryAmount>,
        selected: String? = null,
        hasTransactions: Boolean = true,
        hideIncome: Boolean = false,
    ) = CategoriesPageState(
        transactionType = TransactionType.EXPENSE,
        period = TimePeriod(month = Month(12, "Desember"), year = LocalDate.now().year),
        baseCurrency = "IDR",
        chart = CategoryTotals(expenses.sumOf { it.amount }, expenses.toImmutableList()).toChart(),
        income = income.toImmutableList(),
        selectedKey = selected,
        accountIdFilterList = persistentListOf(),
        hasPeriod = true,
        hideIncome = hideIncome,
        hasTransactions = hasTransactions
    )

    private fun snapshotOf(state: CategoriesPageState, isTab: Boolean = true) {
        val pages = @Composable {
            ConnectedChoice(
                options = listOf("Kategori", "Tren", "Laporan"),
                selected = "Kategori",
                onSelect = {},
                label = { it }
            )
        }
        snapshot(theme) {
            IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
                CategoriesUi(state = state, onEvent = {}, pages = pages.takeIf { isTab })
            }
        }
    }

    private companion object {
        /** 360 dp wide, the narrowest screen that has to work. */
        val Small = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f, locale = "in")
    }
}
