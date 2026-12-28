package com.ivy.onboarding

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import arrow.core.getOrElse
import arrow.core.toOption
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.domain.usecase.account.AccountBalanceUseCase
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.legacy.domain.action.account.DeleteAccountUseCase
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.ui.R
import com.ivy.ui.kit.KitCardColors
import com.ivy.ui.kit.kitCardColor
import com.ivy.wallet.domain.deprecated.logic.IntroSuggestion
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject

private val EmergencyColor = KitCardColors.first { it.card.toArgb() == 0xFFDCDDE2.toInt() } // kit-ok: intro.md

/** Reads and writes the accounts and categories of the two steps of the intro. */
@Suppress("LongParameterList", "TooManyFunctions")
class IntroStore @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val accountBalance: AccountBalanceUseCase,
    private val exchangeAct: ExchangeAct,
    private val openingBalance: OpeningBalanceUseCase,
    private val deleteAccount: DeleteAccountUseCase,
    private val preload: PreloadDataLogic,
    private val plannedDao: PlannedPaymentRuleDao,
    private val goalDao: SavingsGoalDao,
    private val budgetDao: BudgetDao,
    private val templateDao: TransactionTemplateDao,
    private val loanDao: LoanDao,
    private val accountWriter: WriteAccountDao,
    private val categoryWriter: WriteCategoryDao,
    private val accountMapper: AccountMapper,
    private val categoryMapper: CategoryMapper,
    private val databaseTransaction: DatabaseTransaction,
    private val sharedPrefs: SharedPrefs,
    private val dataObserver: DataObserver,
    @ApplicationContext
    private val context: Context,
) {
    suspend fun currency(): String = preload.ensureSettings().currency

    /** Every account there is, and the suggestions that there is none of. */
    suspend fun accounts(currency: String): List<IntroAccount> = withContext(Dispatchers.IO) {
        val saved = accountRepository.findAll()
        val used = usedAccounts(transactionRepository.findAll())
        val existing = saved.map { account -> existing(account, currency, account.id.value in used) }
        val byKind = IntroKind.entries.associateWith { kind ->
            existing.firstOrNull { it.name.equals(nameOf(kind), ignoreCase = true) }
        }
        val taken = byKind.values.mapNotNull { it?.id }.toSet()
        val suggestions = byKind.map { (kind, found) ->
            found?.copy(key = kind.name, kind = kind)
                ?: suggested(kind, currency, isPicked = saved.isEmpty() && kind == IntroKind.Cash)
        }
        suggestions + existing.filter { it.id !in taken }
    }

    private suspend fun existing(account: Account, currency: String, isUsed: Boolean): IntroAccount {
        val own = accountBalance.calculate(account.id, account.asset).balance.getOrNull()
        return IntroAccount(
            key = account.id.value.toString(),
            id = account.id.value,
            name = account.name.value,
            color = account.color.value,
            icon = account.icon?.id,
            currency = account.asset.code,
            orderNum = account.orderNum,
            kind = null,
            isPicked = true,
            isNew = false,
            isUsed = isUsed,
            isInTotal = account.includeInBalance,
            balance = own?.amount?.value ?: 0.0,
            typed = null,
            rate = rate(account.asset.code, currency),
        )
    }

    private fun suggested(kind: IntroKind, currency: String, isPicked: Boolean): IntroAccount {
        val name = nameOf(kind)
        val color = if (kind == IntroKind.Emergency) EmergencyColor else kitCardColor(name, 0)
        return IntroAccount(
            key = kind.name,
            id = UUID.randomUUID(),
            name = name,
            color = color.card.toArgb(),
            icon = kind.icon,
            currency = currency,
            orderNum = 0.0,
            kind = kind,
            isPicked = isPicked,
            isNew = true,
            isUsed = false,
            isInTotal = true,
            balance = 0.0,
            typed = null,
            rate = 1.0,
        )
    }

    private fun nameOf(kind: IntroKind): String = kind.plainName ?: context.getString(requireNotNull(kind.label))

    private suspend fun rate(from: String, to: String): Double? = if (from == to) {
        1.0
    } else {
        exchangeAct(
            ExchangeAct.Input(ExchangeData(baseCurrency = to, fromCurrency = from.toOption()), BigDecimal.ONE)
        ).map { it.toDouble() }.getOrElse { null }
    }

    /** An account with entries, rules, goals, templates or loans cannot be taken away here. */
    private suspend fun usedAccounts(transactions: List<Transaction>): Set<UUID> {
        val entries = transactions.flatMap {
            when (it) {
                is Expense -> listOf(it.account.value)
                is Income -> listOf(it.account.value)
                is Transfer -> listOf(it.fromAccount.value, it.toAccount.value)
            }
        }
        val templates = templateDao.findAll().flatMap { listOfNotNull(it.accountId, it.toAccountId) }
        return (
            entries + templates +
                plannedDao.findAll().map { it.accountId } +
                goalDao.findAll().map { it.accountId } +
                loanDao.findAll().mapNotNull { it.accountId }
            ).toSet()
    }

    /** The saved ones are chosen; the first six suggestions too when there is none at all. */
    suspend fun categories(): List<IntroCategory> = withContext(Dispatchers.IO) {
        val saved = categoryRepository.findAll()
        val transactions = transactionRepository.findAll()
        val used = transactions.mapNotNull { it.category?.value }.toSet() +
            plannedDao.findAll().mapNotNull { it.categoryId } +
            templateDao.findAll().mapNotNull { it.categoryId }
        val budgets = budgetDao.findAll().joinToString { it.categoryIdsSerialized.orEmpty() }
        val existing = saved.map {
            val isUsed = it.id.value in used || budgets.contains(it.id.value.toString())
            existing(it, isUsed)
        }
        val taken = mutableSetOf<UUID>()
        val suggestions = IntroSuggestion.entries.mapIndexed { index, suggestion ->
            val name = context.getString(suggestion.label)
            val found = existing.firstOrNull { it.id !in taken && it.name.equals(name, ignoreCase = true) }
            if (found != null) taken += found.id
            found?.copy(key = suggestion.name, suggestion = suggestion)
                ?: IntroCategory(
                    key = suggestion.name,
                    id = UUID.randomUUID(),
                    name = name,
                    icon = suggestion.icon,
                    type = suggestion.type,
                    suggestion = suggestion,
                    isPicked = saved.isEmpty() && index < IntroSuggestion.Chosen,
                    isNew = true,
                    isChanged = false,
                    isUsed = false,
                )
        }
        suggestions + existing.filter { it.id !in taken }
    }

    private fun existing(category: Category, isUsed: Boolean): IntroCategory = IntroCategory(
        key = category.id.value.toString(),
        id = category.id.value,
        name = category.name.value,
        icon = category.icon?.id,
        type = category.type,
        suggestion = null,
        isPicked = true,
        isNew = false,
        isChanged = false,
        isUsed = isUsed,
    )

    /** "Selesai", all of it in one transaction of the database. */
    suspend fun save(accounts: List<IntroAccount>, categories: List<IntroCategory>): Unit =
        withContext(Dispatchers.IO) {
            val savedAccounts = accountRepository.findAll().associateBy { it.id.value }
            val savedCategories = categoryRepository.findAll().associateBy { it.id.value }
            val title = NotBlankTrimmedString.unsafe(context.getString(R.string.k3_account_opening))
            databaseTransaction.run {
                saveAccounts(accounts, savedAccounts, title)
                saveCategories(categories, savedCategories)
            }
            accountRepository.invalidateMemo()
            categoryRepository.invalidateMemo()
            markBalances(accounts)
            dataObserver.post(DataWriteEvent.AllDataChange)
        }

    private suspend fun saveAccounts(
        accounts: List<IntroAccount>,
        saved: Map<UUID, Account>,
        title: NotBlankTrimmedString,
    ) {
        // Nothing chosen: what is there stays
        if (accounts.none { it.isPicked }) return
        var last = saved.values.maxOfOrNull { it.orderNum } ?: -1.0
        accounts.filter { it.isPicked }.forEach { item ->
            val account = saved[item.id] ?: newAccount(item, ++last).also {
                accountWriter.save(with(accountMapper) { it.toEntity() })
            }
            if (item.typed != null) {
                val delta = BigDecimal.valueOf(item.typed) - BigDecimal.valueOf(item.balance)
                openingBalance.add(account, delta, title)
            }
        }
        accounts.filter { !it.isPicked && !it.isUsed && it.id in saved }.forEach {
            transactionRepository.deleteAllByAccountId(AccountId(it.id))
            accountWriter.deleteById(it.id)
        }
    }

    private fun newAccount(item: IntroAccount, orderNum: Double): Account = Account(
        id = AccountId(item.id),
        name = NotBlankTrimmedString.unsafe(item.name),
        asset = AssetCode.unsafe(item.currency),
        color = ColorInt(item.color),
        icon = item.icon?.let(IconAsset::from)?.getOrNull(),
        includeInBalance = true,
        orderNum = orderNum,
    )

    private suspend fun saveCategories(categories: List<IntroCategory>, saved: Map<UUID, Category>) {
        if (categories.none { it.isPicked }) return
        var last = saved.values.maxOfOrNull { it.orderNum } ?: -1.0
        categories.forEach { item ->
            val old = saved[item.id]
            when {
                !item.isPicked && !item.isUsed && old != null -> categoryWriter.deleteById(item.id)
                item.isPicked && old == null -> write(item, orderNum = ++last)
                item.isChanged && old != null -> write(item, old.orderNum, old.color.value)
            }
        }
    }

    private suspend fun write(item: IntroCategory, orderNum: Double, color: Int = IntroSuggestion.Color) {
        val category = Category(
            id = CategoryId(item.id),
            name = NotBlankTrimmedString.unsafe(item.name),
            color = ColorInt(color),
            icon = item.icon?.let(IconAsset::from)?.getOrNull(),
            orderNum = orderNum,
            type = item.type ?: TransactionType.EXPENSE.takeIf { item.isNew },
        )
        categoryWriter.save(with(categoryMapper) { category.toEntity() })
    }

    /** A new account without a typed balance still asks for one. */
    private fun markBalances(accounts: List<IntroAccount>) {
        val without = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .filter { it.isNotEmpty() }
            .toMutableSet()
        accounts.filter { it.isPicked }.forEach {
            if (it.typed != null) {
                without -= it.id.toString()
            } else if (it.isNew) {
                without += it.id.toString()
            }
        }
        sharedPrefs.putString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, without.joinToString(","))
    }

    /** Back from the accounts: the ones that were made here go again. */
    suspend fun delete(accounts: Set<UUID>): Unit = withContext(Dispatchers.IO) {
        accounts.forEach { deleteAccount(AccountId(it)) }
    }
}
