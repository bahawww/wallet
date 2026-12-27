package com.ivy.domain.usecase.fee

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.feeId
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.getFromValue
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import java.util.UUID
import javax.inject.Inject

/**
 * The fee of a transaction is an expense of its own, found by an id that is derived from the
 * transaction. The user can open and edit that expense like any other.
 */
class TransactionFeeUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
) {
    /**
     * What the user gave the fee must survive a wrong tap on the type or the account. The class has
     * no scope, so this is the last fee that one form deleted.
     */
    private var deleted: Transaction? = null

    /** Call when a form opens. A fee that the user moved to another account is not found. */
    suspend fun find(parentId: TransactionId): PositiveDouble? {
        if (deleted?.id == parentId.feeId()) deleted = null
        return transactionRepository.findById(parentId)?.let { feeOf(it) }?.value?.amount
    }

    /** Only a settled expense or transfer has a fee. For any other [parent] the fee is deleted. */
    suspend fun set(parent: Transaction, fee: PositiveDouble?, label: NotBlankTrimmedString) {
        val feeId = parent.id.feeId()
        val stored = transactionRepository.findById(feeId) ?: deleted?.takeIf { it.id == feeId }
        if (fee == null || !parent.canHaveFee()) {
            deleted = stored
            transactionRepository.deleteById(feeId)
            return
        }

        transactionRepository.save(
            if (stored != null) {
                stored.asFeeOf(parent, fee)
            } else {
                Expense(
                    id = feeId,
                    title = label,
                    description = null,
                    category = feeCategory(label),
                    time = parent.time,
                    settled = true,
                    metadata = TransactionMetadata(
                        recurringRuleId = null,
                        paidForDateTime = null,
                        loanRecordId = null,
                    ),
                    tags = emptyList(),
                    value = PositiveValue(fee, parent.getFromValue().asset),
                    account = parent.getFromAccount(),
                )
            }
        )
    }

    /**
     * Call when the [parent] is changed outside of its form, and before it is saved: the fee follows
     * only from the account that is still stored. One that the user moved elsewhere stays there.
     */
    suspend fun follow(parent: Transaction) {
        val old = transactionRepository.findById(parent.id) ?: return
        val fee = feeOf(old) ?: return
        val isMoved = old.getFromAccount() != parent.getFromAccount() || old.time != parent.time
        if (!parent.canHaveFee()) {
            transactionRepository.deleteById(fee.id)
        } else if (isMoved && fee.value.asset == parent.getFromValue().asset) {
            transactionRepository.save(fee.asFeeOf(parent, fee.value.amount))
        }
    }

    private suspend fun feeOf(parent: Transaction): Expense? =
        (transactionRepository.findById(parent.id.feeId()) as? Expense)
            ?.takeIf { it.account == parent.getFromAccount() }

    private fun Transaction.canHaveFee(): Boolean = settled && this !is Income

    private fun Transaction.asFeeOf(parent: Transaction, fee: PositiveDouble): Expense = Expense(
        id = id,
        title = title,
        description = description,
        category = category,
        time = parent.time,
        settled = true,
        metadata = metadata,
        tags = tags,
        value = PositiveValue(fee, parent.getFromValue().asset),
        account = parent.getFromAccount(),
    )

    private suspend fun feeCategory(label: NotBlankTrimmedString): CategoryId {
        val category = categoryRepository.findById(FEE_CATEGORY_ID)
            ?: categoryRepository.findAll().find { category ->
                category.name.value.equals(label.value, ignoreCase = true)
            }
            ?: Category(
                id = FEE_CATEGORY_ID,
                name = label,
                color = FEE_CATEGORY_COLOR,
                icon = IconAsset.unsafe("bills"),
                orderNum = categoryRepository.findMaxOrderNum() + 1,
                type = TransactionType.EXPENSE,
            ).also { categoryRepository.save(it) }
        return category.id
    }

    private companion object {
        val FEE_CATEGORY_ID = CategoryId(UUID.fromString("5f0c3b1e-6a5d-4c53-9d0e-2a9a1f7e25b0"))
        val FEE_CATEGORY_COLOR = ColorInt(0xFFF29F30.toInt())
    }
}
