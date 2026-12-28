@file:Suppress("MagicNumber")

package com.ivy.planned.edit

import androidx.compose.runtime.remember
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `satu-langganan-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class SatuLanggananShot : KitShot() {
    /** `y=9999` of the picture: the end of the page. */
    private val bottomScroll = 2000

    private fun sub(
        picture: String,
        frame: KitFrame = KitFrame.L,
        state: EditPlannedScreenState = PlannedFixture.state(PlannedFixture.rule("YouTube")),
        sheet: SubSheet? = null,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture = picture, frame = frame, open = open) {
        NavigationRoot(navigation = remember { Navigation() }) {
            AfterInsets {
                Subscription(
                    screen = EditPlannedScreen(plannedPaymentRuleId = null, type = state.type),
                    state = state,
                    isListBelow = true,
                    onEvent = {},
                    initialSheet = sheet
                )
            }
        }
    }

    @Test
    fun youtube(@TestParameter("L", "D", "K") frame: KitFrame): Unit = sub("satu-langganan", frame)

    @Test
    fun bottom(): Unit = sub("satu-langganan-bawah", open = KitOpen(scroll = bottomScroll))

    @Test
    fun late(): Unit = sub("satu-langganan-telat", state = PlannedFixture.state(PlannedFixture.rule("Iuran RT")))

    @Test
    fun stopped() {
        val rule = PlannedFixture.rule("YouTube").copy(isDeleted = true)
        val rules = KitFixtureDomain.rules().map { if (it.id == rule.id) rule else it }
        val refs = PlannedFixture.refs(transactions = PlannedFixture.history(), rules = rules)
        sub("satu-langganan-stop", state = PlannedFixture.state(rule, refs))
    }

    @Test
    fun dollars() {
        val refs = PlannedFixture.refs(
            accounts = KitFixtureDomain.accounts() + PlannedFixture.dollars,
            rules = KitFixtureDomain.rules() + PlannedFixture.icloud
        )
        sub("satu-langganan-usd", state = PlannedFixture.state(PlannedFixture.icloud, refs))
    }

    @Test
    fun income(): Unit =
        sub("satu-langganan-masuk", state = PlannedFixture.state(PlannedFixture.rule("Gaji")))

    @Test
    fun filled() {
        val rule = PlannedFixture.rule("YouTube").copy(description = "Paket keluarga")
        val state = PlannedFixture.state(rule, tags = setOf(PlannedFixture.tag("Bulanan")))
        sub("satu-langganan-isi", state = state)
    }

    @Test
    fun askStop(@TestParameter("L", "D") frame: KitFrame): Unit =
        sub("satu-langganan-stoptanya", frame, sheet = SubSheet.StopAsk)

    @Test
    fun askSkip(): Unit = sub(
        "satu-langganan-skip",
        state = PlannedFixture.state(PlannedFixture.rule("Iuran RT")),
        sheet = SubSheet.SkipAsk
    )
}
