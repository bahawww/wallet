@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.filter

import android.content.res.Resources
import com.ivy.base.model.TransactionType
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.filterAmount
import com.ivy.ui.kit.filter.filterChips
import com.ivy.ui.kit.filter.tidied
import com.ivy.ui.kit.filter.without
import com.ivy.ui.testing.kit.isian.Accounts
import com.ivy.ui.testing.kit.isian.accountId
import com.ivy.ui.testing.kit.isian.categoryId
import com.ivy.ui.testing.kit.isian.tagId
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID

private val Words = mapOf(
    R.string.k3_common_expense to "Pengeluaran",
    R.string.k3_common_income to "Pemasukan",
    R.string.k3_common_transfer to "Transfer",
    R.string.k3_common_no_category to "Tanpa kategori",
    R.string.k3_filter_from to "Dari %1\$s",
    R.string.k3_filter_until to "Sampai %1\$s",
    R.string.k3_filter_without to "Tanpa %1\$s",
    R.string.k3_filter_tag to "#%1\$s",
    R.string.k3_filter_tag_deleted to "Tag dihapus",
    R.string.k3_filter_transfers_counted to "Transfer dihitung",
)

class FilterTextsTest {
    private val resources = mockk<Resources> {
        every { getString(any()) } answers { Words.getValue(firstArg()) }
        every { getString(any(), *anyVararg()) } answers {
            Words.getValue(firstArg()).format(*secondArg<Array<Any>>())
        }
    }

    private val everything = TransactionFilter(
        types = setOf(TransactionType.EXPENSE),
        categories = setOf(null, categoryId("gaji"), categoryId("makan")),
        accounts = setOf(accountId("bca")),
        minAmount = BigDecimal(50_000),
        maxAmount = BigDecimal(200_000),
        words = listOf("kopi"),
        withoutWords = listOf("kantor"),
        tags = setOf(tagId("Kuliah")),
        withoutTags = setOf(tagId("Kerja")),
    )

    @Test
    fun `every field is a chip, in the order of the sheet`() {
        chips(everything, countsTransfers = true).map { it.text } shouldBe listOf(
            "Pengeluaran",
            "Makan",
            "Gaji",
            "Tanpa kategori",
            "BCA",
            "Dari 50.000",
            "Sampai 200.000",
            "kopi",
            "Tanpa kantor",
            "#Kuliah",
            "Tanpa #Kerja",
        )
    }

    @Test
    fun `taking off every chip leaves nothing`() {
        var filter = everything
        var left = chips(filter)
        while (left.isNotEmpty()) {
            filter = filter.without(left.first().key as FilterChipKey)
            left = chips(filter)
        }

        filter shouldBe TransactionFilter()
    }

    @Test
    fun `counted transfers is a chip only while transfers come through`() {
        chips(TransactionFilter(), countsTransfers = true).map { it.key } shouldBe
            listOf(FilterChipKey.CountedTransfers)
        chips(TransactionFilter(types = setOf(TransactionType.TRANSFER)), countsTransfers = true)
            .last().text shouldBe "Transfer dihitung"
        chips(TransactionFilter(types = setOf(TransactionType.INCOME)), countsTransfers = true)
            .map { it.text } shouldBe listOf("Pemasukan")
    }

    @Test
    fun `everything chosen in a part is no filter`() {
        val all = TransactionFilter(
            types = TransactionType.entries.toSet(),
            categories = AllCategories.map { it.id }.toSet() + null,
            accounts = Accounts.map { it.id }.toSet(),
        )

        all.tidied(Choices) shouldBe TransactionFilter()
        chips(all).shouldBeEmpty()
    }

    @Test
    fun `from above until is turned around, 0 is no limit`() {
        val turned = TransactionFilter(minAmount = BigDecimal(100_000), maxAmount = BigDecimal(50_000))

        turned.tidied(Choices).minAmount shouldBe BigDecimal(50_000)
        turned.tidied(Choices).maxAmount shouldBe BigDecimal(100_000)
        chips(turned).map { it.text } shouldBe listOf("Dari 50.000", "Sampai 100.000")
        turned.without(FilterChipKey.MinAmount).maxAmount shouldBe BigDecimal(100_000)
        TransactionFilter(minAmount = BigDecimal.ZERO).tidied(Choices) shouldBe TransactionFilter()
    }

    @Test
    fun `a deleted tag keeps its chip, a deleted category has none`() {
        val gone = TransactionFilter(tags = setOf(UUID(1, 1)), categories = setOf(UUID(2, 2)))

        chips(gone).map { it.text } shouldBe listOf("Tag dihapus")
    }

    @Test
    fun `hidden amounts keep the words around them`() {
        val filter = TransactionFilter(minAmount = BigDecimal(50_000))

        filterChips(resources, filter, Choices, countsTransfers = false) { "••••••" }
            .single().text shouldBe "Dari ••••••"
    }

    @Test
    fun `another currency than rupiah has its symbol`() {
        filterAmount(BigDecimal("50.5"), "USD", Locale.forLanguageTag("id-ID")) shouldBe "$50,50"
    }

    private fun chips(
        filter: TransactionFilter,
        countsTransfers: Boolean = false,
        choices: FilterChoices = Choices,
    ) = filterChips(resources, filter, choices, countsTransfers) {
        filterAmount(it, "IDR", Locale.forLanguageTag("id-ID"))
    }
}
