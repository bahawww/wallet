package com.ivy.templates

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.Category
import com.ivy.domain.money.currencyDecimals
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

/** What "Simpan" still asks for, and the sheet that asks. */
internal enum class TemplateMissing { Account, ToAccount, Received }

/** A template in the form, together with what it points to. */
@Suppress("DataClassFunctions") // the rules between the amounts and the accounts
internal data class TemplateDraft(
    val entity: TransactionTemplateEntity,
    val account: Account?,
    val toAccount: Account?,
    val category: Category?,
) {
    private val isTransfer get() = entity.type == TransactionType.TRANSFER

    val arrivesInOtherCurrency: Boolean
        get() = isTransfer && account != null && toAccount != null && account.asset != toAccount.asset

    /** What arrives for one that is sent. Null until both amounts are there. */
    val rate: Double?
        get() = entity.toAmount
            ?.takeIf { entity.amount > 0 && it > 0 }
            ?.let { it / entity.amount }

    /** The first thing that is missing. The amount may stay empty. */
    fun missing(): TemplateMissing? = when {
        account == null -> TemplateMissing.Account
        isTransfer && (toAccount == null || toAccount.id == account.id) -> TemplateMissing.ToAccount
        arrivesInOtherCurrency && entity.amount > 0 && (entity.toAmount ?: 0.0) <= 0 -> TemplateMissing.Received
        else -> null
    }

    /** The amount that arrives keeps its [rate], with the decimals of its currency. */
    fun withAmount(new: Double, rate: Double? = this.rate): TransactionTemplateEntity {
        val currency = toAccount?.asset?.code
        val arrives = if (rate != null && currency != null) {
            BigDecimal.valueOf(new * rate)
                .setScale(currencyDecimals(currency), RoundingMode.HALF_UP)
                .toDouble()
        } else {
            entity.toAmount
        }
        return entity.copy(amount = new, toAmount = arrives)
    }

    /** The account of the other side swaps them. Another currency empties what arrives. */
    fun withAccount(new: Account): TransactionTemplateEntity = entity.copy(
        accountId = new.id.value,
        toAccountId = if (isTransfer && new.id.value == entity.toAccountId) entity.accountId else entity.toAccountId,
        toAmount = entity.toAmount?.takeIf { new.asset == account?.asset }
    )

    fun withToAccount(new: Account): TransactionTemplateEntity = if (new.id.value == entity.accountId) {
        entity.copy(accountId = entity.toAccountId ?: NoAccount, toAccountId = new.id.value, toAmount = null)
    } else {
        entity.copy(toAccountId = new.id.value, toAmount = entity.toAmount?.takeIf { new.asset == toAccount?.asset })
    }

    /** What is stored. A category that was deleted is dropped. */
    fun cleaned(): TransactionTemplateEntity = entity.copy(
        title = entity.title?.trim()?.takeIf { it.isNotEmpty() },
        description = entity.description?.trim()?.takeIf { it.isNotEmpty() },
        toAccountId = entity.toAccountId?.takeIf { isTransfer },
        toAmount = entity.toAmount?.takeIf { arrivesInOtherCurrency && entity.amount > 0 && it > 0 },
        categoryId = category?.id?.value,
    )
}

/** The account of a new template while the app has none. */
internal val NoAccount = UUID(0, 0)
