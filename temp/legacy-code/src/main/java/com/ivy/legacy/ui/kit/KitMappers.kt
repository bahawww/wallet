package com.ivy.legacy.ui.kit

import android.content.Context
import androidx.compose.runtime.Composable
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.Tag
import com.ivy.data.model.Transaction
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.CurrencyUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.TagUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import java.time.ZoneId
import java.util.Locale

/**
 * From the models of 2.0 to the ones of the kit. A ViewModel or a page calls them, the kit never does: shared/ui/core
 * can't see data.model and TimePeriod. The legacy Account and Category: first `toDomainAccount()`, `toDomainCategory()`.
 */
fun Account.toUi(balance: Double? = null, converted: Double? = null): AccountUi = AccountUi(
    id = id.value,
    name = name.value,
    currency = asset.code,
    color = color.value,
    icon = icon?.id,
    balance = balance,
    converted = converted,
    isInTotal = includeInBalance,
)

/** [type] of a category without one = `CategoryTypesUseCase` (08). */
fun Category.toUi(type: com.ivy.base.model.TransactionType): CategoryUi =
    CategoryUi(id = id.value, name = name.value, icon = icon?.id, type = type)

fun Tag.toUi(uses: Int = 0): TagUi = TagUi(id = id.value, name = name.value, uses = uses)

/** Tile rules of 03: transfer, no category, "kopi" in Makan. [colored] = "Label akun berwarna". */
fun Transaction.toUi(
    accounts: Map<AccountId, Account>,
    categories: Map<CategoryId, Category>,
    zone: ZoneId,
    colored: Boolean = false,
): TxUi = TODO("03 TxRow")

/**
 * A due payment that is not paid. Without a title: its category. [every] = [kitInterval] of its rule, null = once or the rule is gone.
 * [converted] = in the currency of the app, only for another currency.
 */
fun Transaction.toBill(
    every: KitInterval?,
    accounts: Map<AccountId, Account>,
    categories: Map<CategoryId, Category>,
    zone: ZoneId,
    converted: Double? = null,
): BillUi = TODO("04b ScheduleRows")

/** Newest day first, the order within a day stays. Totals: DayHeader of 03, [value] = amount in the currency of the app with its sign, null = does not count. */
fun List<TxUi>.toDays(value: (TxUi) -> Double?): List<DayUi> = TODO("03 DayHeader")

/** The icon that is saved, or "?" (06). */
fun categoryTile(icon: String?, title: String? = null): TileUi = TODO("03 KitTile")

fun AccountUi.tile(): TileUi = TODO("03 KitTile")

/** What AccountCard and WalletObject draw: color, logo or icon, balance through `money(...)`. */
@Composable
fun rememberAccountFace(account: AccountUi): AccountFace = TODO("05a AccountCard")

fun TimePeriod.toKit(startDay: Int): KitPeriod = TODO("04b PeriodSheet")
fun KitPeriod.toTimePeriod(startDay: Int): TimePeriod = TODO("04b PeriodSheet")

/** One time only = null. */
fun kitInterval(n: Int?, type: IntervalType?, oneTime: Boolean): KitInterval? = TODO("04b IntervalSheet")
fun KitInterval.type(): IntervalType = TODO("04b IntervalSheet")

/** Populer with [selected] first, then one group per letter, Kripto, Kode sendiri (only [selected], when it is no known code). Names by `kitCurrencyName`, group titles by stringResource. */
@Composable
fun kitCurrencies(selected: String?, locale: Locale = kitLocale()): List<CurrencyUi> = TODO("04 CurrencySheet")

/**
 * The number of a form or a sheet, over AmountEntry of 2.0. Put it in the page, not in the sheet: then a draft stays when
 * the sheet closes; `rememberSaveable` inside. It starts again when [inputs] change; another [currency] or [decimals] keeps the number and changes only the keys. [decimals] null = those of the currency (2, crypto 8), a rate 4 or 12.
 * [replaces] = the first digit starts a new number (sheets), also the first one after each `set(...)`; else it goes on with the old one (forms).
 */
@Composable
fun rememberKitEntry(
    vararg inputs: Any?,
    value: Double,
    currency: String,
    decimals: Int? = null,
    replaces: Boolean = false,
    allowsMinus: Boolean = false,
): KitEntry = TODO("04 Keypad")

/** The popup "Hapus" of transaksi.md, also inside [rememberTxMenu]. [fee] = its admin fee, added to the amount in the text. The caller deletes and shows the toast. */
@Composable
fun DeleteTxPopup(tx: TxUi, fee: Double?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    TODO("transaksi.md Hapus")
}

/**
 * The menu of a held transaction, the same in every list: Edit, Copy, Jadiin template, and Hapus with its popup, toast and Batalin
 * (transaksi.md "Hapus"). It has its own ViewModel and navigates itself. The page: `HomeUi(state, onEvent, txMenu = rememberTxMenu())`,
 * the parameter defaults to `{ emptyList() }`, so a snapshot needs no Hilt.
 */
@Composable
fun rememberTxMenu(): (TxUi) -> List<HoldAction> = TODO("transaksi.md Hapus, 02 HoldMenu")

enum class NotificationKind { Daily, Bills, Budget, Backup }

/** Asks once for the permission, notifikasi.md "Popup izin". [onGranted] also after the settings of the phone. */
@Composable
fun rememberNotificationAsk(): (kind: NotificationKind, onGranted: () -> Unit) -> Unit = TODO(
    "notifikasi.md Popup izin"
)

/** [kind] = also the channel of that kind. */
fun notificationsAllowed(context: Context, kind: NotificationKind? = null): Boolean = TODO("notifikasi.md Popup izin")
