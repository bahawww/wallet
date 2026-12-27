package com.ivy.domain.usecase.account

import com.ivy.base.legacy.SharedPrefs
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.prefs
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal

class AccountOrderTest {
    private val a = account("A", "IDR", orderNum = 0.0)
    private val b = account("B", "IDR", orderNum = 1.0)
    private val c = account("C", "IDR", orderNum = 2.0)
    private val d = account("D", "IDR", orderNum = 3.0)
    private val e = account("E", "IDR", orderNum = 4.0)
    private val all = listOf(a, b, c, d, e)
    private val balances = listOf(10, 50, 0, 50, 20).zip(all) { money, account ->
        account.id to money.toBigDecimal()
    }.toMap<_, BigDecimal>()

    private val preferences = mutableMapOf<String, Any?>()
    private val order = AccountOrder(prefs(preferences))

    @Test
    fun `the most money is in front, and that is remembered`() {
        order.sorted(all, balances, newApp = false) shouldBe listOf(b, d, e, a, c)
        order.sorted(all, null, newApp = false) shouldBe listOf(b, d, e, a, c)
    }

    @Test
    fun `an own order wins, the order by money is still remembered`() {
        preferences[SharedPrefs.ACCOUNTS_OWN_ORDER] = true

        order.sorted(all, balances, newApp = false) shouldBe all

        preferences[SharedPrefs.ACCOUNTS_LAST_ORDER] shouldBe
            listOf(b, d, e, a, c).joinToString(",") { it.id.value.toString() }
    }

    @Test
    fun `a new app shows the newest in front`() {
        order.sorted(all, null, newApp = true) shouldBe all.reversed()
    }

    @Test
    fun `without a last order the accounts stay as they are`() {
        order.sorted(all.reversed(), null, newApp = false) shouldBe all
    }

    @Test
    fun `the wallet keeps the three with the most money`() {
        val wallet = order.wallet(order.sorted(all, balances, newApp = false), balances)

        wallet.shown shouldBe listOf(b, d, e).map { it.id.value }
        wallet.rest shouldBe listOf(a, c).map { it.id.value }
        // While loading: the same cards as the last time
        order.wallet(order.sorted(all, null, newApp = false), null) shouldBe wallet
    }
}
