package com.ivy.ui.testing.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.frame.KitTab
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.util.Locale

/** Run this one first. While it fails, no picture can be compared. */
@RunWith(TestParameterInjector::class)
class KitShotTest(@param:TestParameter private val frame: KitFrame) : KitShot() {
    @Test
    fun phone() {
        var found = ""
        shot("uji", frame) {
            val density = LocalDensity.current
            val top = WindowInsets.statusBars.getTop(density)
            val bottom = WindowInsets.navigationBars.getBottom(density)
            val phone = LocalConfiguration.current
            SideEffect {
                found = "$top $bottom ${density.density} ${density.fontScale} " +
                    "${phone.screenWidthDp}x${phone.screenHeightDp} ${phone.locales[0].toLanguageTag()}"
            }
            Box(Modifier.fillMaxSize())
        }
        found shouldBe "66 27 1.5 ${frame.fontScale} ${frame.width}x${frame.height} id"
        ZoneId.systemDefault() shouldBe KitFixture.Zone
        Locale.getDefault().toLanguageTag() shouldBe "id-ID"
        KitFixture.balanceAt(KitFixture.Today) shouldBe KitFixture.Total
    }

    /** What a page composes with [KitLayer] must stand above it in the same picture: all sheets, popups and menus need that. */
    @Test
    fun layer() {
        var isDrawn = false
        shot("uji-lapisan", frame, floatingOn(KitTab.Home)) {
            Box(Modifier.fillMaxSize())
            KitLayer(KitLayerKind.Popup, onDismiss = {}) {
                Box(Modifier.fillMaxSize().drawBehind { isDrawn = true })
            }
        }
        isDrawn shouldBe true
    }
}
