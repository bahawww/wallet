package com.ivy.disclaimer

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.navigation.AfterAgree
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class SetujuShot : KitShot() {
    private val state = DisclaimerViewState(DisclaimerViewModel.LegalCheckboxes, failures = 0)

    private fun agree(picture: String, frame: KitFrame, next: AfterAgree): Unit =
        shot(picture, frame) { DisclaimerScreenUi(state, next, onEvent = {}, onBack = {}) }

    @Test
    fun setuju(@TestParameter("L", "D", "K") frame: KitFrame): Unit = agree("setuju", frame, AfterAgree.Start)

    @Test
    fun viewOnly(): Unit = agree("setuju-lihat", KitFrame.L, AfterAgree.ViewOnly)
}
