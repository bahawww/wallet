package com.ivy.widget.templates

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.TransactionId
import com.ivy.domain.usecase.template.Template
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitAmount
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.UUID

@Suppress("DataClassTypedIDs") // templates have no typed ID
internal data class TemplatesWidgetState(
    val rows: List<TemplateRow>,
    val header: WidgetHeader,
    /** The row with the check: the template of the message. */
    val doneId: UUID?,
)

/** What stands above the rows. A message is gone with the next update. */
internal sealed interface WidgetHeader {
    data object Title : WidgetHeader

    @Suppress("DataClassTypedIDs") // it is typed
    data class Recorded(val name: String, val note: String, val undoId: TransactionId) : WidgetHeader

    /** [undoId] keeps "Undo" when that was what failed. */
    @Suppress("DataClassTypedIDs") // it is typed
    data class Failed(val message: String, val undoId: TransactionId?) : WidgetHeader
}

/**
 * The template of the message, and how many times in a row it was recorded. Saved, because the app
 * can stop between two taps.
 */
@Serializable
internal data class RecordedTemplate(val templateId: String, val times: Int)

internal fun RecordedTemplate?.andNow(templateId: String): RecordedTemplate =
    RecordedTemplate(templateId, times = if (this?.templateId == templateId) times + 1 else 1)

@Suppress("DataClassTypedIDs") // templates have no typed ID
internal data class TemplateRow(
    val id: UUID,
    val name: String,
    /** "BCA", or "BCA ke GoPay" for a transfer. */
    val accounts: String,
    /** Empty when it is hidden or zero. It is not stored in the widget then. */
    val amount: String,
    val type: TransactionType,
    val categoryIcon: String?,
    val hasCategory: Boolean,
)

/** What a row needs to be written in the language and the currency of the app. */
internal data class RowWords(
    val locale: Locale,
    val baseCurrency: String,
    val deletedAccount: String,
    /** The pattern with two accounts, from and to. */
    val route: String,
)

internal fun templateRow(
    template: Template,
    name: String,
    hideAmount: Boolean,
    words: RowWords,
): TemplateRow {
    val from = template.account.nameOr(words.deletedAccount)
    val isTransfer = template.entity.type == TransactionType.TRANSFER
    return TemplateRow(
        id = template.entity.id,
        name = name,
        accounts = if (isTransfer && template.entity.toAccountId != null) {
            words.route.format(from, template.toAccount.nameOr(words.deletedAccount))
        } else {
            from
        },
        amount = if (hideAmount) "" else amountOf(template, words),
        type = template.entity.type,
        categoryIcon = template.category?.icon?.id,
        hasCategory = template.category != null,
    )
}

private fun Account?.nameOr(deleted: String): String = this?.name?.value ?: deleted

/** Only the money that leaves, when a transfer changes the currency. */
private fun amountOf(template: Template, words: RowWords): String {
    val amount = template.entity.amount
    if (amount == 0.0) return ""
    val sign = when (template.entity.type) {
        TransactionType.EXPENSE -> "\u2212"
        TransactionType.INCOME -> "+"
        TransactionType.TRANSFER -> ""
    }
    val currency = template.account?.asset?.code ?: words.baseCurrency
    val code = if (currency == words.baseCurrency) "" else "$currency "
    return sign + code + kitAmount(amount, currency, words.locale, KitSign.None)
}
