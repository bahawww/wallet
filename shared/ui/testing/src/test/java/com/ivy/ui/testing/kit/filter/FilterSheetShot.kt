@file:Suppress("MagicNumber", "TooManyFunctions")

package com.ivy.ui.testing.kit.filter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.FilterPage
import com.ivy.ui.kit.filter.FilterSheet
import com.ivy.ui.kit.filter.ReportRows
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.TagUi
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.isian.Accounts
import com.ivy.ui.testing.kit.isian.categoryId
import com.ivy.ui.testing.kit.isian.entry
import com.ivy.ui.testing.kit.isian.tagId
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

/** `filter-*`: the sheet alone on an empty page. */
@RunWith(TestParameterInjector::class)
class FilterSheetShot : KitShot() {
    @Test
    fun filter(@TestParameter("L", "K") frame: KitFrame): Unit = shot("filter", frame) {
        Sheet(TransactionFilter(), "Lihat 48 transaksi")
    }

    @Test
    fun filterDipilih(): Unit = shot("filter", KitFrame.D) {
        val filter = TransactionFilter(
            types = setOf(TransactionType.EXPENSE),
            categories = setOf(categoryId("makan"), categoryId("belanja")),
        )
        Sheet(filter, "Lihat 28 transaksi")
    }

    @Test
    fun filterIsi(): Unit = shot("filter-isi", KitFrame.L) {
        val filter = TransactionFilter(
            types = setOf(TransactionType.EXPENSE),
            minAmount = BigDecimal(50_000),
            maxAmount = BigDecimal(200_000),
            words = listOf("kopi", "warung"),
            withoutWords = listOf("kantor"),
            tags = setOf(tagId("Kuliah")),
        )
        Sheet(filter, "Nggak ketemu", canUse = false)
    }

    @Test
    fun filterInsight(): Unit = shot("filter-insight", KitFrame.L) {
        FilterSheet(
            filter = TransactionFilter(),
            choices = FilterChoices(AllCategories.filter { it.type == TransactionType.EXPENSE }, Accounts),
            button = stringResource(R.string.k3_common_use),
            onChange = {},
            onUse = {},
            onDismiss = {},
        )
    }

    @Test
    fun jumlah(): Unit = shot("filter-jumlah", KitFrame.L) {
        Sheet(
            TransactionFilter(minAmount = BigDecimal(50_000)),
            "Lihat 27 transaksi",
            page = FilterPage.Amount,
        )
    }

    @Test
    fun jumlahKecil(): Unit = shot("filter-jumlah", KitFrame.K) {
        Sheet(
            TransactionFilter(minAmount = BigDecimal(50_000)),
            "Lihat 27 transaksi",
            page = FilterPage.Amount,
        )
    }

    @Test
    fun jumlahDuaAngka(): Unit = shot("filter-jumlah", KitFrame.D) {
        Sheet(
            TransactionFilter(minAmount = BigDecimal(50_000), maxAmount = BigDecimal(200_000)),
            "Lihat 18 transaksi",
            page = FilterPage.Amount,
        )
    }

    @Test
    fun kalkulator(): Unit = shot("filter-kalkulator", KitFrame.L) {
        Sheet(
            TransactionFilter(minAmount = BigDecimal(50_000)),
            "Lihat 27 transaksi",
            page = FilterPage.Amount,
            isCalculating = true,
        )
    }

    @Test
    fun kata(): Unit = shot("filter-kata", KitFrame.L) {
        Sheet(
            TransactionFilter(words = listOf("kopi", "warung"), withoutWords = listOf("kantor")),
            "Lihat 9 transaksi",
            page = FilterPage.Words,
        )
    }

    @Test
    fun tag(): Unit = shot("filter-tag", KitFrame.D) {
        Sheet(
            TransactionFilter(tags = setOf(tagId("Kuliah")), withoutTags = setOf(tagId("Kerja"))),
            "Nggak ketemu",
            canUse = false,
            page = FilterPage.Tags,
        )
    }

    @Test
    fun tagBanyak(): Unit = shot("filter-tag", KitFrame.K) {
        val tags = listOf(
            "Kuliah",
            "Kerja",
            "Bulanan",
            "Liburan",
            "Keluarga",
            "Kos",
            "Proyek",
            "Kesehatan",
            "Hadiah",
            "Ramadan",
        ).map { TagUi(tagId(it), it) }
        Sheet(
            TransactionFilter(),
            "Lihat 48 transaksi",
            page = FilterPage.Tags,
            choices = FilterChoices(AllCategories, Accounts, tags),
        )
    }

    @Test
    fun namaPanjang(): Unit = shot("uji-filter-panjang", KitFrame.K) {
        val long = "Makan siang dan jajan sore bareng teman kantor"
        val categories = AllCategories.map {
            CategoryUi(it.id, if (it.name == "Makan") long else it.name, it.icon, it.type)
        }
        Sheet(TransactionFilter(), "Lihat 48 transaksi", choices = FilterChoices(categories, Accounts))
    }

    @Composable
    private fun Sheet(
        filter: TransactionFilter,
        button: String,
        canUse: Boolean = true,
        page: FilterPage = FilterPage.All,
        choices: FilterChoices = Choices,
        isCalculating: Boolean = false,
    ) {
        val from = entry(filter.minAmount?.toDouble() ?: 0.0) { if (isCalculating) calculate(true) }
        val to = entry(filter.maxAmount?.toDouble() ?: 0.0)
        FilterSheet(
            filter = filter,
            choices = choices,
            button = button,
            onChange = {},
            onUse = {},
            onDismiss = {},
            canUse = canUse,
            report = ReportRows("Desember", {}, countsTransfers = false, {}, from, to),
            page = page,
        )
    }
}
