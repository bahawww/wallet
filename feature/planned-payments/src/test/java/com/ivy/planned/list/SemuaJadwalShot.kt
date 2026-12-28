@file:Suppress("MagicNumber")

package com.ivy.planned.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.benda.KitInsets
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The pictures `semua-jadwal-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class SemuaJadwalShot : KitShot() {
    /** `y=9999` of the pictures. */
    private val end = 9999

    private fun schedules(
        picture: String,
        frame: KitFrame,
        data: BillsData = BillsFixture.data(),
        open: KitOpen = KitOpen(),
        height: Int = frame.height,
        askedToDelete: UUID? = null,
    ): Unit = shot(picture = picture, frame = frame, open = open, height = height) {
        // The first measure has to know the bars already, or the scroll of KitShot stops short by their height
        CompositionLocalProvider(LocalKitInsets provides KitInsets(44.dp, 18.dp)) {
            SemuaJadwalUi(AllSchedulesState(data.schedules()), onEvent = {}, askedToDelete = askedToDelete)
        }
    }

    private fun netflixStopped(): BillsData = BillsFixture.data(rules = BillsFixture.stopped("Netflix"))

    @Test
    fun all(): Unit = schedules("semua-jadwal", KitFrame.L, height = 1500)

    @Test
    fun allSmaller(@TestParameter("D", "K") frame: KitFrame): Unit = schedules("semua-jadwal", frame)

    @Test
    fun stopped(): Unit =
        schedules("semua-jadwal-stop", KitFrame.L, netflixStopped(), KitOpen(scroll = end))

    @Test
    fun empty(): Unit = schedules(
        "semua-jadwal-kosong",
        KitFrame.L,
        BillsFixture.data(rules = emptyList(), transactions = emptyList()),
    )

    @Test
    fun held(@TestParameter("L", "D") frame: KitFrame): Unit = schedules(
        "semua-jadwal-tahan",
        frame,
        netflixStopped(),
        KitOpen(scroll = end, held = "Netflix"),
    )

    @Test
    fun delete() {
        val data = netflixStopped()
        val netflix = data.schedules().stopped.single().bill.ruleId
        schedules("semua-jadwal-hapus", KitFrame.L, data, KitOpen(scroll = end), askedToDelete = netflix)
    }
}
