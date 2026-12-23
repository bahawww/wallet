package com.ivy.wallet.domain.deprecated.logic.currency

import com.ivy.base.legacy.Transaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import java.util.UUID
import javax.inject.Inject

@Deprecated("Use FP style, look into `domain.fp` package")
class ExchangeRatesLogic @Inject constructor(
    private val exchangeRatesDao: ExchangeRatesDao
) {
    suspend fun amountBaseCurrency(
        plannedPayment: PlannedPaymentRule,
        baseCurrency: String,
        accounts: List<Account> // helper
    ): Double {
        return amountBaseCurrency(
            amount = plannedPayment.amount,
            accountId = plannedPayment.accountId,
            baseCurrency = baseCurrency,
            accounts = accounts
        )
    }

    suspend fun amountBaseCurrency(
        transaction: Transaction,
        baseCurrency: String,
        accounts: List<Account> // helper
    ): Double {
        return amountBaseCurrency(
            amount = transaction.amount.toDouble(),
            accountId = transaction.accountId,
            baseCurrency = baseCurrency,
            accounts = accounts
        )
    }

    suspend fun toAmountBaseCurrency(
        transaction: Transaction,
        baseCurrency: String,
        accounts: List<Account> // helper
    ): Double {
        val amount = transaction.toAmount ?: transaction.amount
        val toCurrency = accounts.find { it.id == transaction.toAccountId }?.currency
            ?: return amount.toDouble() // no conversion

        return amountBaseCurrency(
            amount = amount.toDouble(),
            amountCurrency = toCurrency,
            baseCurrency = baseCurrency
        )
    }

    private suspend fun amountBaseCurrency(
        amount: Double,
        accountId: UUID,
        baseCurrency: String,
        accounts: List<Account> // helper
    ): Double {
        val trnCurrency = accounts.find { it.id == accountId }?.currency
            ?: return amount // no conversion

        return amountBaseCurrency(
            amount = amount,
            amountCurrency = trnCurrency,
            baseCurrency = baseCurrency
        )
    }

    /**
     * @return 0 when the exchange rate is missing, so the amount is left out of base currency totals
     */
    suspend fun amountBaseCurrency(
        amount: Double,
        amountCurrency: String,
        baseCurrency: String
    ): Double {
        return convertAmountOrNull(
            baseCurrency = baseCurrency,
            amount = amount,
            fromCurrency = amountCurrency,
            toCurrency = baseCurrency
        ) ?: 0.0
    }

    /**
     * Suggests a converted amount. It's 1:1 when the exchange rate is missing: don't use it for totals.
     */
    suspend fun convertAmount(
        baseCurrency: String,
        amount: Double,
        fromCurrency: String,
        toCurrency: String
    ): Double {
        return convertAmountOrNull(
            baseCurrency = baseCurrency,
            amount = amount,
            fromCurrency = fromCurrency,
            toCurrency = toCurrency
        ) ?: amount
    }

    /**
     * @return null when an exchange rate is missing
     */
    suspend fun convertAmountOrNull(
        baseCurrency: String,
        amount: Double,
        fromCurrency: String,
        toCurrency: String
    ): Double? {
        if (fromCurrency == toCurrency) return amount

        val rateFrom = exchangeRate(baseCurrency = baseCurrency, currency = fromCurrency)
        val rateTo = exchangeRate(baseCurrency = baseCurrency, currency = toCurrency)
        return if (rateFrom != null && rateTo != null) amount / rateFrom * rateTo else null
    }

    /**
     * base = BGN, currency = EUR => rate = 0.51
     */
    private suspend fun exchangeRate(
        baseCurrency: String,
        currency: String
    ): Double? {
        if (currency == baseCurrency) return 1.0

        return exchangeRatesDao.findByBaseCurrencyAndCurrency(
            baseCurrency = baseCurrency,
            currency = currency
        )?.rate?.takeIf { it > 0 }
    }
}

@Deprecated("Use FP style, look into `domain.fp` package")
suspend fun Iterable<Transaction>.sumInBaseCurrency(
    exchangeRatesLogic: ExchangeRatesLogic,
    settingsDao: SettingsDao,
    accountDao: AccountDao,
): Double {
    val baseCurrency = settingsDao.findFirst().currency
    val accounts = accountDao.findAll()

    return sumOf {
        exchangeRatesLogic.amountBaseCurrency(
            transaction = it,
            baseCurrency = baseCurrency,
            accounts = accounts.map { it.toLegacyDomain() }
        )
    }
}

@Deprecated("Use FP style, look into `domain.fp` package")
suspend fun Iterable<PlannedPaymentRule>.sumByDoublePlannedInBaseCurrency(
    exchangeRatesLogic: ExchangeRatesLogic,
    settingsDao: SettingsDao,
    accountDao: AccountDao,
): Double {
    val baseCurrency = settingsDao.findFirst().currency
    val accounts = accountDao.findAll()

    return sumOf {
        exchangeRatesLogic.amountBaseCurrency(
            plannedPayment = it,
            baseCurrency = baseCurrency,
            accounts = accounts.map { it.toLegacyDomain() }
        )
    }
}
