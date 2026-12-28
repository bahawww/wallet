package com.ivy.features

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.toImmutableMap
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `fitur-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class FeaturesShot : KitShot() {

    private val on = setOf(
        FeatureSwitch.NameSuggestions,
        FeatureSwitch.PhoneKeypad,
        FeatureSwitch.CountTransfers,
    )
    private val state = FeaturesUiState(FeatureSwitch.entries.associateWith { it in on }.toImmutableMap())

    @Test
    fun features(@TestParameter("L", "D", "K") frame: KitFrame): Unit = shot("fitur", frame) {
        FeaturesUi(state, onEvent = {}, onBack = {})
    }
}
