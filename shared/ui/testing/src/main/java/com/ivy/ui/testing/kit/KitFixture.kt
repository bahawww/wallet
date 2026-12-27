@file:Suppress(
    "MaxLineLength", "ArgumentListWrapping", "ParameterListWrapping",
    "MagicNumber", "DataClassTypedIDs", "DataClassFunctions", "DataClassDefaultValues",
)

package com.ivy.ui.testing.kit

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Negative [amount] = money out. Of a transfer: always positive, from [account] to [to]. */
data class FxTx(
    val id: Int, val date: LocalDate, val time: LocalTime, val title: String, val category: String,
    val account: String, val amount: Long, val to: String?,
) {
    val isTransfer: Boolean get() = to != null
}

/** [color] is the card. [icon] is the saved icon: a bank and an e-wallet show their logo instead. */
data class FxAccount(val id: String, val name: String, val color: Long, val icon: String, val balance: Long)
data class FxCategory(val id: String, val name: String, val icon: String, val income: Boolean = false)
data class FxBudget(val category: String, val name: String, val limit: Long)

/** [saved] is part of the balance of [account]. */
data class FxGoal(
    val id: String, val name: String, val account: String, val target: Long, val saved: Long, val deadline: LocalDate,
)

enum class FxCycle { Once, Month, Year }

/** [due] is the one of December, or the first one after it. [paidBy] is the title of what paid it in December. */
data class FxBill(
    val name: String, val category: String, val account: String, val amount: Long, val due: LocalDate,
    val cycle: FxCycle = FxCycle.Month, val paidBy: String? = null, val before: Int = 3, val income: Boolean = false,
)

data class FxPayment(val date: LocalDate, val amount: Long)

/** [lent] = "Aku pinjemin". [parts] = the coupons of the ticket. The payments have no transactions. */
data class FxLoan(
    val id: String, val name: String, val lent: Boolean, val amount: Long, val parts: Int, val nextDue: LocalDate,
    val account: String, val note: String?, val start: LocalDate, val payments: List<FxPayment>,
) {
    val paid: Long get() = payments.sumOf { it.amount }
    val left: Long get() = amount - paid
}

data class FxTemplate(
    val name: String, val amount: Long, val account: String, val category: String? = null, val to: String? = null,
)

data class FxRate(val code: String, val name: String, val symbol: String, val rupiah: Double)
data class FxMonth(val year: Int, val month: Int, val income: Long, val expense: Long, val endBalance: Long)

/** The one story of the mockup: every number of every picture comes from here. Lists have the order of the screen. */
object KitFixture {
    val Zone: ZoneId = ZoneId.of("Asia/Jakarta")
    val Now: LocalDateTime = LocalDateTime.of(2026, 12, 24, 17, 20) // Kamis
    val Today: LocalDate = Now.toLocalDate()
    const val Currency = "IDR"
    val Tags = listOf("Kuliah", "Kerja", "Bulanan")

    val Accounts = listOf(
        FxAccount("bca", "BCA", 0xFF0060AF, "bank", 8_465_500),
        FxAccount("darurat", "Dana darurat", 0xFFDCDDE2, "safe", 2_000_000), // the only card with inkOn
        FxAccount("gopay", "GoPay", 0xFF00AED6, "account", 1_284_500),
        FxAccount("tunai", "Tunai", 0xFFDE8C00, "cash", 700_000),
    )

    val Categories = listOf(
        FxCategory("makan", "Makan", "kit_cat_makan"),
        FxCategory("belanja", "Belanja", "kit_cat_belanja"),
        FxCategory("tagihan", "Tagihan", "kit_cat_tagihan"),
        FxCategory("transport", "Transport", "kit_cat_transport"),
        FxCategory("hiburan", "Hiburan", "kit_cat_hiburan"),
        FxCategory("gaji", "Gaji", "kit_cat_gaji", income = true),
    )

    /** 1 to 24 December, newest day first. Within a day it is the order of the screen, not of the time: do not sort. */
    val December: List<FxTx> = parse(DecemberRows, firstId = 0)

