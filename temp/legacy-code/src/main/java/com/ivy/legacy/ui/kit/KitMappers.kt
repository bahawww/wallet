package com.ivy.legacy.ui.kit

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.IntervalType
import com.ivy.data.model.Tag
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.domain.money.PeriodRules
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.ui.R
import com.ivy.ui.kit.KitIcon
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitBankOf
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.kitIconFor
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.CurrencyUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.kit.model.TagUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import com.ivy.wallet.domain.data.IvyCurrency
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private const val DefaultCategoryIcon = "kit_cat_tag"
private val IconsByName = ConcurrentHashMap<Pair<Locale, String>, KitIcon>()
private const val CoffeeWord = "kopi"
private const val Cent = .005
private val PopupTileSize = 60.dp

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

/** [type] of a category without one = `CategoryTypesUseCase` (08). Without an icon: the tag (06). */
fun Category.toUi(type: com.ivy.base.model.TransactionType): CategoryUi =
    CategoryUi(id = id.value, name = name.value, icon = icon?.id ?: DefaultCategoryIcon, type = type)

fun Tag.toUi(uses: Int = 0): TagUi = TagUi(id = id.value, name = name.value, uses = uses)

/** Tile rules of 03: transfer, no category, "kopi" in Makan. [colored] = "Label akun berwarna". */
fun Transaction.toUi(
    accounts: Map<AccountId, Account>,
    categories: Map<CategoryId, Category>,
    zone: ZoneId,
    colored: Boolean = false,
): TxUi {
    val category = category?.let(categories::get)
    val title = title?.value
    val date = time.atZone(zone).toLocalDate()
    fun colorOf(account: Account?): Color? =
        account?.takeIf { colored }?.let { kitCardColor(it.name.value, it.color.value).tile }

    val tile = if (this is Transfer) {
        TileUi.Icon(R.drawable.kit_cat_transfer)
    } else {
        categoryTile(category?.let { it.icon?.id ?: DefaultCategoryIcon }, title)
    }
    return when (this) {
        is Income, is Expense -> {
            val value = if (this is Income) value else (this as Expense).value
            val accountId = if (this is Income) account else (this as Expense).account
            val account = accounts[accountId]
            TxUi(
                id = id.value,
                type = if (this is Income) TransactionType.INCOME else TransactionType.EXPENSE,
                title = title,
                category = category?.name?.value,
                tile = tile,
                date = date,
                amount = value.amount.value,
                currency = value.asset.code,
                accountId = accountId.value,
                account = account?.name?.value,
                accountColor = colorOf(account),
            )
        }

        is Transfer -> {
            val from = accounts[fromAccount]
            val differs = toValue != fromValue
            TxUi(
                id = id.value,
                type = TransactionType.TRANSFER,
                title = title,
                category = category?.name?.value,
                tile = tile,
                date = date,
                amount = fromValue.amount.value,
                currency = fromValue.asset.code,
                accountId = fromAccount.value,
                account = from?.name?.value,
                toAccountId = toAccount.value,
                toAccount = accounts[toAccount]?.name?.value,
                toAmount = toValue.amount.value.takeIf { differs },
                toCurrency = toValue.asset.code.takeIf { differs },
                accountColor = colorOf(from),
            )
        }
    }
}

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
): BillUi {
    val category = category?.let(categories::get)
    // Empty: no title and no category, the row says "Tanpa kategori"
    val name = title?.value ?: category?.name?.value.orEmpty()
    val value = when (this) {
        is Income -> value
        is Expense -> value
        is Transfer -> fromValue
    }
    val account = when (this) {
        is Income -> account
        is Expense -> account
        is Transfer -> fromAccount
    }
    return BillUi(
        id = id.value,
        ruleId = metadata.recurringRuleId,
        name = name,
        due = time.atZone(zone).toLocalDate(),
        amount = value.amount.value,
        currency = value.asset.code,
        category = category?.name?.value,
        icon = billIcon(name, category, income = this is Income),
        account = accounts[account]?.name?.value,
        every = every,
        isIncome = this is Income,
        converted = converted,
    )
}

/** By the name, else the one of the category. Null = the first letter. Income pictures use the category icon. */
private fun billIcon(name: String, category: Category?, income: Boolean): Int? {
    // The search goes through the names of all icons, in the language of the app
    @Suppress("DEPRECATION")
    val byName = when {
        name.isEmpty() || income -> null
        else -> IconsByName.getOrPut(Locale.getDefault() to name) {
            kitIconFor(name) { runCatching { stringRes(it) }.getOrDefault("") }
        }
    }
    return when {
        name.isEmpty() -> R.drawable.kit_cat_question
        // Income pictures (Gaji, Freelance) show the category icon, not the name match
        byName != null && byName.id != DefaultCategoryIcon -> byName.res
        category != null -> iconRes(category.icon?.id ?: DefaultCategoryIcon)
        else -> null
    }
}

