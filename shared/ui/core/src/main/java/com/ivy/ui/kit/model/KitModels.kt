@file:Suppress("DataClassTypedIDs", "DataClassDefaultValues", "MagicNumber")

package com.ivy.ui.kit.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.KitCardColor
import java.time.LocalDate
import java.util.UUID

/** What a KitTile shows. The mappers in `com.ivy.legacy.ui.kit` choose it, a screen does not. */
@Immutable
sealed interface TileUi {
    /** Category, transfer, goal, budget: tb/on. */
    data class Icon(@DrawableRes val res: Int) : TileUi

    /** Menu, setting, "Tambah ...": sf/on. */
    data class Plain(@DrawableRes val res: Int) : TileUi
    data class Account(val color: KitCardColor, @DrawableRes val res: Int) : TileUi

    /** Subscription: `kitLogoOf(name)`, without a logo [fallback], without both the first letter. */
    data class Service(val name: String, @DrawableRes val fallback: Int? = null) : TileUi

    /** First letter of a person or the symbol of a currency. [isPlain] = sf like [Plain]. */
    data class Letter(val text: String, val isPlain: Boolean = false) : TileUi
}

/** [color] and [icon] as they are saved. [balance] null = the balance is not filled in, [converted] null = no rate. */
@Immutable
data class AccountUi(
    val id: UUID,
    val name: String,
    val currency: String,
    val color: Int,
    val icon: String? = null,
    val balance: Double? = null,
    val converted: Double? = null,
    val isInTotal: Boolean = true,
)

/** [id] null = Tanpa kategori. */
@Immutable
data class CategoryUi(val id: UUID?, val name: String, val icon: String?, val type: TransactionType)

/** [uses] = "Lepas dari 3 transaksi". */
@Immutable
data class TagUi(val id: UUID, val name: String, val uses: Int = 0)

/** Amounts are positive. [title] and [category] null = none, [account] null = deleted. [toAmount] only when it differs. */
@Immutable
data class TxUi(
    val id: UUID,
    val type: TransactionType,
    val title: String?,
    val category: String?,
    val tile: TileUi,
    val date: LocalDate,
    val amount: Double,
    val currency: String,
    val accountId: UUID?,
    val account: String?,
    val toAccountId: UUID? = null,
    val toAccount: String? = null,
    val toAmount: Double? = null,
    val toCurrency: String? = null,
    /** Only while the feature "Label akun berwarna" is on. */
    val accountColor: Color? = null,
)

/** Where a TxRow stands: it does not repeat what the page already says (table in 03). */
@Immutable
sealed interface TxPlace {
    data object Anywhere : TxPlace
    data class Account(val id: UUID) : TxPlace
    data object Category : TxPlace
}

/** One day of a list. [total] null = not shown (fewer than two rows count, or 0). */
@Immutable
data class DayUi(val date: LocalDate, val total: Double?, val rows: List<TxUi>)

/** One due payment. [id] of its transaction (not saved yet: made from rule and date), [ruleId] of its subscription. [every] null = once. */
@Immutable
data class BillUi(
    val id: UUID,
    val ruleId: UUID?,
    val name: String,
    val due: LocalDate,
    val amount: Double,
    val currency: String,
    val category: String? = null,
    @DrawableRes val icon: Int? = null,
    val account: String? = null,
    val every: KitInterval? = KitInterval(
        1,
        KitUnit.Month
    ),
    val isIncome: Boolean = false,
    val converted: Double? = null,
) {
    val tile: TileUi get() = TileUi.Service(name, icon)
}

/** Every 2 weeks. */
@Immutable
data class KitInterval(val n: Int, val unit: KitUnit)

enum class KitUnit { Day, Week, Month, Year }

/** One line of ListSheet, PickSheet and SortSheet. [value] on the right in on2. */
@Immutable
data class OptionUi(
    val title: String,
    val tile: TileUi? = null,
    val subtitle: String? = null,
    val value: String? = null,
    val key: Any = title,
)

/** Group: Populer, one per letter, Kripto, Kode sendiri. [words] = other names for the search. */
@Immutable
data class CurrencyUi(val code: String, val name: String, val group: String, val words: String = "")

/** The export or the backup in FilePopup. */
@Immutable
sealed interface FileJob {
    data class Running(val name: String) : FileJob
    data class Done(val name: String) : FileJob

    /** [isBackup] = "Backup gagal", else "Export gagal". [isFull] = no space left on the phone. */
    data class Failed(val isBackup: Boolean, val isFull: Boolean) : FileJob
}
