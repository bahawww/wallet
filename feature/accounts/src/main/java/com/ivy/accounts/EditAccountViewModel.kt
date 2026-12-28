package com.ivy.accounts

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.looksLikeFeeId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.happened
import com.ivy.domain.usecase.account.ChangeAccountCurrencyUseCase
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.legacy.domain.action.account.DeleteAccountUseCase
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.WalletAccountLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ivy.legacy.datamodel.Account as LegacyAccount

@HiltViewModel
internal class EditAccountViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val accountRepository: AccountRepository,
    private val currencyRepository: CurrencyRepository,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val transactionRepository: TransactionRepository,
    private val ruleDao: PlannedPaymentRuleDao,
    private val goalDao: SavingsGoalDao,
    private val templateDao: TransactionTemplateDao,
    private val accountLogic: WalletAccountLogic,
    private val accountCreator: AccountCreator,
    private val openingBalance: OpeningBalanceUseCase,
    private val changeCurrency: ChangeAccountCurrencyUseCase,
    private val deleteAccount: DeleteAccountUseCase,
    private val sharedPrefs: SharedPrefs,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<EditAccountState, EditAccountEvent>() {
    private var state by mutableStateOf(
        EditAccountState(
            isLoading = true,
            stored = null,
            others = persistentListOf(),
            baseCurrency = "",
            rates = persistentMapOf(),
            losses = Losses(transactions = 0, subscriptions = 0, goals = 0, templates = 0),
            isWaiting = false,
            done = null,
            failed = null,
        )
    )
    private var isStarted = false
    private var isWorking = false

    /** Also for an account without a balance in the form: what its transactions add up to. */
    private var balance = 0.0

    @Composable
    override fun uiState(): EditAccountState = state

    override fun onEvent(event: EditAccountEvent) {
        when (event) {
            is EditAccountEvent.Start -> start(event.accountId)
            is EditAccountEvent.Save -> work(event) { save(event.draft) }
            EditAccountEvent.Delete -> work(event) { delete() }
            EditAccountEvent.FailureShown -> state = state.copy(failed = null)
        }
    }

    private fun start(accountId: UUID?) {
        if (isStarted) return
        isStarted = true
        viewModelScope.launch {
            state = withContext(Dispatchers.Default) { load(accountId) }
        }
    }

    /** One save or delete at a time: a second tap must not make a second account. */
    private fun work(event: EditAccountEvent, block: suspend () -> EditAccountDone) {
        if (isWorking || state.done != null) return
        isWorking = true
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.Default) { block() } }
                .onSuccess { state = state.copy(done = it, isWaiting = false) }
                .onFailure { state = state.copy(failed = event, isWaiting = false) }
            isWorking = false
        }
    }

    private suspend fun load(accountId: UUID?): EditAccountState {
        val accounts = accountRepository.findAll()
        val base = currencyRepository.getBaseCurrency()
        val rates = exchangeRatesRepository.findAll().first()
            .filter { it.baseCurrency == base }
            .associate { it.currency.code to it.rate.value }
        val account = accounts.firstOrNull { it.id.value == accountId }
        return state.copy(
            isLoading = false,
            stored = account?.let { stored(it) },
            others = accounts.filter { it.id.value != accountId }
                .map { it.name.value to it.color.value }
                .toImmutableList(),
            baseCurrency = base.code,
            rates = rates.toImmutableMap(),
            losses = account?.let { losses(it.id) } ?: state.losses,
        )
    }

    private suspend fun stored(account: Account): StoredAccount {
        balance = accountLogic.calculateAccountBalance(account.toLegacy())
        val isUnfilled = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "")
            .orEmpty()
            .split(",")
            .contains(account.id.value.toString())
        val type = sharedPrefs.getString(typeKey(account.id.value), null)
        return StoredAccount(
            id = account.id.value,
            name = account.name.value,
            color = account.color.value,
            icon = account.icon?.id,
            currency = account.asset.code,
            balance = balance.takeUnless { isUnfilled },
            isInTotal = account.includeInBalance,
            savedType = AccountType.entries.firstOrNull { it.name == type },
        )
    }

    /** Counted as the delete removes them. */
    private suspend fun losses(id: AccountId): Losses {
        val today = timeProvider.localDateNow()
        val all = transactionRepository.findAll().filter {
            it.getFromAccount() == id || it is Transfer && it.toAccount == id
        }
        val happened = all.count { transaction ->
            !transaction.id.looksLikeFeeId() &&
                transaction.happened(today) { with(timeConverter) { it.toLocalDate() } }
        }
        val scheduledTransfers = all.count { it is Transfer && !it.settled }
        return Losses(
            transactions = happened,
            subscriptions = ruleDao.findAll().count { it.accountId == id.value } + scheduledTransfers,
            goals = goalDao.findAll().count { it.accountId == id.value },
            templates = templateDao.findAll()
                .count { it.accountId == id.value || it.toAccountId == id.value },
        )
    }

    private suspend fun save(draft: AccountDraft): EditAccountDone {
        val stored = state.stored
        val id = if (stored == null) create(draft) else update(stored, draft)
        draft.typeToKeep?.let { sharedPrefs.putString(typeKey(id), it.name) }
        return EditAccountDone.Saved(
            id = id,
            isNew = stored == null,
            renamedTo = draft.name.takeIf { draft.isRenamed },
        )
    }

    private suspend fun create(draft: AccountDraft): UUID {
        val data = CreateAccountData(
            name = draft.name,
            currency = draft.currency,
            color = Color(draft.color),
            icon = draft.icon,
            balance = draft.balance ?: 0.0,
            includeBalance = draft.isInTotal,
        )
        return checkNotNull(accountCreator.createAccount(data) {}) { "Not an account: $data" }
    }

    private suspend fun update(stored: StoredAccount, draft: AccountDraft): UUID {
        val old = checkNotNull(accountRepository.findById(AccountId(stored.id)))
        val new = old.copy(
            name = NotBlankTrimmedString.unsafe(draft.name),
            color = ColorInt(draft.color),
            icon = draft.icon?.let { IconAsset.from(it).getOrNull() },
            includeInBalance = draft.isInTotal,
            asset = AssetCode.unsafe(draft.currency),
        )
        val typed = draft.balance.takeIf { it != stored.balance }
        when {
            draft.currency != stored.currency -> convert(old, stored, draft, new)
            typed == null -> accountRepository.save(new)
            stored.balance == null -> {
                accountRepository.save(new)
                openingBalance.setBalance(new, typed.toBigDecimal(), openingTitle())
            }

            else -> accountCreator.editAccount(new.toLegacy(), typed) {}
        }
        return stored.id
    }

    /** Before anything writes the new currency, or nothing is converted. */
    private suspend fun convert(
        old: Account,
        stored: StoredAccount,
        draft: AccountDraft,
        new: Account,
    ) {
        state = state.copy(isWaiting = state.losses.transactions > 0)
        val rate = rateOf(stored.currency, draft.currency, state.baseCurrency, state.rates)
        val amount = draft.balance ?: exchanged(
            amount = balance,
            from = stored.currency,
            to = draft.currency,
            base = state.baseCurrency,
            rates = state.rates,
        ) ?: balance
        changeCurrency(
            account = old,
            new = new.asset,
            rate = rate?.toBigDecimal(),
            balance = amount.toBigDecimal(),
            title = openingTitle(),
        )
        accountRepository.save(new)
    }

    private suspend fun delete(): EditAccountDone {
        val stored = checkNotNull(state.stored)
        deleteAccount(AccountId(stored.id))
        return EditAccountDone.Deleted(stored.id, stored.name)
    }

    private fun openingTitle(): NotBlankTrimmedString =
        NotBlankTrimmedString.unsafe(context.getString(R.string.k3_account_opening))

    private fun typeKey(id: UUID): String = SharedPrefs.ACCOUNT_TYPE_PREFIX + id

    private fun Account.toLegacy(): LegacyAccount = LegacyAccount(
        name = name.value,
        currency = asset.code,
        color = color.value,
        icon = icon?.id,
        includeInBalance = includeInBalance,
        orderNum = orderNum,
        isSynced = false,
        id = id.value,
    )
}