/** Newest day first, the order within a day stays. Totals: DayHeader of 03, [value] = amount in the currency of the app with its sign, null = does not count. */
fun List<TxUi>.toDays(value: (TxUi) -> Double?): List<DayUi> = groupBy { it.date }
    .toSortedMap(reverseOrder())
    .map { (date, rows) ->
        val counted = rows.mapNotNull(value)
        val total = counted.takeIf { it.size > 1 }?.sum()?.takeIf { abs(it) >= Cent }
        DayUi(date = date, total = total, rows = rows)
    }

private fun iconRes(saved: String?): Int = kitIconOf(saved)?.res ?: R.drawable.kit_cat_question

/** The icon that is saved, or "?" (06). */
fun categoryTile(icon: String?, title: String? = null): TileUi {
    val isCoffee = icon != null && title?.contains(CoffeeWord, ignoreCase = true) == true
    return TileUi.Icon(if (isCoffee) R.drawable.kit_cat_kopi else iconRes(icon))
}

private fun AccountUi.iconRes(): Int = kitIconOf(icon)?.res ?: R.drawable.kit_cat_dompet

fun AccountUi.tile(): TileUi = TileUi.Account(kitCardColor(name, color), iconRes())

/** What AccountCard and WalletObject draw: color, logo or icon, balance through `money(...)`. */
@Composable
fun rememberAccountFace(account: AccountUi): AccountFace {
    val color = kitCardColor(account.name, account.color)
    val bank = kitBankOf(account.name)?.takeIf { it.showsLogo(account.name) }
    val logo = bank?.logo?.let { painterResource(it) }
    val icon = painterResource(account.iconRes())
    val amount = account.balance?.let { money(it, account.currency) }
    val converted = account.converted?.let { money(it) }
    return AccountFace(
        key = account.id.toString(),
        name = account.name,
        amount = amount,
        color = color.card,
        brand = color.brand,
        logo = logo,
        logoHeight = (bank?.height ?: 0f).dp,
        logoAspect = bank?.ratio ?: 1f,
        icon = icon,
        converted = converted,
    )
}

fun TimePeriod.toKit(startDay: Int): KitPeriod {
    val zone = ZoneId.systemDefault()
    val month = month
    val range = fromToRange
    val last = lastNRange
    return when {
        month != null -> KitPeriod.Month(
            PeriodRules(startDay).shown(YearMonth.of(year ?: LocalDate.now().year, month.monthValue))
        )

        range != null -> if (range.isAll()) {
            KitPeriod.All
        } else {
            KitPeriod.Range(
                from = range.from?.atZone(zone)?.toLocalDate(),
                to = range.to?.atZone(zone)?.toLocalDate(),
            )
        }

        last != null -> KitPeriod.Last(last.periodN, last.periodType.unit())
        else -> TimePeriod.currentMonth(startDay).toKit(startDay)
    }
}

/** As `FromToTimeRange.isAllTime`, without a TimeProvider. */
private fun FromToTimeRange.isAll(): Boolean {
    if (from != null) return false
    val now = Instant.now()
    return to == null || to.isAfter(now) && !to.isAfter(now.plus(Duration.ofDays(1)))
}

fun KitPeriod.toTimePeriod(startDay: Int): TimePeriod {
    val zone = ZoneId.systemDefault()
    return when (this) {
        is KitPeriod.Month -> {
            val stored = PeriodRules(startDay).stored(name)
            TimePeriod(month = Month.fromMonthValue(stored.monthValue), year = stored.year)
        }

        is KitPeriod.Last -> TimePeriod(lastNRange = LastNTimeRange(n, unit.intervalType()))
        is KitPeriod.Range -> TimePeriod(
            fromToRange = FromToTimeRange(
                from = from?.atStartOfDay(zone)?.toInstant(),
                to = to?.atTime(LocalTime.MAX)?.atZone(zone)?.toInstant(),
            )
        )

        KitPeriod.All -> TimePeriod(
            fromToRange = FromToTimeRange(from = null, to = Instant.now().plus(Duration.ofDays(1)))
        )
    }
}

private fun IntervalType.unit(): KitUnit = when (this) {
    IntervalType.DAY -> KitUnit.Day
    IntervalType.WEEK -> KitUnit.Week
    IntervalType.MONTH -> KitUnit.Month
    IntervalType.YEAR -> KitUnit.Year
}

private fun KitUnit.intervalType(): IntervalType = when (this) {
    KitUnit.Day -> IntervalType.DAY
    KitUnit.Week -> IntervalType.WEEK
    KitUnit.Month -> IntervalType.MONTH
    KitUnit.Year -> IntervalType.YEAR
}

/** One time only = null. */
fun kitInterval(n: Int?, type: IntervalType?, oneTime: Boolean): KitInterval? =
    if (oneTime || n == null || type == null) null else KitInterval(n, type.unit())

fun KitInterval.type(): IntervalType = unit.intervalType()

