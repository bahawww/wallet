@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.filter

import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.PdfReport
import com.ivy.ui.kit.filter.PdfRow
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.isian.Accounts
import com.ivy.ui.testing.kit.isian.Tags
import com.ivy.ui.testing.kit.isian.categoryId
import java.util.Locale
import kotlin.math.abs

/** The categories of Laporan: all of them. */
internal val AllCategories: List<CategoryUi> = KitFixture.Categories.map {
    val type = if (it.income) TransactionType.INCOME else TransactionType.EXPENSE
    CategoryUi(categoryId(it.id), it.name, it.icon, type)
}

internal val Choices = FilterChoices(AllCategories, Accounts, Tags)

private fun money(amount: Long): String = "%,d".format(Locale.forLanguageTag("id-ID"), abs(amount))

private fun signed(amount: Long): String = (if (amount < 0) "−" else "+") + money(amount)

/** The report of December, as ReportPdfUseCase makes it. */
internal fun decemberReport(filter: String = ""): PdfReport {
    val rows = KitFixture.December.map { tx ->
        PdfRow(
            day = "${tx.date.dayOfMonth} Des",
            name = tx.title,
            note = "bareng Raka, #Kuliah".takeIf { tx.id == 0 },
            category = if (tx.isTransfer) "Transfer" else KitFixture.category(tx.category).name,
            account = KitFixture.account(tx.account).name +
                tx.to?.let { " ke ${KitFixture.account(it).name}" }.orEmpty(),
            amount = if (tx.isTransfer) money(tx.amount) else signed(tx.amount),
        )
    }
    val moved = KitFixture.December.filterNot { it.isTransfer }
    val income = moved.filter { it.amount > 0 }.sumOf { it.amount }
    val expense = moved.filter { it.amount < 0 }.sumOf { it.amount }
    val left = "Rp " + signed(income + expense)
    return PdfReport(
        period = "Desember",
        filter = filter,
        amount = left,
        label = "Selisih",
        rows = rows,
        end = listOf("Pemasukan" to signed(income), "Pengeluaran" to signed(expense), "Selisih" to left),
    )
}
