@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.kerangka

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountCard
import com.ivy.ui.kit.benda.CardKind
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.TxRow
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldConfirm
import com.ivy.ui.kit.frame.KitAdd
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitEmpty
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.frame.WaitSheet
import com.ivy.ui.kit.frame.txActions
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.benda.face
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The pictures of 02-kerangka. Those of a popup, a menu or a toast are compared inside their box only. */
@RunWith(TestParameterInjector::class)
class KerangkaShot : KitShot() {
    private val home = floatingOn(KitTab.Home)

    @Test
    fun menu(@TestParameter("L", "D") frame: KitFrame): Unit =
        shot("menu", frame, floating = home, open = KitOpen(isMenu = true)) { Empty() }

    @Test
    fun usap(): Unit = shot("l-usap", KitFrame.L, floating = home, open = KitOpen(swipe = KitAdd.Expense)) { Empty() }

    @Test
    fun usapGelap(): Unit =
        shot("l-usap-gelap", KitFrame.D, floating = home, open = KitOpen(swipe = KitAdd.Expense)) { Empty() }

    @Test
    fun labelIkon(): Unit = shot("label-ikon", KitFrame.L, open = KitOpen(held = "Copy transaksi")) {
        KitPage(
            bar = {
                KitBar("Pengeluaran", onBack = {}) {
                    BarIcon(R.drawable.kit_b_copy, "Copy transaksi", onClick = {})
                    BarIcon(R.drawable.kit_b_trash, "Hapus", onClick = {})
                }
            }
        ) {}
    }

