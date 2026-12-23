package com.ivy.data.remote.impl

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.catch
import arrow.core.right
import com.ivy.data.remote.RemoteExchangeRatesDataSource
import com.ivy.data.remote.responses.ExchangeRatesResponse
import com.ivy.data.remote.responses.FrankfurterRate
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import java.util.Currency
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class RemoteExchangeRatesDataSourceImpl @Inject constructor(
    private val ktorClient: dagger.Lazy<HttpClient>,
) : RemoteExchangeRatesDataSource {
    private val urls = listOf(
        "https://currency-api.pages.dev/v1/currencies/eur.json",
        "https://currency-api.pages.dev/v1/currencies/eur.min.json",
        "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/eur.min.json",
        "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/eur.json",
    )

    override suspend fun fetchEurExchangeRates(): Either<String, ExchangeRatesResponse> = coroutineScope {
        val centralBanks = async { fetchCentralBankRates() }
        mergeRates(centralBanks = centralBanks.await(), market = fetchMarketRates())
    }

    private suspend fun fetchCentralBankRates(): Either<String, List<FrankfurterRate>> = catch({
        Either.Right(ktorClient.get().get(FrankfurterUrl).body<List<FrankfurterRate>>())
    }) { e ->
        Either.Left(e.message ?: "Error fetching central bank rates")
    }

    private suspend fun fetchMarketRates(): Either<String, ExchangeRatesResponse> {
        var latestResult: Either<String, ExchangeRatesResponse> = "Impossible".left()
        for (url in urls) {
            latestResult = fetchEurExchangeRates(url)
            if (latestResult.isRight()) {
                return latestResult
            }
        }
        return latestResult
    }

    private suspend fun fetchEurExchangeRates(
        url: String
    ): Either<String, ExchangeRatesResponse> = catch({
        Either.Right(ktorClient.get().get(url).body<ExchangeRatesResponse>())
    }) { e ->
        Either.Left(e.message ?: "Error fetching exchange rates")
    }

    private companion object {
        /** Free and without a key: https://frankfurter.dev */
        const val FrankfurterUrl = "https://api.frankfurter.dev/v2/rates?base=EUR"
    }
}

/**
 * The rates of the central banks are the more exact ones for money. The [market] has the crypto
 * and what the banks don't quote. Each one is enough when the other can't be reached.
 */
internal fun mergeRates(
    centralBanks: Either<String, List<FrankfurterRate>>,
    market: Either<String, ExchangeRatesResponse>,
): Either<String, ExchangeRatesResponse> {
    val quotes = centralBanks.getOrNull().orEmpty()
    val bankRates = quotes.associate { it.quote.lowercase(Locale.ROOT) to it.rate }
    val marketResponse = market.getOrNull()
    return when {
        quotes.isEmpty() -> market
        marketResponse == null ->
            ExchangeRatesResponse(date = quotes.maxOf { it.date }, rates = bankRates).right()

        else -> {
            val money = Currency.getAvailableCurrencies()
                .map { it.currencyCode.lowercase(Locale.ROOT) }
                .toSet()
            marketResponse
                .copy(rates = marketResponse.rates + bankRates.filterKeys { it in money })
                .right()
        }
    }
}
