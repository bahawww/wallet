package com.ivy.settings

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.settings.about.AboutUi
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `tentang-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class AboutShot : KitShot() {

    @Test
    fun about(@TestParameter("L", "D", "K") frame: KitFrame): Unit = shot("tentang", frame) {
        AboutUi(version = "3.0 (216)", onBack = {}, onLicenses = {}, onSource = {})
    }
}
