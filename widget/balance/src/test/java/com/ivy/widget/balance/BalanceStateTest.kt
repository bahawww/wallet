package com.ivy.widget.balance

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.Locale
import java.util.UUID

class BalanceStateTest {
    private val indonesia = Locale.forLanguageTag("id-ID")

    @Test
    fun `a billion and more is written short`() {
        widgetMoney(1_250_000_000.0, "IDR", indonesia) shouldBe "1,25 M"
        widgetMoney(2_500_000_000_000.0, "IDR", indonesia) shouldBe "2,5 T"
        widgetMoney(999_999_999.0, "IDR", indonesia) shouldBe "999.999.999"
        widgetMoney(-123_456_789.0, "IDR", indonesia) shouldBe "\u2212123.456.789"
    }

    @Test
    fun `the cards are those of the first four accounts of the total, back to front`() {
        val accounts = listOf("BCA", "GoPay", "Mandiri", "BNI", "OVO", "DANA").map(::account)
        val excluded = accounts[1].copy(includeInBalance = false)
        val noRate = accounts[2]
        val sorted = accounts.map { if (it.id == excluded.id) excluded else it }
        val balances = sorted.map { it.id }.toSet() - noRate.id

        val cards = cardColors(sorted, balances)

        cards shouldBe listOf(5, 4, 3, 0).map { cardColors(listOf(accounts[it]), balances).single() }
        cardsText(listOf(0xFF0060AF.toInt(), 0xFF00AED6.toInt())) shouldBe "0060AF,00AED6"
    }

    @Test
    fun `a widget of 2_0 that was updated keeps its numbers`() {
        val old = mutablePreferencesOf(doublePreferencesKey(PrefsKey.BALANCE) to 12.0)

        balanceState(old).isStart shouldBe false
        balanceState(old).balance shouldBe 12.0
    }

    @Test
    fun `before the intro the widget only opens the app`() {
        balanceState(mutablePreferencesOf()).isStart shouldBe true
        val cleared = mutablePreferencesOf(booleanPreferencesKey(PrefsKey.SETUP) to false)
        balanceState(cleared).isStart shouldBe true
    }

    @Test
    fun `the cards are read back with full opacity`() {
        val prefs = mutablePreferencesOf(stringPreferencesKey(PrefsKey.CARDS) to "0060AF,00AED6")

        balanceState(prefs).cards shouldBe listOf(0xFF0060AF.toInt(), 0xFF00AED6.toInt())
    }

    private fun account(name: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(name.first().code * 0x10203),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