    /** The row of the picture stands so that its card ends where the card of the picture does. */
    @Test
    fun tahan(@TestParameter("L", "D") frame: KitFrame): Unit =
        shot("tahan", frame, floating = home, open = KitOpen(held = "Gojek")) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(738.5.dp))
                TxRow(gojek(), onClick = {}, actions = txActions({}, {}, {}, {}))
            }
        }

    @Test
    fun tanyaHapus(@TestParameter("L", "D") frame: KitFrame): Unit = shot("tnhapus", frame) {
        ConfirmPopup(
            title = "Hapus Warung Bu Sri?",
            confirm = "Hapus",
            onConfirm = {},
            onDismiss = {},
            text = "28.000 balik ke GoPay.",
            item = { KitTile(TileUi.Icon(R.drawable.kit_cat_makan), size = 60.dp) },
        )
    }

    @Test
    fun hapusAkun(): Unit = shot("tnakun", KitFrame.L) {
        HoldConfirm(
            title = "Hapus akun BCA?",
            text = "352 transaksi dan 11 langganan ikut hilang, nggak bisa dibalikin.",
            spoken = "Hapus akun BCA, nggak bisa dibalikin",
            onConfirm = {},
            onDismiss = {},
            item = {
                val metrics = rememberCardMetrics(412.dp, 892.dp)
                AccountCard(face("BCA", null, 0xFF0060AF), metrics, CardKind.Popup, Kit.colors.isDark, Kit.type.font)
            },
        )
    }

    @Test
    fun hapusSemua(): Unit = shot("tnsemua", KitFrame.D) {
        HoldConfirm(
            title = "Hapus semua data?",
            text = "969 transaksi hilang, nggak bisa dibalikin. Belum ada backup.",
            spoken = "Hapus semua data, nggak bisa dibalikin",
            onConfirm = {},
            onDismiss = {},
            filled = .54f,
            item = { KitTile(TileUi.Icon(R.drawable.kit_trash), size = 60.dp) },
        )
    }

    @Test
    fun batal(): Unit = shot(
        "l-batal",
        KitFrame.L,
        floating = home,
        open = KitOpen(toast = KitToast("Udah dihapus", "Batalin")),
    ) { Empty() }

    @Test
    fun galat(): Unit = shot(
        "galat",
        KitFrame.L,
        floating = home,
        open = KitOpen(toast = KitToast("Export gagal", "Coba lagi", isError = true))
    ) { Empty() }

    /** The popup before it gave the thing that the wait shows. */
    @Test
    fun tunggu(): Unit = shot("l-tunggu", KitFrame.L) {
        ConfirmPopup("Pindah?", "Pindah", {}, {}, item = { KitTile(TileUi.Letter("R"), size = 60.dp) })
        WaitSheet("Lagi dihitung", progress = { .6f })
    }

    @Test
    fun akunNaik(): Unit = shot("akun-naik", KitFrame.L, open = KitOpen(held = "GoPay")) { Urutkan() }

    /** No picture of the spec: what the parts look like together, 360 dp with large letters too. */
    @Test
    fun dockBesar(@TestParameter("D", "K") frame: KitFrame): Unit =
        shot("uji-dock", frame, floating = home) { Halaman() }

    @Test
    fun menuBesar(): Unit = shot("uji-menu", KitFrame.K, floating = home, open = KitOpen(isMenu = true)) { Halaman() }

    @Test
    fun usapBesar(): Unit =
        shot("uji-usap", KitFrame.K, floating = home, open = KitOpen(swipe = KitAdd.Transfer)) { Halaman() }

    @Test
    fun gulir(@TestParameter("L", "D") frame: KitFrame): Unit =
        shot("uji-gulir", frame, floating = home, open = KitOpen(scroll = 40)) { Halaman() }

    @Test
    fun lembar(@TestParameter("L", "D", "K") frame: KitFrame): Unit = shot("uji-lembar", frame, floating = home) {
        Halaman()
        KitSheet(
            title = "Akun",
            onDismiss = {},
            action = { SheetLink("Urutkan", onClick = {}) },
            button = { KitButton("Simpan", {}) },
        ) {
            SkeletonRows(3)
        }
    }

    @Test
    fun urutkan(@TestParameter("D", "K") frame: KitFrame): Unit =
        shot("uji-urutkan", frame, open = KitOpen(held = "Tunai")) { Urutkan() }

    @Test
    fun tanyaBesar(): Unit = shot("uji-tanya", KitFrame.K) {
        HoldConfirm(
            title = "Hapus semua data?",
            text = "969 transaksi hilang, nggak bisa dibalikin. Belum ada backup.",
            spoken = "Hapus semua data, nggak bisa dibalikin",
            onConfirm = {},
            onDismiss = {},
            item = { KitTile(TileUi.Icon(R.drawable.kit_trash), size = 60.dp) },
        )
    }

    @Test
    fun tahanBesar(): Unit = shot("uji-tahan", KitFrame.K, floating = home, open = KitOpen(held = "Gojek")) {
        KitPage(bar = { KitBar("Lainnya", onBack = {}) }) {
            items(8) { TxRow(gojek(), onClick = {}) }
            item { TxRow(gojek().copy(title = "Gojek"), onClick = {}, actions = txActions({}, {}, {}, {})) }
        }
    }

    @Test
    fun toastBesar(): Unit = shot(
        "uji-toast",
        KitFrame.K,
        floating = home,
        open = KitOpen(toast = KitToast("Nggak bisa disimpan, memori HP penuh", "Coba lagi", isError = true)),
    ) { Halaman() }

    @Test
    fun kosong(): Unit = shot("uji-kosong", KitFrame.L, floating = home) {
        KitPage(bar = { KitBar("Cari", onBack = {}) }) {
            item { KitEmpty("Nggak ketemu", action = "Hapus filter") {} }
        }
    }

    @Composable
    private fun Empty(): Unit = Box(Modifier.fillMaxSize())

    @Composable
    private fun Halaman(): Unit = KitPage(bar = { KitBar("Lainnya", onBack = {}) }) {
        items(30) { TxRow(gojek(), onClick = {}) }
    }

    @Composable
    private fun Urutkan(): Unit = SortSheet(
        title = "Urutkan",
        groups = listOf(
            SortGroup(
                null,
                listOf(
                    account("Tunai", 0xFFDE8C00, R.drawable.kit_cat_koin),
                    account("GoPay", 0xFF00AED6, R.drawable.kit_cat_dompet),
                    account("Dana darurat", 0xFFDCDDE2, R.drawable.kit_cat_koin),
                    account("BCA", 0xFF0060AF, R.drawable.kit_cat_bank),
                )
            )
        ),
        onMove = { _, _, _ -> },
        onDismiss = {},
    )

    private fun account(name: String, color: Long, icon: Int): OptionUi =
        OptionUi(name, TileUi.Account(kitCardColor(name, color.toInt()), icon))

    private fun gojek(): TxUi = TxUi(
        id = UUID(0, 1),
        type = TransactionType.EXPENSE,
        title = "Gojek",
        category = "Transport",
        tile = TileUi.Icon(R.drawable.kit_cat_transport),
        date = KitFixture.Today,
        amount = 17_500.0,
        currency = "IDR",
        accountId = UUID(0, 2),
        account = "GoPay",
    )
}
