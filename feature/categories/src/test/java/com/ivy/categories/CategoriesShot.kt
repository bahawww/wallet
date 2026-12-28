package com.ivy.categories

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import com.ivy.wallet.domain.data.SortOrder
import java.time.YearMonth
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `atur-kategori-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class CategoriesShot : KitShot() {

    private val categories = KitFixtureDomain.categories()

    /** December of the fixture, per category. */
    private val spent = mapOf(
        "Makan" to 1_280_000.0,
        "Belanja" to 945_000.0,
        "Tagihan" to 850_000.0,
        "Transport" to 612_000.0,
        "Hiburan" to 573_000.0,
    )

    private val expenses = categories.filter { it.name.value in spent }
        .map { CategoryData(it, expenses = spent.getValue(it.name.value), income = 0.0) }
    private val incomes = categories.filter { it.name.value == "Gaji" }
        .map { CategoryData(it, expenses = 0.0, income = 10_000_000.0) }

    private val idle = listOf("Kos" to "bed", "Kripto" to "currency_btc", "Kucing" to "cat")
        .mapIndexed { index, (name, icon) ->
            val category = Category(
                id = CategoryId(UUID(0x7000L, index.toLong())),
                name = NotBlankTrimmedString.unsafe(name),
                color = ColorInt(0),
                icon = IconAsset.unsafe("kit_cat_$icon"),
                orderNum = 10.0 + index,
            )
            CategoryData(category, expenses = 0.0, income = 0.0)
        }

    private fun state(
        used: List<CategoryData> = expenses,
        unused: List<CategoryData> = emptyList(),
        type: TransactionType = TransactionType.EXPENSE,
        total: Double = 4_260_000.0,
    ): CategoriesScreenState = CategoriesScreenState(
        isLoading = false,
        type = type,
        period = KitPeriod.Month(YearMonth.of(2026, 12)),
        startDay = 1,
        baseCurrency = "IDR",
        total = total,
        used = used.toImmutableList(),
        unused = unused.toImmutableList(),
        own = (used + unused).toImmutableList(),
        sortOrder = SortOrder.DEFAULT,
        isCompact = false,
        isSearchOn = false,
        query = "",
        firstYear = 2025,
        spending = persistentMapOf(),
    )

    private fun page(
        picture: String,
        state: CategoriesScreenState,
        frame: KitFrame = KitFrame.L,
        popup: CategoriesPopup = CategoriesPopup.None,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture, frame, floatingOn(KitTab.More), open) { Page(state, popup) }

    @Composable
    private fun Page(state: CategoriesScreenState, popup: CategoriesPopup) {
        CategoriesPage(state = state, onEvent = {}, onBack = {}, onOpen = {}, opened = popup)
    }

    @Test
    fun categories(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        page("atur-kategori", state(), frame)

    @Test
    fun income(): Unit = page(
        "atur-kategori-masuk",
        state(used = incomes, type = TransactionType.INCOME, total = 10_000_000.0),
    )

    @Test
    fun unused(): Unit = page("atur-kategori-belum", state(unused = idle))

    @Test
    fun noTransactions(): Unit =
        page("atur-kategori-kosong", state(used = emptyList(), unused = expenses, total = 0.0))

    @Test
    fun noCategories(): Unit = page("atur-kategori-nol", state(used = emptyList(), total = 0.0))

    @Test
    fun nothingFound(): Unit =
        page("atur-kategori-cari", state().copy(isSearchOn = true, query = "zzz"))

    @Test
    fun compact(): Unit = page("atur-kategori-daftar", state().copy(isCompact = true))

    @Test
    fun sort(): Unit = page("atur-kategori-urut", state(), popup = CategoriesPopup.Sort)

    @Test
    fun arrange(): Unit = page("atur-kategori-susun", state(), popup = CategoriesPopup.Arrange)

    @Test
    fun hidden(): Unit =
        page("atur-kategori-hide", state(), open = KitOpen(hidesAmounts = true))

    @Test
    fun loading(): Unit = page(
        "atur-kategori-muat",
        state().copy(isLoading = true, unused = persistentListOf()),
    )
}
