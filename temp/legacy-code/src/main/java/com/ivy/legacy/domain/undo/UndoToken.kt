package com.ivy.legacy.domain.undo

import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.TagAssociationEntity
import com.ivy.data.db.entity.TransactionEntity

/**
 * The rows as they were before an action changed or deleted them, for [UndoUseCase]. It lives in
 * memory only, held by the toast that offers Batalin.
 */
@Suppress("DataClassDefaultValues")
data class UndoToken(
    val transactions: List<TransactionEntity> = emptyList(),
    val rules: List<PlannedPaymentRuleEntity> = emptyList(),
    val tags: List<TagAssociationEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val records: List<LoanRecordEntity> = emptyList(),
    /** What the action added, removed again. */
    val addedTags: List<TagAssociationEntity> = emptyList(),
)
