package com.ivy.accounts

import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.testing.kit.FxExtraAccount
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFixtureStates
import kotlinx.collections.immutable.toImmutableList

/** The accounts of the pictures. */
internal object AccountsShotFixture {
    /** One dollar in rupiah. */
    const val Dollar = 16_700.0

    private fun account(id: String): AccountUi =
        KitFixture.Accounts.first { it.id == id }.let {
            AccountUi(
                id = KitFixtureDomain.accountId(it.id),
                name = it.name,
                currency = "IDR",
                color = it.color.toInt(),
                icon = it.icon,
                balance = it.balance.toDouble(),
                converted = null,
                isInTotal = true,
            )
        }

    private fun extra(fx: FxExtraAccount): AccountUi = AccountUi(
        id = KitFixtureDomain.accountId(fx.name),
        name = fx.name,
        currency = fx.currency,
        color = fx.color.toInt(),
        icon = fx.icon,
        balance = fx.balance,
        converted = if (fx.currency == "IDR") null else fx.balance * Dollar,
        isInTotal = true,
    )

    val bca = account("bca")
    val darurat = account("darurat")
    val gopay = account("gopay")
    val tunai = account("tunai")
    val dollars = extra(KitFixtureStates.Dollars)
    val card = extra(KitFixtureStates.CreditCard)
    val ovo = extra(KitFixtureStates.Ovo)
    val secondBca = extra(KitFixtureStates.SecondBca)

    /** From front to back. */
    val usual = listOf(bca, darurat, gopay, tunai)

    fun state(
        accounts: List<AccountUi> = usual,
        total: Double = 12_450_000.0,
        monthEnd: Double = 12_650_000.0,
        reserve: Double = 1_000_000.0,
    ): AccountsState = AccountsState(
        isLoading = false,
        baseCurrency = "IDR",
        accounts = accounts.toImmutableList(),
        isNewApp = false,
        toFill = null,
        total = total,
        spent = null,
        monthEnd = monthEnd,
        dueOut = 550_000.0,
        reserve = reserve,
        isOwnOrder = false,
        isCompact = false,
        failed = null,
    )
}
