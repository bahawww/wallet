@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.komponen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.TxRow
import com.ivy.ui.kit.component.txDays
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxPlace
import com.ivy.ui.kit.model.TxUi
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The pictures `kom-*` of 03: every component of kit/component, compared as a whole. */
@RunWith(TestParameterInjector::class)
class KomponenShot : KitShot() {
    @Test
    fun dasar(@TestParameter("L", "D") frame: KitFrame): Unit =
        shot("kom-dasar", frame, height = 1120) { Dasar() }

    @Test
    fun dasarBesar(): Unit =
        shot("kom-dasar-besar", KitFrame.L, width = 360, height = 1250, fontScale = 1.3f) { Dasar() }

    @Test
    fun transaksi(@TestParameter("L", "D") frame: KitFrame): Unit =
        shot("kom-transaksi", frame, height = 1010) { Transaksi() }

    @Test
    fun transaksiBesar(): Unit =
        shot("kom-transaksi-besar", KitFrame.L, width = 360, height = 1300, fontScale = 1.3f) { Transaksi() }

    @Test
    fun transaksiHuruf160(): Unit =
        shot("kom-transaksi-huruf160", KitFrame.L, width = 360, height = 1700, fontScale = 1.6f) { Transaksi() }
}

@Composable
private fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    KitPage(bar = { KitBar(title, onBack = {}) }) {
        item { Column(content = content) }
    }
}

@Composable
private fun Dasar(): Unit = Page("Komponen") {
    Segmented(listOf("Pengeluaran", "Pemasukan", "Transfer"), selected = 0, onSelect = {})
    BigNumber(-123_456_789_012.0, "Total saldo", place = BigPlace.UnderSegment)
    BigNumber(12_450_000.0, "Total saldo", onClick = {})
    Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KitButton("Simpan", onClick = {})
        KitButton("Batal", onClick = {}, kind = KitButtonKind.Alt)
        KitButton("Pakai", onClick = {}, enabled = false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KitPill("Bayar", onClick = {})
        KitPill("Makan", onClick = {}, endIcon = R.drawable.kit_x)
    }
    KitRow(
        title = "BCA",
        tile = { KitTile(TileUi.Account(kitCardColor("BCA", 0), R.drawable.kit_cat_bank)) },
        value = "8.465.500",
        opens = KitOpens.Page,
        onClick = {},
    )
    KitRow(
        title = "Langganan",
        tile = { PlainTile(R.drawable.kit_calendar) },
        subtitle = "3 minggu ini",
        opens = KitOpens.Page,
        onClick = {},
    )
    // The picture draws them on rows of 62
    SwitchRow("Hide saldo", checked = true, onChange = {}, minHeight = KitSize.Row)
    SwitchRow("App lock", checked = false, onChange = {}, minHeight = KitSize.Row)
    DetailRow("Akun", "BCA")
    DetailRow("Catatan", value = null)
    DetailRow("Catatan", "Makan siang bareng anak kantor di dekat stasiun, dibayarin dulu")
}

@Composable
private fun Transaksi() {
    val today = listOf(
        tx(1, "Warung Bu Sri", "Makan", R.drawable.kit_cat_makan, 28_000.0, "GoPay"),
        tx(2, "Gaji", "Gaji", R.drawable.kit_cat_gaji, 10_000_000.0, "BCA", type = TransactionType.INCOME),
        transfer(3, "Isi saldo", 500_000.0, "BCA", "GoPay"),
        transfer(5, "Kirim ke Wise", 835_000.0, "BCA", "Wise").copy(toAmount = 50.0, toCurrency = "USD"),
        tx(6, "Google One", "Tagihan", R.drawable.kit_cat_tagihan, 2.99, "Wise").copy(currency = "USD"),
        tx(7, null, "Makan", R.drawable.kit_cat_makan, 15_000.0, "Tunai"),
        tx(8, null, null, R.drawable.kit_cat_question, 20_000.0, "Tunai"),
        tx(
            9,
            "Belanja bulanan sama ibu di Superindo Pondok Indah",
            "Belanja",
            R.drawable.kit_cat_belanja,
            1_234_567_890.0,
            "BCA",
        ),
    )
    val bca = TxPlace.Account(id("BCA"))
    KitPage(bar = { KitBar("TxRow", onBack = {}) }) {
        txDays(listOf(DayUi(KitFixture.Today, -45_500.0, today)), onClick = {}, actions = { emptyList() })
        item { DayHeader("Di halaman akun") }
        item { TxRow(transfer(3, "Isi saldo", 500_000.0, "BCA", "GoPay"), onClick = {}, place = bca) }
        item { TxRow(transfer(4, "Isi saldo", 500_000.0, "GoPay", "BCA"), onClick = {}, place = bca) }
    }
}

private fun id(account: String): UUID = UUID.nameUUIDFromBytes(account.toByteArray())

private fun tx(
    number: Long,
    title: String?,
    category: String?,
    icon: Int,
    amount: Double,
    account: String,
    type: TransactionType = TransactionType.EXPENSE,
): TxUi = TxUi(
    id = UUID(0, number),
    type = type,
    title = title,
    category = category,
    tile = TileUi.Icon(icon),
    date = KitFixture.Today,
    amount = amount,
    currency = "IDR",
    accountId = id(account),
    account = account,
)

private fun transfer(number: Long, title: String, amount: Double, from: String, to: String): TxUi =
    tx(number, title, null, R.drawable.kit_cat_transfer, amount, from, TransactionType.TRANSFER)
        .copy(toAccountId = id(to), toAccount = to)
