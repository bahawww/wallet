package com.ivy.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.MissingField
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.kitNumber
import java.time.Instant
import java.time.ZoneId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal enum class EntryField { Rate, Name, Date, Note, Tags, Fee, Category, Repeat }

/** [value] null = "Tambah". */
@Immutable
internal data class EntryRowUi(
    val field: EntryField,
    val label: String,
    val value: String?,
    val isStrong: Boolean,
    val isQuiet: Boolean,
)

private val ExpenseFields = listOf(
    EntryField.Name,
    EntryField.Date,
    EntryField.Note,
    EntryField.Tags,
    EntryField.Fee,
    EntryField.Repeat,
)
private val IncomeFields = ExpenseFields - EntryField.Fee
private val TransferFields = listOf(
    EntryField.Rate,
    EntryField.Date,
    EntryField.Fee,
    EntryField.Name,
    EntryField.Note,
    EntryField.Tags,
    EntryField.Category,
)
private const val SmallRate = 10
private const val SmallRateDecimals = 4
private const val RateDecimals = 2

/** The rows below the slot, their values empty while the entry loads. */
@Composable
internal fun entryRows(
    state: EditTransactionViewState?,
    type: TransactionType,
    numbers: EntryNumbers,
    missing: MissingField,
): ImmutableList<EntryRowUi> {
    val fields = when (type) {
        TransactionType.EXPENSE -> ExpenseFields
        TransactionType.INCOME -> IncomeFields
        TransactionType.TRANSFER -> TransferFields.filter { it != EntryField.Rate || numbers.quote != null }
    }
    return fields.map { field ->
        val isMissing = field == EntryField.Rate && missing.field == MissingRate
        EntryRowUi(
            field = field,
            label = stringResource(field.label()),
            value = when {
                state == null -> ""
                isMissing -> stringResource(R.string.k3_entry_need_rate)
                else -> fieldValue(field, state, numbers)
            },
            isStrong = isMissing,
            isQuiet = field == EntryField.Repeat
        )
    }.toImmutableList()
}

private fun EntryField.label(): Int = when (this) {
    EntryField.Rate -> R.string.k3_common_rate
    EntryField.Name -> R.string.k3_common_name
    EntryField.Date -> R.string.k3_common_date
    EntryField.Note -> R.string.k3_common_note
    EntryField.Tags -> R.string.k3_common_tag
    EntryField.Fee -> R.string.k3_common_fee
    EntryField.Category -> R.string.k3_common_category
    EntryField.Repeat -> R.string.k3_entry_repeat
}

@Composable
private fun fieldValue(
    field: EntryField,
    state: EditTransactionViewState,
    numbers: EntryNumbers,
): String? = when (field) {
    EntryField.Rate -> numbers.quote?.let { rateLine(it, state.baseCurrency) }
    EntryField.Name -> state.title
    EntryField.Date -> dateLine(state.dateTime)
    EntryField.Note -> state.description?.replace('\n', ' ')
    EntryField.Tags ->
        state.tags
            .filter { it.id in state.transactionAssociatedTags }
            .joinToString(", ") { it.name.value }
            .ifEmpty { null }

    EntryField.Fee -> state.fee?.let { money(it, state.currency) }
    EntryField.Category -> state.category?.name?.value
    EntryField.Repeat -> stringResource(R.string.k3_entry_repeat_no)
}

/** "1 USD = 16.700", "1 USD = EUR 0,92". Null without a rate. */
@Composable
internal fun rateLine(quote: RateQuote, base: String): String? {
    val value = quote.value ?: return null
    val number = kitNumber(
        value = value,
        locale = kitLocale(),
        maxDecimals = if (value < SmallRate) SmallRateDecimals else RateDecimals
    )
    val written = if (quote.to == base) {
        number
    } else {
        stringResource(R.string.k3_common_joined, quote.to, number)
    }
    return stringResource(R.string.k3_common_rate_line, quote.of, written)
}

/** "Hari ini, 17.20". [dateTime] null = now, taken again at "Simpan". */
@Composable
internal fun dateLine(dateTime: Instant?): String {
    val now = kitNow()
    val at = dateTime?.atZone(ZoneId.systemDefault())?.toLocalDateTime() ?: now
    val day = kitDay(
        date = at.toLocalDate(),
        now = now.toLocalDate(),
        locale = kitLocale(),
        today = stringResource(R.string.k3_common_today),
        yesterday = stringResource(R.string.k3_common_yesterday)
    )
    return stringResource(R.string.k3_common_pair, day, kitTime(at.toLocalTime()))
}
