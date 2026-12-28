@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.filter

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.filter.ExportSheet
import com.ivy.ui.kit.filter.FilePopup
import com.ivy.ui.kit.filter.FilterChip
import com.ivy.ui.kit.filter.FilterChips
import com.ivy.ui.kit.model.FileJob
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

private const val Csv = "WalletReport_20261224-1720.csv"

/** `export-*` and the chips, each alone on an empty page. */
@RunWith(TestParameterInjector::class)
class ExportShot : KitShot() {
    @Test
    fun jalan(): Unit = shot("export-jalan", KitFrame.L) { Popup(FileJob.Running(Csv)) }

    @Test
    fun jadi(@TestParameter("L", "D", "K") frame: KitFrame): Unit = shot("export-jadi", frame) {
        Popup(FileJob.Done(Csv))
    }

    @Test
    fun gagal(): Unit = shot("export-gagal", KitFrame.L) {
        Popup(FileJob.Failed(isBackup = false, isFull = true))
    }

    @Test
    fun gagalTempat(): Unit = shot("uji-export-gagal-tempat", KitFrame.L) {
        Popup(FileJob.Failed(isBackup = true, isFull = false))
    }

    @Test
    fun jenis(): Unit = shot("export-jenis", KitFrame.L) { ExportSheet(onPick = {}, onDismiss = {}) }

    @Test
    fun chips(@TestParameter("L", "K") frame: KitFrame): Unit = shot("uji-filter-chips", frame) {
        FilterChips(listOf(FilterChip("Makan", 1), FilterChip("BCA", 2)), onRemove = {})
    }

    @Test
    fun chipsBanyak(): Unit = shot("uji-filter-chips-banyak", KitFrame.L) {
        val chips = listOf("Makan", "Belanja", "Dari 50.000", "Tanpa kantor", "#Kuliah", "Transfer dihitung")
        FilterChips(chips.map { FilterChip(it, it) }, onRemove = {})
    }

    @Composable
    private fun Popup(job: FileJob): Unit = FilePopup(job, onCancel = {}, onShare = {}, onRetry = {})
}
