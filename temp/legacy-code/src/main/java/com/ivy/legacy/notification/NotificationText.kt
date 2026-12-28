package com.ivy.legacy.notification

import android.content.Context
import androidx.annotation.StringRes
import com.ivy.base.time.TimeProvider
import com.ivy.ui.R
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.kitLogoOf
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Name and date longer than this don't fit into the title of a bill. */
private const val BillTitleMax = 27
private const val IconPart = 26f / 48f

/**
 * [body] null = the title alone. [publicTitle] is all that a locked phone shows; null = the locked
 * phone shows the same as the open one.
 */
data class NotificationText(val title: String, val body: String?, val publicTitle: String?)

internal interface NotificationStrings {
    fun get(@StringRes id: Int, vararg args: Any): String
    fun billCount(count: Int): String
}

internal class AndroidNotificationStrings(private val context: Context) : NotificationStrings {
    override fun get(id: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(id) else context.getString(id, *args)

    override fun billCount(count: Int): String =
        context.resources.getQuantityString(R.plurals.k3_common_count_bills, count, count)
}

internal fun Context.notificationLocale(): Locale = resources.configuration.locales[0]

internal data class BillFacts(
    val name: String,
    val due: LocalDate,
    val today: LocalDate,
    val amount: Double,
    val currency: String,
    val baseCurrency: String,
    val account: String?,
    val locale: Locale,
)

internal data class BudgetFacts(
    val name: String,
    val spent: Double,
    val limit: Double,
    val isOver: Boolean,
    val currency: String,
    val locale: Locale,
)

private fun LocalDate.weekday(locale: Locale): String =
    format(DateTimeFormatter.ofPattern("EEEE", locale))

/** "Sabtu 26 Des" */
private fun billDate(date: LocalDate, today: LocalDate, locale: Locale): String =
    "${date.weekday(locale)} ${kitDate(date, today, locale)}"

internal fun dailyText(
    strings: NotificationStrings,
    today: LocalDate,
    locale: Locale,
): NotificationText = NotificationText(
    title = strings.get(R.string.k3_notif_daily_title, today.weekday(locale)),
    body = null,
    publicTitle = null,
)

internal fun billText(
    strings: NotificationStrings,
    bill: BillFacts,
    hideMoney: Boolean,
): NotificationText {
    val date = billDate(bill.due, bill.today, bill.locale)
    val number = kitAmount(bill.amount, bill.currency, bill.locale, KitSign.None)
    val amount = if (bill.currency == bill.baseCurrency) number else "${bill.currency} $number"
    val money = bill.account?.let { strings.get(R.string.k3_common_from_of, amount, it) } ?: amount
    val dueTitle = strings.get(R.string.k3_notif_bill_due, date)
    return if (bill.name.length + date.length > BillTitleMax) {
        NotificationText(
            title = dueTitle,
            body = if (hideMoney) {
                bill.name
            } else {
                strings.get(R.string.k3_common_pair, bill.name, money)
            },
            publicTitle = dueTitle,
        )
    } else {
        NotificationText(
            title = strings.get(R.string.k3_common_pair, bill.name, date),
            body = money.takeUnless { hideMoney },
            publicTitle = dueTitle,
        )
    }
}

internal fun billSummaryText(
    strings: NotificationStrings,
    nearest: LocalDate,
    count: Int,
    today: LocalDate,
    locale: Locale,
): NotificationText {
    val title = strings.get(R.string.k3_notif_bill_due, billDate(nearest, today, locale))
    return NotificationText(title = title, body = strings.billCount(count), publicTitle = title)
}

internal fun budgetText(
    strings: NotificationStrings,
    budget: BudgetFacts,
    hideMoney: Boolean,
): NotificationText {
    val title = strings.get(
        if (budget.isOver) R.string.k3_notif_budget_over else R.string.k3_notif_budget
    )
    fun number(value: Double) = kitAmount(value, budget.currency, budget.locale, KitSign.None)
    val body = if (hideMoney) {
        budget.name
    } else {
        strings.get(
            R.string.k3_notif_budget_amount,
            budget.name,
            number(budget.spent),
            number(budget.limit),
        )
    }
    return NotificationText(title = title, body = body, publicTitle = title)
}

internal fun backupText(strings: NotificationStrings, isFolderLost: Boolean): NotificationText =
    NotificationText(
        title = strings.get(R.string.k3_notif_backup_failed),
        body = strings.get(
            if (isFolderLost) {
                R.string.k3_notif_backup_folder
            } else {
                R.string.k3_notif_backup_space
            }
        ),
        publicTitle = null,
    )

private fun iconPicture(res: Int): KitLogo = KitLogo(res, KitLogoTint.On, IconPart)

/** The logo of the service, else the icon of the category. */
internal fun billPicture(name: String, hasCategory: Boolean, categoryIcon: String?): KitLogo =
    kitLogoOf(name) ?: iconPicture(
        if (hasCategory) {
            kitIconOf(categoryIcon)?.res ?: R.drawable.kit_cat_tag
        } else {
            R.drawable.kit_cat_question
        }
    )

/** [onlyCategory]: whether the budget counts exactly one category, and [categoryIcon] is its. */
internal fun budgetPicture(onlyCategory: Boolean, categoryIcon: String?): KitLogo = iconPicture(
    if (onlyCategory) {
        kitIconOf(categoryIcon)?.res ?: R.drawable.kit_cat_tag
    } else {
        R.drawable.kit_budget
    }
)

internal fun millisUntilEndOf(day: LocalDate, timeProvider: TimeProvider): Long {
    val end = day.plusDays(1).atStartOfDay(timeProvider.getZoneId()).toInstant()
    return Duration.between(timeProvider.utcNow(), end).toMillis()
}
