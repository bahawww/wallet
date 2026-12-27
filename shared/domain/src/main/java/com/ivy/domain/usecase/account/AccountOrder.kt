package com.ivy.domain.usecase.account

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.domain.money.WalletCards
import com.ivy.domain.money.walletCards
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject

/** The order of the accounts everywhere, from front to back. */
class AccountOrder @Inject constructor(
    private val sharedPrefs: SharedPrefs,
) {
    /**
     * [balances] are in the base currency, an account without one counts as empty. Null while they
     * are not calculated: then the order of the last time is used. Give all accounts with [balances],
     * their order is remembered.
     */
    fun sorted(
        accounts: List<Account>,
        balances: Map<AccountId, BigDecimal>?,
        newApp: Boolean,
    ): List<Account> {
        val byMoney = balances?.let { known ->
            accounts.sortedWith(
                compareByDescending<Account> { known[it.id] ?: BigDecimal.ZERO }
                    .thenBy { it.orderNum }
            )
        }
        if (byMoney != null) {
            sharedPrefs.putString(
                SharedPrefs.ACCOUNTS_LAST_ORDER,
                byMoney.joinToString(",") { it.id.value.toString() },
            )
        }
        return when {
            sharedPrefs.getBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, false) ->
                accounts.sortedBy { it.orderNum }

            newApp -> accounts.sortedByDescending { it.orderNum }
            else -> byMoney ?: inLastOrder(accounts)
        }
    }

    /** [sorted] are the accounts of the wallet on Beranda, in the order of [sorted]. */
    fun wallet(sorted: List<Account>, balances: Map<AccountId, BigDecimal>?): WalletCards =
        walletCards(
            sorted = sorted.map { it.id.value },
            balances = balances?.mapKeys { it.key.value },
            last = lastOrder(),
        )

    private fun inLastOrder(accounts: List<Account>): List<Account> {
        val places = lastOrder().withIndex().associate { it.value to it.index }
        return accounts.sortedWith(
            compareBy<Account> { places[it.id.value] ?: places.size }.thenBy { it.orderNum }
        )
    }

    private fun lastOrder(): List<UUID> =
        sharedPrefs.getString(SharedPrefs.ACCOUNTS_LAST_ORDER, "").orEmpty()
            .split(",")
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
}
