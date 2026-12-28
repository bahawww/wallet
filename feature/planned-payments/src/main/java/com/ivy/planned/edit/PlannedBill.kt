package com.ivy.planned.edit

import com.ivy.base.model.TransactionType
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.planned.list.BillsData
import com.ivy.ui.kit.model.BillUi
import java.time.ZoneId

/** The sheet of the next payment [bill] of [rule] as it was planned. */
internal fun BillsData.draftOf(rule: PlannedPaymentRule, bill: BillUi): PayDraft {
    val saved = transactions.find { it.id.value == bill.id }
    return PayDraft(
        bill = bill,
        accountId = saved?.getFromAccount()?.value ?: rule.accountId,
        time = null,
        note = if (saved == null) rule.description else saved.description?.value,
    )
}

/**
 * A payment that the generator has not reached yet, as it has to be saved before it can be paid or skipped.
 * Null when it is saved already, or when the account is gone.
 */
internal fun BillsData.unsaved(rule: PlannedPaymentRule, bill: BillUi): Transaction? {
    val isSaved = transactions.any { it.id.value == bill.id }
    val account = accounts[AccountId(rule.accountId)].takeUnless { isSaved }
    val amount = PositiveDouble.from(rule.amount).getOrNull()
    val time = occurrences(rule)
        ?.let { occurrence -> generateSequence(0) { it + 1 }.map(occurrence).first { money.dayOf(it) >= bill.due } }
        ?: rule.startDate
    if (account == null || amount == null || time == null) return null
    val id = TransactionId(bill.id)
    val title = rule.title?.let { NotBlankTrimmedString.from(it).getOrNull() }
    val description = rule.description?.let { NotBlankTrimmedString.from(it).getOrNull() }
    val category = rule.categoryId?.let(::CategoryId)
    val metadata = TransactionMetadata(recurringRuleId = rule.id, paidForDateTime = null, loanRecordId = null)
    val value = PositiveValue(amount, account.asset)
    return if (rule.type == TransactionType.INCOME) {
        Income(
            id = id,
            title = title,
            description = description,
            category = category,
            time = time,
            settled = false,
            metadata = metadata,
            tags = emptyList(),
            value = value,
            account = account.id,
        )
    } else {
        Expense(
            id = id,
            title = title,
            description = description,
            category = category,
            time = time,
            settled = false,
            metadata = metadata,
            tags = emptyList(),
            value = value,
            account = account.id,
        )
    }
}

/** What is recorded: the payment with what the sheet says. */
internal fun Transaction.paidAs(draft: PayDraft, zone: ZoneId): Transaction {
    val account = AccountId(draft.accountId)
    val amount = PositiveDouble.unsafe(draft.bill.amount)
    val changed = PositiveValue(amount, AssetCode.unsafe(draft.bill.currency))
    val note = draft.note?.let { NotBlankTrimmedString.from(it).getOrNull() }
    val date = draft.time?.atZone(zone)?.toInstant() ?: time
    return when (this) {
        is Income -> copy(value = changed, account = account, description = note, time = date)
        is Expense -> copy(value = changed, account = account, description = note, time = date)
        is Transfer -> this
    }
}
