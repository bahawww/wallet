@file:Suppress("MagicNumber")

package com.ivy.planned.edit

import androidx.compose.runtime.remember
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `langganan-baru-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LanggananBaruShot : KitShot() {
    private fun new(
        picture: String,
        frame: KitFrame = KitFrame.L,
        state: EditPlannedScreenState = PlannedFixture.form("Apple Music", 55_000.0),
        isKeypadUp: Boolean = true,
        missing: String? = null,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture = picture, frame = frame, open = open) {
        NavigationRoot(navigation = remember { Navigation() }) {
            AfterInsets {
                NewPlanned(
                    screen = EditPlannedScreen(plannedPaymentRuleId = null, type = state.type),
                    state = state,
                    onEvent = {},
                    form = rememberNewPlannedForm(isKeypadUp, missing)
                )
            }
        }
    }

    @Test
    fun filled(@TestParameter("L", "D", "K") frame: KitFrame): Unit = new("langganan-baru", frame)

    @Test
    fun empty(): Unit = new("langganan-baru-kosong", state = PlannedFixture.form("", 0.0))

    @Test
    fun bottom(): Unit =
        new("langganan-baru-bawah", isKeypadUp = false, open = KitOpen(scroll = 191))

    @Test
    fun dollars() {
        val refs = PlannedFixture.refs(accounts = KitFixtureDomain.accounts() + PlannedFixture.dollars)
        val state = PlannedFixture.form(
            name = "iCloud",
            amount = 2.99,
            account = PlannedFixture.dollars.id.value,
            refs = refs
        )
        new("langganan-baru-usd", state = state)
    }

    @Test
    fun income() {
        val state = PlannedFixture.form("Gaji", 10_000_000.0).copy(type = TransactionType.INCOME)
        val gaji = PlannedFixture.form("Gaji", 10_000_000.0, category = "gaji").category
        new("langganan-baru-masuk", state = state.copy(category = gaji))
    }

    @Test
    fun nameMissing(): Unit = new(
        "langganan-baru-kurang",
        state = PlannedFixture.form("", 55_000.0),
        isKeypadUp = false,
        missing = MissingName
    )

    @Test
    fun noAccount() {
        val refs = PlannedFixture.refs(accounts = emptyList())
        new(
            "langganan-baru-tanpaakun",
            state = PlannedFixture.form("Kos", 1_500_000.0, refs = refs),
            isKeypadUp = false,
            missing = MissingAccount
        )
    }
}
