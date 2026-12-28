package com.ivy.categories

import com.ivy.base.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/** What the Categories page remembers as long as the app lives. */
@Singleton
class CategoriesMemory @Inject constructor() {
    var type: TransactionType = TransactionType.EXPENSE
        private set
    private var isSaved = false

    fun show(type: TransactionType) {
        this.type = type
    }

    /** A category was saved: the page shows its type, with an empty search. */
    fun saved(type: TransactionType) {
        this.type = type
        isSaved = true
    }

    /** True once after [saved]. */
    fun takeSaved(): Boolean = isSaved.also { isSaved = false }
}