private val PopularCurrencies = listOf("IDR", "USD", "SGD", "MYR", "EUR", "JPY", "SAR", "AUD", "CNY", "GBP")

/** Other names for the search of 04. */
private val CurrencyWords = mapOf(
    "USD" to "dolar amerika serikat",
    "CNY" to "tiongkok cina renminbi",
    "GBP" to "poundsterling",
    "SAR" to "arab",
    "KRW" to "korea selatan",
    "AED" to "dubai",
    "EUR" to "eropa jerman belanda prancis",
)

/** Populer with [selected] first, then one group per letter, Kripto, Kode sendiri (only [selected], when it is no known code). Names by `kitCurrencyName`, group titles by stringResource. */
@Composable
fun kitCurrencies(selected: String?, locale: Locale = kitLocale()): List<CurrencyUi> {
    val popular = stringResource(R.string.k3_input_currency_popular)
    val crypto = stringResource(R.string.k3_input_currency_crypto)
    val custom = stringResource(R.string.k3_input_currency_custom)
    val popularNames = PopularCurrencies.associateWith { kitCurrencyName(it) }
    val all = remember { IvyCurrency.getAvailable() }
    return remember(selected, locale, popular) {
        val cryptos = all.filter { it.isCrypto }.associate { it.code to it.name }
        val fiat = all.filterNot { it.isCrypto }.map { it.code }.distinct().sorted()
        fun name(code: String): String = popularNames[code] ?: cryptos[code]
            ?: runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrDefault(code)

        fun item(code: String, group: String) =
            CurrencyUi(code = code, name = name(code), group = group, words = CurrencyWords[code].orEmpty())

        val isCustom = !selected.isNullOrEmpty() && selected !in cryptos && selected !in fiat
        val first = (listOfNotNull(selected?.takeIf { it.isNotEmpty() && !isCustom }) + PopularCurrencies)
            .distinct()
        first.map { item(it, popular) } +
            fiat.filterNot { it in first }.map { item(it, it.take(1)) } +
            cryptos.keys.sorted().filterNot { it in first }.map { item(it, crypto) } +
            listOfNotNull(selected?.takeIf { isCustom }?.let { item(it, custom) })
    }
}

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
): KitEntry {
    val digits = rememberAmountEntry(*inputs)
    val setTo = rememberSaveable(*inputs) { mutableStateOf<Double?>(null) }
    val minus = rememberSaveable(*inputs) { mutableStateOf<Boolean?>(null) }
    val calculation = rememberSaveable(*inputs) { mutableStateOf<String?>(null) }
    return remember(digits, setTo, minus, calculation, value, currency, decimals, replaces, allowsMinus) {
        DraftEntry(digits, value, currency, decimals, replaces, allowsMinus, setTo, minus, calculation)
    }
}

/** The popup "Hapus" of transaksi.md, also inside [rememberTxMenu]. [fee] = its admin fee, added to the amount in the text. The caller deletes and shows the toast. */
@Composable
fun DeleteTxPopup(tx: TxUi, fee: Double?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val name = tx.title ?: tx.category ?: stringResource(
        when (tx.type) {
            TransactionType.INCOME -> R.string.k3_common_income
            TransactionType.EXPENSE -> R.string.k3_common_expense
            TransactionType.TRANSFER -> R.string.k3_common_transfer
        }
    )
    val amount = money(tx.amount + (fee ?: 0.0), tx.currency)
    val account = tx.account
    val toAccount = tx.toAccount
    val text = when {
        account == null -> null
        tx.type == TransactionType.EXPENSE ->
            stringResource(R.string.k3_transaction_delete_expense, amount, account)

        tx.type == TransactionType.INCOME ->
            stringResource(R.string.k3_transaction_delete_income, amount, account)

        toAccount == null -> null
        else -> stringResource(R.string.k3_transaction_delete_transfer, account, toAccount)
    }
    ConfirmPopup(
        title = stringResource(R.string.k3_common_delete_title, name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = text,
        item = { KitTile(tx.tile, size = PopupTileSize) },
    )
}

/**
 * The menu of a held transaction, the same in every list: Edit, Copy, Jadiin template, and Hapus with its popup, toast and Batalin
 * (transaksi.md "Hapus"). It has its own ViewModel and navigates itself. The page: `HomeUi(state, onEvent, txMenu = rememberTxMenu())`,
 * the parameter defaults to `{ emptyList() }`, so a snapshot needs no Hilt.
 */
@Composable
fun rememberTxMenu(): (TxUi) -> List<HoldAction> = txMenu()

enum class NotificationKind { Daily, Bills, Budget, Backup }

/** Asks once for the permission, notifikasi.md "Popup izin". [onGranted] also after the settings of the phone. */
@Composable
fun rememberNotificationAsk(): (kind: NotificationKind, onGranted: () -> Unit) -> Unit = notificationAsk()

/** [kind] = also the channel of that kind. */
fun notificationsAllowed(context: Context, kind: NotificationKind? = null): Boolean = areAllowed(context, kind)
