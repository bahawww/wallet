package com.ivy.domain.usecase.loan

import com.ivy.data.model.LoanType
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The side of Utang that was open last. Null until the screen sets one, which means LEND. */
@Singleton
class LoanSideStore @Inject constructor() {
    val side = MutableStateFlow<LoanType?>(null)
}
