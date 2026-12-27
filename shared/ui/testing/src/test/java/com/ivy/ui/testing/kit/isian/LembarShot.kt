@file:Suppress("MagicNumber", "TooManyFunctions")

package com.ivy.ui.testing.kit.isian

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.legacy.ui.kit.kitCurrencies
import com.ivy.ui.R
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.CurrencySheet
import com.ivy.ui.kit.input.IconSheet
import com.ivy.ui.kit.input.IntervalSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.TagSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** The sheets `lembar-*` of 04, each one on an empty page: only the sheet is compared. */
@RunWith(TestParameterInjector::class)
class LembarShot : KitShot() {
    @Test
    fun angka(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-angka", frame) {
        AmountSheet("Jumlah", entry(28_000.0), onSave = {}, onDismiss = {})
    }

    @Test
    fun angkaUsd(): Unit = shot("lembar-angka-usd", KitFrame.L) {
        val entry = entry(0.0, "USD", allowsMinus = true) {
            type("1200,5")
            flipSign()
        }
        AmountSheet("Saldo", entry, onSave = {}, onDismiss = {}, allowsMinus = true)
    }

    @Test
    fun angkaKurang(): Unit = shot("lembar-angka-kurang", KitFrame.D) {
        AmountSheet("Jumlah", entry(0.0), onSave = {}, onDismiss = {}, isMissing = true)
    }

    @Test
    fun angkaPanjang(): Unit = shot("lembar-angka-panjang", KitFrame.L, width = 360, height = 780, fontScale = 1.3f) {
        AmountSheet("Jumlah terkumpul", entry(123_456_789_012_345.0), onSave = {}, onDismiss = {})
    }

    @Test
    fun kalkulator(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-kalkulator", frame) {
        val entry = entry(28_000.0) {
            calculate(true)
            type("×(3+2")
        }
        AmountSheet("Jumlah", entry, onSave = {}, onDismiss = {})
    }

    @Test
    fun kalkulatorBesar(): Unit = shot(
        "lembar-kalkulator-besar",
        KitFrame.L,
        width = 360,
        height = 780,
        fontScale = 1.3f
    ) {
        val entry = entry(28_000.0) {
            calculate(true)
            type("×(3+2)×1200000")
        }
        AmountSheet("Jumlah", entry, onSave = {}, onDismiss = {})
    }

    @Test
    fun teks(): Unit = shot("lembar-teks", KitFrame.L) {
        TextSheet("Nama", "Warung Bu Sri", onSave = {}, onDismiss = {})
    }

    @Test
    fun teksKurang(): Unit = shot("lembar-teks-kurang", KitFrame.D) {
        TextSheet("Nama", "", onSave = {}, onDismiss = {}, isMissing = true)
    }

    @Test
    fun daftar(): Unit = shot("lembar-daftar", KitFrame.L) {
        IntervalSheet("Jadwal", KitInterval(1, KitUnit.Month), onPick = {}, onDismiss = {})
    }

    @Test
    fun roda(): Unit = shot("lembar-roda", KitFrame.L) {
        IntervalSheet("Jadwal", null, onPick = {}, onDismiss = {}, isWheel = true)
    }

    @Test
    fun kategori(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-kategori", frame) { Kategori() }

    @Test
    fun kategoriBesar(): Unit = shot("lembar-kategori-besar", KitFrame.L, width = 360, height = 780, fontScale = 1.3f) {
        Kategori()
    }

    @Test
    fun akun(): Unit = shot("lembar-akun", KitFrame.L) {
        AccountSheet(Accounts, KitChoice.One(accountId("bca")) {}, onDismiss = {}, onNew = {})
    }

    @Test
    fun akunBanyak(): Unit = shot("lembar-akun-banyak", KitFrame.D) {
        val chosen = setOf(accountId("bca"), accountId("tunai"))
        AccountSheet(Accounts, KitChoice.Many(chosen) {}, onDismiss = {}, onNew = {})
    }

    @Test
    fun tag(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-tag", frame) { Tag(isEditing = false) }

    @Test
    fun tagEdit(): Unit = shot("lembar-tag-edit", KitFrame.L) { Tag(isEditing = true) }

    @Test
    fun ikonCariTetap(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-ikon-cari-tetap", frame) {
        IconSheet("kit_cat_bed", onPick = {}, onDismiss = {})
    }

    @Test
    fun ikonHasil(): Unit = shot("lembar-ikon-hasil", KitFrame.L) {
        IconSheet("kit_cat_bed", onPick = {}, onDismiss = {}, query = "mobil")
    }

    @Test
    fun ikonKosong(): Unit = shot("lembar-ikon-kosong", KitFrame.L) {
        IconSheet("kit_cat_bed", onPick = {}, onDismiss = {}, query = "zzz")
    }

    @Test
    fun mataUang(): Unit = shot("lembar-mata-uang", KitFrame.L) {
        // The list of the picture has no historic codes (ADP, AFA), the list of this machine does
        val current = kitCurrencies("IDR").filterNot { it.code == "ADP" || it.code == "AFA" }
        CurrencySheet(current, "IDR", onPick = {}, onDismiss = {})
    }

    @Test
    fun mataUangCari(): Unit = shot("lembar-mata-uang-cari", KitFrame.D) {
        CurrencySheet(kitCurrencies("IDR"), "IDR", onPick = {}, onDismiss = {}, query = "dolar")
    }

    @Composable
    private fun Kategori(): Unit = CategorySheet(
        categories = Categories,
        choice = KitChoice.One(categoryId("makan")) {},
        onDismiss = {},
        title = stringResource(R.string.k3_common_category),
        onNew = {},
    )

    @Composable
    private fun Tag(isEditing: Boolean): Unit = TagSheet(
        tags = Tags,
        selected = setOf(tagId("Kerja")),
        onSave = { _, _ -> },
        onCreate = {},
        onRename = { _, _ -> },
        onDelete = {},
        onDismiss = {},
        isEditing = isEditing,
    )
}
