package com.ivy.domain.money

import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** Everything that the rules in MoneyRules.kt and [TransactionFilter] need besides the transactions. */
class MoneyContext(
    val today: LocalDate,
    val base: AssetCode,
    val decimals: Int,
    val knownCategories: Set<UUID>,
    val dayOf: (Instant) -> LocalDate,
    /** Null without a rate. */
    val toBase: (PositiveValue) -> BigDecimal?,
)

/** The rates are read once, so all amounts of one screen are converted alike. */
class MoneyContextUseCase @Inject constructor(
    private val currencyRepository: CurrencyRepository,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val categoryRepository: CategoryRepository,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    suspend operator fun invoke(): MoneyContext {
        val base = currencyRepository.getBaseCurrency()
        // What one of the base currency is in the other one
        val rates = exchangeRatesRepository.findAll().first()
            .filter { it.baseCurrency == base }
            .associate { it.currency to it.rate.value.toBigDecimal() }
        return MoneyContext(
            today = timeProvider.localDateNow(),
            base = base,
            decimals = currencyDecimals(base.code),
            knownCategories = categoryRepository.findAll().map { it.id.value }.toSet(),
            dayOf = { with(timeConverter) { it.toLocalDate() } },
            toBase = { value ->
                val amount = value.amount.value.toBigDecimal()
                if (value.asset == base) {
                    amount
                } else {
                    rates[value.asset]?.let { amount.divide(it, MathContext.DECIMAL64) }
                }
            },
        )
    }
}
