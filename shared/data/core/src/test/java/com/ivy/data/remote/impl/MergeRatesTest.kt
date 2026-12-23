package com.ivy.data.remote.impl

import arrow.core.left
import arrow.core.right
import com.ivy.base.di.KotlinxSerializationModule
import com.ivy.data.remote.responses.ExchangeRatesResponse
import com.ivy.data.remote.responses.FrankfurterRate
import io.kotest.matchers.shouldBe
import org.junit.Test

class MergeRatesTest {
    private val banks = KotlinxSerializationModule.provideJson().decodeFromString<List<FrankfurterRate>>(
        """[
            {"date":"2026-12-23","base":"EUR","quote":"EUR","rate":1},
            {"date":"2026-12-23","base":"EUR","quote":"IDR","rate":19716},
            {"date":"2026-12-22","base":"EUR","quote":"ADA","rate":8.2102}
        ]"""
    )
    private val market = ExchangeRatesResponse(
        date = "2026-12-23",
        rates = mapOf("eur" to 1.0, "idr" to 19691.4, "ada" to 8.4953, "btc" to 0.00001)
    )

    @Test
    fun `money has the rate of the central banks, the rest the one of the market`() {
        mergeRates(banks.right(), market.right()).getOrNull()?.rates shouldBe
            mapOf("eur" to 1.0, "idr" to 19716.0, "ada" to 8.4953, "btc" to 0.00001)
    }

    @Test
    fun `one provider is enough`() {
        mergeRates("offline".left(), market.right()) shouldBe market.right()
        mergeRates(emptyList<FrankfurterRate>().right(), market.right()) shouldBe market.right()
        mergeRates(banks.right(), "offline".left()).getOrNull()?.rates shouldBe
            mapOf("eur" to 1.0, "idr" to 19716.0, "ada" to 8.2102)
        mergeRates("offline".left(), "down".left()) shouldBe "down".left()
    }
}