    /** October 2025 to 30 November 2026, newest first. Before the first one every account has 0. */
    val Earlier: List<FxTx> = (parse(LateNovemberRows, 1_000) + parse(HistoryRows, 2_000)).sortedByDescending { it.date }
    val All: List<FxTx> = December + Earlier

    val Months = listOf(
        FxMonth(2025, 10, 5_500_000, 5_400_000, 100_000), FxMonth(2025, 11, 5_500_000, 5_350_000, 250_000),
        FxMonth(2025, 12, 5_500_000, 5_290_000, 460_000), FxMonth(2026, 1, 5_500_000, 5_200_000, 760_000),
        FxMonth(2026, 2, 5_500_000, 5_300_000, 960_000), FxMonth(2026, 3, 5_500_000, 5_150_000, 1_310_000),
        FxMonth(2026, 4, 5_500_000, 5_200_000, 1_610_000), FxMonth(2026, 5, 5_500_000, 5_000_000, 2_110_000),
        FxMonth(2026, 6, 5_500_000, 5_100_000, 2_510_000), FxMonth(2026, 7, 6_000_000, 5_350_000, 3_160_000),
        FxMonth(2026, 8, 6_000_000, 4_900_000, 4_260_000), FxMonth(2026, 9, 6_000_000, 5_700_000, 4_560_000),
        FxMonth(2026, 10, 6_000_000, 5_100_000, 5_460_000), FxMonth(2026, 11, 6_000_000, 4_750_000, 6_710_000),
        FxMonth(2026, 12, 10_000_000, 4_260_000, 12_450_000),
    )

    val Budgets = listOf(
        FxBudget("makan", "Makan", 1_500_000), FxBudget("belanja", "Belanja", 1_200_000),
        FxBudget("transport", "Transport", 700_000), FxBudget("hiburan", "Hiburan", 500_000),
    )

    val Goals = listOf(
        FxGoal("darurat", "Dana darurat", "darurat", 6_000_000, 1_200_000, LocalDate.of(2027, 8, 31)),
        FxGoal("laptop", "Laptop", "bca", 9_000_000, 600_000, LocalDate.of(2027, 12, 31)),
        FxGoal("liburan", "Liburan", "darurat", 2_500_000, 200_000, LocalDate.of(2027, 5, 31)),
    )

    val Bills = listOf(
        FxBill("Netflix", "hiburan", "bca", 120_000, dec(1), paidBy = "Netflix"),
        FxBill("Spotify", "hiburan", "bca", 59_000, dec(5), paidBy = "Spotify"),
        FxBill("Telkomsel", "tagihan", "bca", 115_000, dec(8), paidBy = "Telkomsel"),
        FxBill("Listrik PLN", "tagihan", "bca", 350_000, dec(10), paidBy = "Listrik PLN"),
        FxBill("IndiHome", "tagihan", "bca", 385_000, dec(15), paidBy = "IndiHome"),
        FxBill("Gaji", "gaji", "bca", 10_000_000, dec(23), paidBy = "Gaji Desember", before = 0, income = true),
        FxBill("Iuran RT", "tagihan", "tunai", 50_000, dec(20)), // late
        FxBill("YouTube", "hiburan", "gopay", 59_000, dec(26)),
        FxBill("ChatGPT", "tagihan", "bca", 115_000, dec(28)),
        FxBill("Canva", "tagihan", "bca", 176_000, dec(28), FxCycle.Year, before = 1),
        FxBill("Gym", "hiburan", "bca", 150_000, dec(30)),
        FxBill("Freelance", "gaji", "bca", 750_000, dec(31), FxCycle.Once, before = 0, income = true),
        FxBill("Pajak motor", "transport", "bca", 285_000, LocalDate.of(2027, 1, 12), FxCycle.Once, before = 0),
    )

