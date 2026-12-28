package com.ivy.home.customerjourney

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.repository.TransactionRepository
import javax.inject.Inject

class CustomerJourneyCardsProvider @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val sharedPrefs: SharedPrefs,
) {

    /** One at a time, so that the tips never push the transactions off the screen. */
    suspend fun loadCard(): CustomerJourneyCardModel? {
        val trnCount = transactionRepository.countHappenedTransactions().value
        val plannedPaymentsCount = plannedPaymentRuleDao.countPlannedPayments()

        return Cards.firstOrNull { it.condition(trnCount, plannedPaymentsCount) && !isDismissed(it) }
    }

    private fun isDismissed(card: CustomerJourneyCardModel): Boolean =
        sharedPrefs.getBoolean(sharedPrefsKey(card), false)

    fun dismissCard(card: CustomerJourneyCardModel) {
        sharedPrefs.putBoolean(sharedPrefsKey(card), true)
    }

    private fun sharedPrefsKey(card: CustomerJourneyCardModel): String =
        "${card.id}${SharedPrefs._CARD_DISMISSED}"

    companion object {
        internal val PlannedPaymentCard = CustomerJourneyCardModel(
            id = "add_planned_payment",
            condition = { trnCount, plannedPaymentsCount -> trnCount >= 1 && plannedPaymentsCount == 0L },
        )

        internal val WidgetCard = CustomerJourneyCardModel(
            id = "add_transaction_widget",
            condition = { trnCount, _ -> trnCount >= 3 },
        )

        private val Cards = listOf(PlannedPaymentCard, WidgetCard)
    }
}
