package com.ivy.reports

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.money.happened
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.ui.R
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.filter.PdfReport
import com.ivy.ui.kit.filter.PdfRow
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitSymbol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/** The PDF of Laporan, also of Kategori and Tren: what happened and passes a filter, as text. */
class ReportPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val filterTransactions: FilterTransactions,
    private val moneyContext: MoneyContextUseCase,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    /** [chips] with real amounts, the PDF does not follow Hide saldo. Null: nothing happened. */
    suspend operator fun invoke(
        filter: TransactionFilter,
        period: String,
        chips: List<String>,
        countsTransfers: Boolean = false,
    ): PdfReport? = withContext(dispatchers.io) {
        val money = moneyContext()
        val transactions = filterTransactions(filter)
            .filter { it.happened(money.today, money.dayOf) }
            .sortedByDescending { it.time }
        if (transactions.isEmpty()) return@withContext null

        val rules = ReportRules(money, filter.accounts, countsTransfers)
        val sums = rules.sums(transactions)
        val names = ReportNames(
            categories = categoryRepository.findAll().associate { it.id.value to it.name.value },
            tags = tagRepository.findAll().associate { it.id.value to it.name.value },
        )
        val words = PdfWords(
            // The language of the app, which can differ from the one of the phone
            context = ContextCompat.getContextForLanguage(context),
            base = money.base.code,
            accounts = accountRepository.findAll().associate { it.id.value to it.name.value },
        )
        PdfReport(
            period = period,
            filter = chips.joinToString(", "),
            amount = words.withSymbol(sums.total.amount, sums.total.kind == ReportTotal.Kind.Difference),
            label = words.text(sums.total.kind.label()),
            rows = transactions.map { words.row(rules.row(it, names, sums.isSigned)) },
            end = words.end(sums),
        )
    }

    private inner class PdfWords(
        private val context: Context,
        private val base: String,
        private val accounts: Map<UUID, String>,
    ) {
        private val locale: Locale = context.resources.configuration.locales[0]

        fun text(@StringRes id: Int): String = context.getString(id)

        fun row(row: ReportRow): PdfRow {
            val transfer = text(R.string.k3_common_transfer)
            val note = (listOfNotNull(row.note) + row.tags.map { "#$it" }).joinToString(", ")
            return PdfRow(
                day = kitDate(row.day, timeProvider.localDateNow(), locale),
                name = row.title ?: when {
                    row.isTransfer -> transfer
                    else -> row.category ?: text(R.string.k3_common_no_category)
                },
                note = note.takeIf { it.isNotEmpty() },
                category = if (row.isTransfer) transfer else row.category.orEmpty(),
                account = account(row),
                amount = coded(row.amount, row.currency, row.sign),
                baseAmount = row.other?.let { coded(it, row.otherCurrency, row.otherSign) },
            )
        }

        /** "BCA", or "BCA ke GoPay". */
        private fun account(row: ReportRow): String {
            val old = text(R.string.k3_common_old_account)
            val from = accounts[row.account] ?: old
            if (!row.isTransfer) return from
            return context.getString(R.string.k3_common_route, from, accounts[row.toAccount] ?: old)
        }

        /** "−28.000", and "−USD 1,05" for another currency than the one of the app. */
        private fun coded(value: Double, currency: String, sign: KitSign): String {
            val amount = kitAmount(value, currency, locale, sign)
            if (currency == base) return amount
            val digits = amount.trimStart('+', '\u2212')
            return amount.dropLast(digits.length) + "$currency $digits"
        }

        /** "Rp +5.740.000". */
        fun withSymbol(value: Double, isSigned: Boolean): String {
            val sign = if (isSigned) KitSign.Both else KitSign.None
            return "${kitSymbol(base)} ${kitAmount(value, base, locale, sign)}"
        }

        fun end(sums: ReportSums): List<Pair<String, String>> {
            val total = sums.total
            val last = text(total.kind.sumLabel()) to
                withSymbol(total.amount, total.kind == ReportTotal.Kind.Difference)
            if (!sums.isSigned) return listOf(last)
            return listOf(
                text(R.string.k3_common_income) to plain(sums.income),
                text(R.string.k3_common_expense) to plain(sums.expenses.negate()),
                last,
            )
        }

        private fun plain(value: BigDecimal): String = kitAmount(value.toDouble(), base, locale, KitSign.Both)
    }
}

/** The last line of a receipt: "Selisih" below what it is made of, else only "Total". */
@StringRes
internal fun ReportTotal.Kind.sumLabel(): Int =
    if (this == ReportTotal.Kind.Difference) label() else R.string.k3_report_total

@StringRes
internal fun ReportTotal.Kind.label(): Int = when (this) {
    ReportTotal.Kind.Nothing -> R.string.k3_report_total
    ReportTotal.Kind.Income -> R.string.k3_common_income
    ReportTotal.Kind.Expenses -> R.string.k3_common_expense
    ReportTotal.Kind.Difference -> R.string.k3_common_difference
    ReportTotal.Kind.Transfers -> R.string.k3_common_transfer
}
