@file:Suppress("MagicNumber", "TooManyFunctions")

package com.ivy.ui.testing.kit.isian

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.DeleteTxPopup
import com.ivy.ui.R
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.input.BillActions
import com.ivy.ui.kit.input.BillSheet
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.QuickNames
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.scheduleRows
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

private val Actions = BillActions(onOpen = {}, onPay = {}, onSkip = {}, onSkipAll = {})
private val Next = listOf("ChatGPT", "Canva", "Gym", "Freelance")

/** Rows of 04b, the bill, the keypad of a form (04) and the popup of a transaction: only those parts are compared. */
@RunWith(TestParameterInjector::class)
class JadwalShot : KitShot() {
    @Test
    fun akun(@TestParameter("L", "D") frame: KitFrame): Unit = shot("jadwal-akun", frame) {
        Rows(next = Next.map(::bill), isFolded = false)
    }

    @Test
    fun lipat(): Unit = shot("jadwal-lipat", KitFrame.L) { Rows(next = Next.map(::bill), isFolded = true) }

    @Test
    fun telatAkun(): Unit = shot("jadwal-telat-akun", KitFrame.L) { Rows(late = listOf(bill("Iuran RT"))) }

    @Test
    fun bayar(): Unit = shot("lembar-bayar", KitFrame.L) { Bayar(bill("YouTube"), onOpen = null) }

    @Test
    fun bayarTelat(): Unit = shot("lembar-bayar-telat", KitFrame.D) { Bayar(bill("Iuran RT"), onOpen = {}) }

    @Test
    fun jumlahKurang(): Unit = shot("kurang-jumlah", KitFrame.L) {
        Form(isUp = true, amount = 0.0) {
            Spacer(Modifier.height(152.dp))
            BigNumber(
                0.0,
                "Isi jumlah dulu",
                place = BigPlace.Form,
                typed = "",
                hasCursor = false,
                isStrong = true,
            )
        }
    }

    @Test
    fun namaKurang(): Unit = shot("kurang-nama", KitFrame.L) {
        Form(isUp = false, amount = 55_000.0) {
            Spacer(Modifier.height(282.5.dp))
            NameRow("", {}, "Nama", { PlainTile(R.drawable.kit_edit) }, isMissing = true)
            Spacer(Modifier.height(4.dp))
            QuickNames(listOf("Token listrik", "Pulsa", "Kos", "BPJS", "WiFi"), {})
        }
    }

    @Test
    fun papanNaik(): Unit = shot("papan-naik", KitFrame.L) { Form(isUp = true, amount = 28_000.0) {} }

    @Test
    fun papanTurun(): Unit = shot("papan-turun", KitFrame.L) { Form(isUp = false, amount = 28_000.0) {} }

    @Test
    fun hapus(@TestParameter("L", "D") frame: KitFrame): Unit = shot("tnhapus", frame) {
        DeleteTxPopup(
            tx = TxUi(
                id = UUID(0, 1),
                type = TransactionType.EXPENSE,
                title = "Warung Bu Sri",
                category = "Makan",
                tile = TileUi.Icon(R.drawable.kit_cat_makan),
                date = KitFixture.Today,
                amount = 28_000.0,
                currency = KitFixture.Currency,
                accountId = accountId("gopay"),
                account = "GoPay",
            ),
            fee = null,
            onConfirm = {},
            onDismiss = {},
        )
    }

    /** The rows start where the picture has them. */
    @Composable
    private fun Rows(late: List<BillUi> = emptyList(), next: List<BillUi> = emptyList(), isFolded: Boolean? = null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = KitSize.Side)) {
            item { Spacer(Modifier.height(492.5.dp)) }
            scheduleRows(late, next, Actions, isFolded = isFolded, hasAccount = false)
        }
    }

    @Composable
    private fun Bayar(bill: BillUi, onOpen: (() -> Unit)?): Unit = BillSheet(
        bill = bill,
        date = KitFixture.Now,
        note = null,
        onAmount = {},
        onDate = {},
        onAccount = {},
        onNote = {},
        onPay = {},
        onSkip = {},
        onDismiss = {},
        onOpen = onOpen,
    )

    @Composable
    private fun Form(isUp: Boolean, amount: Double, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = KitSize.Side)) { content() }
            KeypadPanel(
                entry = entry(amount),
                state = rememberKeypadState(isUp),
                button = "Simpan",
                onSave = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
