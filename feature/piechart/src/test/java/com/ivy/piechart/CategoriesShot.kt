@file:Suppress("MagicNumber")

package com.ivy.piechart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.design.system.IvyMaterial3Theme
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.TransactionFilter
import com.ivy.piechart.action.TransferCategoryId
import com.ivy.ui.R
import com.ivy.ui.kit.benda.KitInsets
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.filter.FilterChip
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.FilterSheet
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.frame.rememberKitWindowState
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** The pictures `insight-*` and `katakun-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class CategoriesShot : KitShot() {

    /** `y=400` of the pictures is past the end of the page. */
    private val end = 400

    private val insight = floatingOn(KitTab.Insight)
    private val account = floatingOn(KitTab.Home, KitDock.AddOnly)

    @Composable
    private fun Insight(state: CategoriesPageState, filter: ImmutableList<String> = persistentListOf()) {
        CategoriesUi(
            state = state,
            onEvent = {},
            onOpen = {},
            actions = InsightActions(chips = filter.map(::chip)),
            pages = { Pages() },
        )
    }

    @Composable
    private fun Pages() {
        Segmented(
            items = listOf(
                stringResource(R.string.k3_common_category),
                stringResource(R.string.k3_common_trend),
                stringResource(R.string.k3_common_report),
            ),
            selected = 0,
            onSelect = {},
        )
    }

    @Composable
    private fun Account(state: CategoriesPageState) {
        CategoriesUi(state = state, onEvent = {}, onOpen = {})
    }

    /** "cat:makan" or "acc:gopay", "cat:" = without a category. */
    private fun chip(of: String): FilterChip {
        val id = of.substringAfter(':')
        return when {
            of.startsWith("acc") -> FilterChip(
                KitFixture.account(id).name,
                FilterChipKey.InAccount(KitFixtureDomain.accountId(id))
            )

            id.isEmpty() -> FilterChip("Tanpa kategori", FilterChipKey.InCategory(null))
            else -> FilterChip(
                KitFixture.category(id).name,
                FilterChipKey.InCategory(KitFixtureDomain.categoryId(id))
            )
        }
    }

    private fun filterOf(chips: List<String>): InsightFilter = InsightFilter(
        categories = chips.filter { it.startsWith("cat") }
            .map { it.substringAfter(':').takeIf(String::isNotEmpty)?.let(KitFixtureDomain::categoryId) }
            .toSet(),
        accounts = chips.filter { it.startsWith("acc") }
            .map { KitFixtureDomain.accountId(it.substringAfter(':')) }
            .toSet(),
    )

    private fun filtered(vararg chips: String): CategoriesPageState =
        CategoriesFixture.state(filter = filterOf(chips.toList()))

    private fun page(
        picture: String,
        frame: KitFrame,
        state: CategoriesPageState = CategoriesFixture.state(),
        chips: List<String> = emptyList(),
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
    ): Unit = shot(picture, frame, floating = insight, open = open, fontScale = fontScale) {
        Insight(state, chips.toImmutableList())
    }

    private fun accountPage(picture: String, frame: KitFrame, state: CategoriesPageState): Unit =
        shot(picture, frame, floating = account) { Account(state) }

    /**
     * A page that is scrolled to its end. The first measure has to know the bars already, or the scroll of
     * KitShot stops short by their height.
     */
    @Composable
    private fun AtEnd(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalKitInsets provides KitInsets(44.dp, 18.dp), content = content)
    }

    private fun keyOf(category: String): String = KitFixtureDomain.categoryId(category).toString()

    @Test
    fun insight(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("insight", frame)

    @Test
    fun bottom(): Unit = shot("insight-bawah", KitFrame.L, floating = insight, open = KitOpen(scroll = end)) {
        AtEnd { Insight(CategoriesFixture.state()) }
    }

    @Test
    fun picked(): Unit = page(
        "insight-pilih",
        KitFrame.L,
        CategoriesFixture.state(selected = keyOf("transport")),
    )

    @Test
    fun many(): Unit = page(
        "insight-banyak",
        KitFrame.L,
        CategoriesFixture.state(extras = CategoriesFixture.nine()),
    )

    // The dark picture of the small phone: the theme is chosen here
    @Test
    fun manySmall(): Unit = shot("insight-banyak", KitFrame.K, floating = null) {
        IvyMaterial3Theme(dark = true, isTrueBlack = true) {
            KitWindow(floating = insight, state = rememberKitWindowState()) {
                Insight(
                    CategoriesFixture.state(
                        extras = CategoriesFixture.nine(sedekah = "Sedekah dan zakat keluarga")
                    )
                )
            }
        }
    }

    @Test
    fun others(): Unit = page(
        "insight-lainnya",
        KitFrame.D,
        CategoriesFixture.state(selected = SmallCategoriesKey, extras = CategoriesFixture.nine()),
    )

    @Test
    fun longNames(): Unit = page(
        "insight-panjang",
        KitFrame.K,
        CategoriesFixture.state(
            extras = listOf(
                CategoriesFixture.Extra(
                    "rumah",
                    "Perbaikan rumah dan perabotan",
                    "kit_cat_house",
                    123_456_789
                ),
                CategoriesFixture.Extra("hadiah", "Hadiah keluarga", "kit_cat_hand_heart", 50_000),
            )
        ),
        open = KitOpen(scroll = 330),
    )

    @Test
    fun hugeFont(): Unit = page("insight-besar", KitFrame.L, open = KitOpen(scroll = 250), fontScale = 1.6f)

    @Test
    fun filter(): Unit = page(
        "insight-filter",
        KitFrame.L,
        filtered("cat:makan", "cat:transport", "acc:gopay"),
        chips = listOf("cat:makan", "cat:transport", "acc:gopay"),
    )

    @Test
    fun filterWithoutResult(): Unit = page(
        "insight-filter-nihil",
        KitFrame.L,
        filtered("cat:", "acc:gopay"),
        chips = listOf("cat:", "acc:gopay"),
    )

    @Test
    fun filterSheet(@TestParameter("L", "D") frame: KitFrame): Unit = sheet(
        "insight-filter-lembar",
        frame,
        chips = listOf("cat:makan", "acc:bca"),
    )

    @Test
    fun emptySheet(): Unit = sheet("filter-insight", KitFrame.L, chips = emptyList())

    private fun sheet(picture: String, frame: KitFrame, chips: List<String>): Unit =
        shot(picture, frame, floating = insight) {
            val filter = filterOf(chips)
            Insight(CategoriesFixture.state(filter = filter), chips.toImmutableList())
            FilterSheet(
                filter = TransactionFilter(categories = filter.categories, accounts = filter.accounts),
                choices = choices(),
                button = stringResource(R.string.k3_common_use),
                onChange = {},
                onUse = {},
                onDismiss = {},
            )
        }

    private fun choices(): FilterChoices = FilterChoices(
        categories = KitFixture.Categories.filterNot { it.income }.map {
            CategoryUi(KitFixtureDomain.categoryId(it.id), it.name, it.icon, TransactionType.EXPENSE)
        },
        accounts = KitFixture.Accounts.map {
            AccountUi(
                KitFixtureDomain.accountId(it.id),
                it.name,
                KitFixture.Currency,
                it.color.toInt(),
                it.icon,
            )
        },
    )

    @Test
    fun hiddenAmounts(): Unit = page("insight-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun hiddenIncome(): Unit = shot(
        "insight-tanpa-pemasukan",
        KitFrame.L,
        floating = insight,
        open = KitOpen(scroll = end, hidesIncome = true),
    ) {
        AtEnd { Insight(CategoriesFixture.state()) }
    }

    /** Nothing was ever recorded. */
    private fun untouched(): CategoriesPageState {
        val state = CategoriesFixture.state(period = CategoriesFixture.month(YearMonth.of(2027, 1)))
        return state.copy(
            period = CategoriesFixture.month(YearMonth.of(2026, 12)),
            data = state.data?.copy(hasTransactions = false),
        )
    }

    @Test
    fun first(@TestParameter("L", "D") frame: KitFrame): Unit = page("insight-kosong", frame, untouched())

    @Test
    fun emptyPeriod(): Unit = page(
        "insight-nihil",
        KitFrame.L,
        CategoriesFixture.state(period = CategoriesFixture.month(YearMonth.of(2027, 1))),
    )

    @Test
    fun incomeOnly(): Unit = page(
        "insight-masuk",
        KitFrame.L,
        CategoriesFixture.state(
            period = CategoriesFixture.days(23, 23),
            filter = filterOf(listOf("cat:gaji")),
        ),
        chips = listOf("cat:gaji"),
    )

    @Test
    fun loading(): Unit = page("insight-muat", KitFrame.L, CategoriesFixture.state().copy(data = null))

    @Test
    fun failed(@TestParameter("L", "D") frame: KitFrame): Unit = page(
        "insight-gagal",
        frame,
        CategoriesFixture.state().copy(data = null, isFailed = true),
    )

    @Test
    fun ofAccount(@TestParameter("L", "D") frame: KitFrame): Unit = accountPage(
        "katakun",
        frame,
        CategoriesFixture.state(account = "bca"),
    )

    @Test
    fun ofAccountSmall(): Unit = accountPage(
        "katakun",
        KitFrame.K,
        CategoriesFixture.state(type = TransactionType.INCOME, account = "darurat"),
    )

    @Test
    fun ofAccountIncome(): Unit = accountPage(
        "katakun-masuk",
        KitFrame.L,
        CategoriesFixture.state(type = TransactionType.INCOME, account = "gopay"),
    )

    @Test
    fun ofAccountPicked(): Unit = accountPage(
        "katakun-pilih",
        KitFrame.L,
        CategoriesFixture.state(account = "bca", selected = TransferCategoryId.value.toString()),
    )

    @Test
    fun ofAccountEmpty(): Unit = accountPage(
        "katakun-nihil",
        KitFrame.L,
        CategoriesFixture.state(account = "darurat"),
    )
}
