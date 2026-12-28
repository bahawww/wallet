package com.ivy.accounts

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `akun-edit-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class AccountEditShot : KitShot() {

    private fun stored(id: String): StoredAccount =
        KitFixture.Accounts.first { it.id == id }.let {
            StoredAccount(
                id = KitFixtureDomain.accountId(it.id),
                name = it.name,
                color = it.color.toInt(),
                icon = it.icon,
                currency = "IDR",
                balance = it.balance.toDouble(),
                isInTotal = true,
                savedType = null,
            )
        }

    private fun state(stored: StoredAccount?): EditAccountState = EditAccountState(
        isLoading = false,
        stored = stored,
        others = KitFixture.Accounts
            .filter { KitFixtureDomain.accountId(it.id) != stored?.id }
            .map { it.name to it.color.toInt() }
            .toImmutableList(),
        baseCurrency = "IDR",
        rates = persistentMapOf("USD" to 1 / AccountsShotFixture.Dollar),
        losses = Losses(transactions = 352, subscriptions = 11, goals = 0, templates = 0),
        isWaiting = false,
        done = null,
        failed = null,
    )

    private fun edit(
        picture: String,
        frame: KitFrame,
        stored: StoredAccount? = stored("bca"),
        popup: EditPopup = EditPopup.None,
        seed: AccountForm? = null,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = KitFloating(KitDock.None, tab = null),
    ) {
        EditAccountPage(
            state = state(stored),
            isNew = stored == null,
            onEvent = {},
            onBack = {},
            opened = popup,
            seed = seed,
        )
    }

    private val blank = formOf(stored = null, baseCurrency = "IDR")

    @Test
    fun akunEdit(@TestParameter("L", "D", "K") frame: KitFrame): Unit = edit("akun-edit", frame)

    @Test
    fun ownColor(): Unit = edit("akun-edit-warna", KitFrame.L, stored("darurat"))

    @Test
    fun new(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        edit("akun-edit-baru", frame, stored = null)

    @Test
    fun newOvo(): Unit =
        edit("akun-edit-baru-ovo", KitFrame.L, stored = null, seed = blank.named("OVO"))

    @Test
    fun dollars(): Unit = edit(
        "akun-edit-usd",
        KitFrame.L,
        stored = null,
        seed = blank.named("Jenius USD").copy(currency = "USD", balance = 1_200.5),
    )

    @Test
    fun creditCard(): Unit = edit(
        "akun-edit-kredit",
        KitFrame.D,
        stored = null,
        seed = blank.named("Kartu kredit").copy(
            picked = 7,
            pickedType = AccountType.Credit,
            balance = -850_000.0,
        ),
    )

    @Test
    fun types(): Unit = edit("akun-edit-tipe", KitFrame.L, popup = EditPopup.Type)

    @Test
    fun delete(@TestParameter("L", "D") frame: KitFrame): Unit =
        edit("akun-edit-hapus", frame, popup = EditPopup.Delete)
}