    val Loans = listOf(
        loan("raka", true, 1_500_000, 5, dec(28), "bca", "Servis motor", LocalDate.of(2026, 8, 28), 3, 300_000),
        loan("sinta", true, 250_000, 1, dec(31), "tunai", "Tiket konser", LocalDate.of(2026, 11, 28), 0, 0),
        loan("dimas", true, 400_000, 2, LocalDate.of(2027, 1, 5), "gopay", null, LocalDate.of(2026, 10, 5), 1, 200_000),
        loan("mira", false, 150_000, 1, dec(27), "gopay", null, LocalDate.of(2026, 11, 27), 0, 0),
        loan("bayu", false, 1_200_000, 6, LocalDate.of(2027, 1, 10), "bca", "Uang kos", LocalDate.of(2026, 9, 10), 2, 200_000),
    )

    val Templates = listOf(
        FxTemplate("Warung Bu Sri", 28_000, "gopay", "makan"), FxTemplate("Gojek", 17_500, "gopay", "transport"),
        FxTemplate("Kopi Kenangan", 24_000, "gopay", "makan"), FxTemplate("Isi saldo GoPay", 500_000, "bca", to = "gopay"),
    )

    val Rates = listOf(
        FxRate("USD", "Dolar AS", "$", 16_700.0), FxRate("EUR", "Euro", "€", 19_500.0),
        FxRate("SGD", "Dolar Singapura", "S$", 12_900.0), FxRate("JPY", "Yen Jepang", "¥", 107.0),
        FxRate("MYR", "Ringgit Malaysia", "RM", 4_050.0),
    )

    val Total: Long get() = Accounts.sumOf { it.balance }

    fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)
    fun account(id: String): FxAccount = Accounts.first { it.id == id }
    fun category(id: String): FxCategory = Categories.first { it.id == id }

    fun spent(from: LocalDate, to: LocalDate = from, category: String? = null): Long = -All.sumOf {
        val counts = !it.isTransfer && it.amount < 0 && it.date in from..to && (category == null || it.category == category)
        if (counts) it.amount else 0L
    }

    /** What is left of a budget. Minus = over. */
    fun left(budget: FxBudget): Long = budget.limit - spent(dec(1), Today, budget.category)

    /** At the end of [date]. Without [account]: of all of them. */
    fun balanceAt(date: LocalDate, account: String? = null): Long = All.sumOf {
        when {
            it.date > date -> 0L
            !it.isTransfer -> if (account == null || it.account == account) it.amount else 0L
            else -> (if (it.to == account) it.amount else 0L) - (if (it.account == account) it.amount else 0L)
        }
    }

    /** What is not paid in December: the [late] ones or the next ones. */
    fun unpaid(late: Boolean): List<FxBill> =
        Bills.filter { it.paidBy == null && it.due <= dec(31) && (it.due < Today) == late }

    /** "Biasanya": spent until this [day] of the month, the average of the three months before. */
    fun usualUntil(day: Int): Long = Math.round(
        (9..11).sumOf { month ->
            val first = LocalDate.of(2026, month, 1)
            spent(first, first.withDayOfMonth(minOf(day, first.lengthOfMonth())))
        } / 3.0
    )

    private fun loan(
        id: String, lent: Boolean, amount: Long, parts: Int, nextDue: LocalDate, account: String, note: String?,
        start: LocalDate, paidTimes: Int, each: Long,
    ): FxLoan = FxLoan(
        id = id, name = id.replaceFirstChar { it.uppercase() }, lent = lent, amount = amount, parts = parts,
        nextDue = nextDue, account = account, note = note, start = start,
        payments = (1..paidTimes).map { FxPayment(start.plusMonths(it.toLong()), each) },
    )

    @Suppress("DestructuringDeclarationWithTooManyEntries")
    private fun parse(rows: String, firstId: Int): List<FxTx> = rows.trim().lines().mapIndexed { index, row ->
        val (day, title, category, account, amount) = row.split('|')
        val (to, time) = row.split('|').drop(5)
        FxTx(
            id = firstId + index, date = LocalDate.of(2026, 11, 30).plusDays(day.toLong()),
            time = LocalTime.of(time.take(2).toInt(), time.takeLast(2).toInt()), title = title, category = category,
            account = account, amount = amount.toLong(), to = to.ifEmpty { null },
        )
    }
}
