package com.ivy.attributions

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `lisensi-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LicensesShot : KitShot() {

    private val items = AttributionsProvider().provideAttributions()

    @Test
    fun licenses(@TestParameter("L", "D", "K") frame: KitFrame): Unit = shot("lisensi", frame) {
        AttributionsUi(items, onBack = {}, onOpen = {})
    }

    @Test
    fun full(): Unit = shot("lisensi-penuh", KitFrame.L, height = 2100) {
        AttributionsUi(items, onBack = {}, onOpen = {})
    }

    @Test
    fun `there are as many rows as in the table of the spec`() {
        items.filterIsInstance<AttributionItem.Attribution>().size shouldBe 26
    }
}
