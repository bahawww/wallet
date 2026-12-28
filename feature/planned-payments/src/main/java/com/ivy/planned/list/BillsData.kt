package com.ivy.planned.list

import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Transaction
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/** What one load read. Every month and every schedule is calculated from it. */
class BillsData(
    /** The running ones and the stopped ones (`isDeleted`), in the order of the data. */
    val rules: List<PlannedPaymentRule>,
    val transactions: List<Transaction>,
    /** The skipped due dates of the running recurring rules. */
    val skipped: Map<UUID, List<Instant>>,
    val accounts: Map<AccountId, Account>,
    val categories: Map<CategoryId, Category>,
    val money: MoneyContext,
    val zone: ZoneId,
    /** [PlannedPaymentsGenerator.occurrences]. */
    val occurrences: (PlannedPaymentRule) -> ((Int) -> Instant)?,
)

@Suppress("LongParameterList")
class BillsLoader @Inject constructor(
    private val ruleDao: PlannedPaymentRuleDao,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val moneyContext: MoneyContextUseCase,
    private val generator: PlannedPaymentsGenerator,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    suspend fun load(): BillsData = withContext(dispatchers.io) {
        val rules = (ruleDao.findAll() + ruleDao.findStopped()).map { it.toLegacyDomain() }
        BillsData(
            rules = rules,
            transactions = transactionRepository.findAll(),
            skipped = rules.filter { !it.isDeleted && !it.oneTime }
                .associate { it.id to transactionRepository.findSkippedDueDates(it.id) },
            accounts = accountRepository.findAll().associateBy { it.id },
            categories = categoryRepository.findAll().associateBy { it.id },
            money = moneyContext(),
            zone = timeProvider.getZoneId(),
            occurrences = generator::occurrences,
        )
    }
}
