package com.ivy.onboarding

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.IntroSuggestion
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

/** The content of the intro: one page with one wallet, and only its lower part changes. */
enum class OnboardingState { First, Accounts, Categories }

/** The accounts that the intro suggests, in the order of their buttons. */
enum class IntroKind(@StringRes val label: Int?, val plainName: String?, val icon: String) {
    Cash(R.string.k3_common_cash, null, "kit_cat_koin"),
    Bca(null, "BCA", "kit_cat_bank"),
    GoPay(null, "GoPay", "kit_cat_dompet"),
    Emergency(R.string.k3_intro_acc_emergency, null, "kit_cat_tabungan"),
}

/** [kind] null = an account of the user. [balance] is the one of today, [typed] the one typed here. */
@Immutable
@Suppress("DataClassTypedIDs")
data class IntroAccount(
    val key: String,
    val id: UUID,
    val name: String,
    val color: Int,
    val icon: String?,
    val currency: String,
    val orderNum: Double,
    val kind: IntroKind?,
    val isPicked: Boolean,
    val isNew: Boolean,
    val isUsed: Boolean,
    val isInTotal: Boolean,
    val balance: Double,
    val typed: Double?,
    /** One unit in the main currency, null = no rate. */
    val rate: Double?,
) {
    val amount: Double get() = typed ?: balance
}

@Immutable
@Suppress("DataClassTypedIDs")
data class IntroCategory(
    val key: String,
    val id: UUID,
    val name: String,
    val icon: String?,
    val type: TransactionType?,
    val suggestion: IntroSuggestion?,
    val isPicked: Boolean,
    val isNew: Boolean,
    val isChanged: Boolean,
    val isUsed: Boolean,
)

@Immutable
data class IntroState(
    val step: OnboardingState,
    /** "Lihat intro": only looked at, nothing is written. */
    val isViewOnly: Boolean,
    val accounts: ImmutableList<IntroAccount>,
    val categories: ImmutableList<IntroCategory>,
    val currency: String,
    /** Counts the writes that failed: each one shows the toast. */
    val failures: Int,
) {
    val total: Double
        get() = accounts.filter { it.isPicked && it.isInTotal }.sumOf { it.amount * (it.rate ?: 0.0) }
}

sealed interface OnboardingEvent {
    data object Start : OnboardingEvent
    data object Import : OnboardingEvent
    data object Restore : OnboardingEvent
    data object Continue : OnboardingEvent
    data object Next : OnboardingEvent
    data object Done : OnboardingEvent
    data object Back : OnboardingEvent
    data class ToggleAccount(val key: String) : OnboardingEvent
    data class PickAccount(val key: String) : OnboardingEvent
    data class SetBalance(val key: String, val balance: Double) : OnboardingEvent

    /** Null = "Akun lain". */
    @Suppress("DataClassTypedIDs")
    data class OtherAccount(val id: UUID?) : OnboardingEvent
    data class ToggleCategory(val key: String) : OnboardingEvent

    /** [key] null = a new one. */
    data class SaveCategory(val key: String?, val name: String, val icon: String) : OnboardingEvent
}
