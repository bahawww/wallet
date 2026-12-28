package com.ivy.trends

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContextUseCase
import java.util.UUID
import javax.inject.Inject

/** Reads what Tren and the summary of a month count. */
class TrendsSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val moneyContext: MoneyContextUseCase,
    private val sharedPrefs: SharedPrefs,
) {
    /** Everything is read once, the sheets and the ranges come from it. */
    internal suspend fun read(filter: InsightFilter): TrendsReading {
        val money = moneyContext()
        val unfilled = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "")
            .orEmpty()
            .split(",")
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
            .toSet()
        val startDay = sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1)
        val calculator = TrendsCalculator(
            transactions = transactionRepository.findAllWithOpening(),
            money = money,
            accounts = accountRepository.findAll(),
            unfilled = unfilled,
            filter = filter,
            startDay = startDay,
        )
        return TrendsReading(calculator = calculator, currency = money.base.code, startDay = startDay)
    }
}

internal class TrendsReading(val calculator: TrendsCalculator, val currency: String, val startDay: Int)
