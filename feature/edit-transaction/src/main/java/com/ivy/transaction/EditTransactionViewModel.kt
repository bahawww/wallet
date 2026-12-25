package com.ivy.transaction

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.Toaster
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction as DomainTransaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.looksLikeFeeId
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TagMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.features.Features
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.data.EditTransactionDisplayLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.legacy.utils.computationThread
import com.ivy.legacy.utils.ioThread
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.ui.time.impl.DateTimePicker
import com.ivy.wallet.domain.action.account.AccountByIdAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.TrnByIdAct
import com.ivy.wallet.domain.data.CustomExchangeRateState
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.SmartTitleSuggestionsLogic
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LoanTransactionsLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/** The rest is in the search. */
private const val OthersLimit = 5

private data class EntryStart(
    val title: String? = null,
    val description: String? = null,
    val fee: PositiveDouble? = null,
)

/** What the new entry of the [screen] starts with. By reference, see [EditTransactionViewModel.start]. */
private class EntryCopy(
    val screen: EditTransactionScreen,
    val transaction: Transaction,
    val fee: PositiveDouble?,
    val tags: ImmutableList<TagId>,
)

@Suppress("LargeClass")
@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class EditTransactionViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val toaster: Toaster,
    private val loanDao: LoanDao,
    private val settingsDao: SettingsDao,
    private val nav: Navigation,
    private val sharedPrefs: SharedPrefs,
    private val exchangeRatesLogic: ExchangeRatesLogic,
    private val categoryCreator: CategoryCreator,
    private val accountCreator: AccountCreator,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val smartTitleSuggestionsLogic: SmartTitleSuggestionsLogic,
    private val loanTransactionsLogic: LoanTransactionsLogic,
    private val accountsAct: AccountsAct,
    private val categoryRepository: CategoryRepository,
    private val trnByIdAct: TrnByIdAct,
    private val accountByIdAct: AccountByIdAct,
    private val transactionRepo: TransactionRepository,
    private val transactionDao: TransactionDao,
    private val transactionMapper: TransactionMapper,
    private val transactionFee: TransactionFeeUseCase,
    private val templates: TemplatesUseCase,
    private val tagRepository: TagRepository,
    private val tagMapper: TagMapper,
    private val features: Features,
    private val timeConverter: TimeConverter,
    private val timeProvider: TimeProvider,
    private val dateTimePicker: DateTimePicker,
) : ComposeViewModel<EditTransactionViewState, EditTransactionViewEvent>() {

    private var transactionType by mutableStateOf(TransactionType.EXPENSE)
    private var title by mutableStateOf<String?>(null)
    private var titleSuggestions by mutableStateOf(persistentSetOf<String>())
    private var currency by mutableStateOf("")
    private var description by mutableStateOf<String?>(null)
    private var dateTime by mutableStateOf<Instant?>(null)
    private var dueDate by mutableStateOf<Instant?>(null)
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var categories by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var tags by mutableStateOf<ImmutableList<Tag>>(persistentListOf())
    private var transactionAssociatedTags by mutableStateOf<ImmutableList<TagId>>(persistentListOf())
    private var account by mutableStateOf<Account?>(null)
    private var toAccount by mutableStateOf<Account?>(null)
    private var category by mutableStateOf<Category?>(null)
    private var amount by mutableDoubleStateOf(0.0)

    // Kept but not shown while the account has another currency, see shownFee()
    private var fee by mutableStateOf<PositiveDouble?>(null)
    private var feeCurrency by mutableStateOf("")

    // Only a fee that was removed here is deleted, not one that is just not shown
    private var isFeeRemoved = false

    // The user can edit the fee itself, so it is written only after a change here that concerns it
    private var isFeeAffected = false
    private var displayLoanHelper by mutableStateOf(EditTransactionDisplayLoan())

    private var others by mutableStateOf<ImmutableList<OtherEntry>>(persistentListOf())
    private var templateList by mutableStateOf<ImmutableList<Template>>(persistentListOf())

    // What a new entry had before the user changed anything
    private var start = EntryStart()

    // Not saved yet, so the screen that it belongs to can still be left without a trace
    private var copy: EntryCopy? = null

    private var paidHistory: Instant? = null

    // This is used to when the transaction is associated with a loan/loan record,
    // used to indicate the background updating of loan/loanRecord data
    private var backgroundProcessingStarted by mutableStateOf(false)

    private var customExchangeRateState by mutableStateOf(CustomExchangeRateState())

    private var loadedTransaction: Transaction? = null
    private var editMode = false

    // Used for optimising in updating all loan/loanRecords
    private var accountsChanged = false

    private var baseUserCurrency by mutableStateOf("")
    private var tagSearchJob: Job? = null
    private var suggestionsJob: Job? = null

    // Saves run one by one, in the order of the edits
    private val saveMutex = Mutex()

    // A save that still waits must not bring the entry or its fee back
    private var deletedId: UUID? = null
    private val tagSearchDebounceTimeInMills: Long = 500

    // By reference: a new entry is equal to the previous one, and would not be stored
    private var screen by mutableStateOf<EditTransactionScreen?>(null, referentialEqualityPolicy())
    private var loadJob: Job? = null
    private var isLoading by mutableStateOf(true)

    // A second tap must not save, copy or go back twice
    private var isClosing = false

    /** False while the state is still, or already, that of another entry. */
    fun isShowing(screen: EditTransactionScreen): Boolean = this.screen === screen

    fun start(screen: EditTransactionScreen) {
        // The activity is recreated on rotation, and what was entered must stay
        if (this.screen === screen) return
        val copy = copy?.takeIf { it.screen === screen }
        if (copy == null) this.copy = null
        this.screen = screen
        isLoading = true
        isClosing = false
        if (deletedId == screen.initialTransactionId) deletedId = null

        // A slower load of the previous entry must not end up on this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            editMode = screen.initialTransactionId != null
            if (!editMode) {
                transactionType = screen.type
                amount = copy?.transaction?.amount?.toDouble() ?: 0.0
            }

            baseUserCurrency = baseCurrency()

            val tagList = async { getAllTags() }

            val getAccounts = accountsAct(Unit)
            if (getAccounts.isEmpty()) {
                isClosing = true
                closeScreen()
                toaster.show(R.string.no_accounts)
                return@launch
            }
            accounts = getAccounts

            categories = sortCategories()

            reset()

            loadedTransaction = copy?.transaction ?: screen.initialTransactionId?.let {
                trnByIdAct(it)
            } ?: Transaction(
                accountId = defaultAccountId(
                    screen = screen,
                    accounts = getAccounts
                ),
                categoryId = screen.categoryId,
                type = screen.type,
                amount = BigDecimal.ZERO,
                toAmount = BigDecimal.ZERO
            )

            tags = tagList.await()
            transactionAssociatedTags = copy?.tags
                ?: tagRepository.findByAssociatedId(AssociationId(loadedTransaction().id)).map(Tag::id)
                    .toImmutableList()
            display(loadedTransaction!!)
            fee = copy?.fee ?: screen.initialTransactionId?.let {
                transactionFee.find(TransactionId(it))
            }
            feeCurrency = currencyOf(account)
            // The entry that it is copied from keeps its own fee
            isFeeAffected = copy?.fee != null
            start = EntryStart(title, description, fee)
            others = if (editMode) findOthers(title) else persistentListOf()
            isLoading = false
            updateTitleSuggestions()
            if (!editMode) loadTemplates()
        }
    }

    @Composable
    override fun uiState(): EditTransactionViewState {
        return EditTransactionViewState(
            isLoading = isLoading,
            transactionType = getTransactionType(),
            title = getTitle(),
            titleSuggestions = getTitleSuggestions(),
            currency = getCurrency(),
            baseCurrency = getBaseCurrency(),
            description = getDescription(),
            dateTime = getDateTime(),
            dueDate = getDueDate(),
            accounts = getAccounts(),
            categories = getCategories(),
            account = getAccount(),
            toAccount = getToAccount(),
            category = getCategory(),
            amount = getAmount(),
            fee = getFee(),
            canHaveFee = canHaveFee(),
            hasUnsavedInput = hasUnsavedInput(),
            others = getOthers(),
            templates = getTemplates(),
            displayLoanHelper = getDisplayLoanHelper(),
            backgroundProcessingStarted = getBackgroundProcessingStarted(),
            customExchangeRateState = getCustomExchangeRateState(),
            tags = getTags(),
            transactionAssociatedTags = getTransactionAssociatedTags()
        )
    }

    @Composable
    private fun getTransactionType(): TransactionType {
        return transactionType
    }

    @Composable
    private fun getTitle(): String? {
        return title
    }

    @Composable
    private fun getTitleSuggestions(): ImmutableSet<String> {
        return if (features.showTitleSuggestions.asEnabledState()) {
            titleSuggestions
        } else {
            persistentSetOf()
        }
    }

    @Composable
    private fun getCurrency(): String {
        return currency
    }

    @Composable
    private fun getBaseCurrency(): String {
        return baseUserCurrency
    }

    @Composable
    private fun getDescription(): String? {
        return description
    }

    @Composable
    private fun getDateTime(): Instant? {
        return dateTime
    }

    @Composable
    private fun getDueDate(): Instant? {
        return dueDate
    }

    @Composable
    private fun getAccounts(): ImmutableList<Account> {
        return accounts
    }

    @Composable
    private fun getCategories(): ImmutableList<Category> {
        return categories
    }

    @Composable
    private fun getAccount(): Account? {
        return account
    }

    @Composable
    private fun getToAccount(): Account? {
        return toAccount
    }

    @Composable
    private fun getCategory(): Category? {
        return category
    }

    @Composable
    private fun getAmount(): Double {
        return amount
    }

    @Composable
    private fun getFee(): Double? {
        return shownFee()?.value
    }

    @Composable
    private fun hasUnsavedInput(): Boolean {
        val isTitleNew = !title.isNullOrBlank() && title != start.title
        val isNoteNew = !description.isNullOrBlank() && description != start.description
        return isTitleNew || isNoteNew || (fee != null && fee != start.fee)
    }

    @Composable
    private fun getOthers(): ImmutableList<OtherEntry> {
        return others
    }

    @Composable
    private fun getTemplates(): ImmutableList<Template> {
        return templateList
    }

    @Composable
    private fun getDisplayLoanHelper(): EditTransactionDisplayLoan {
        return displayLoanHelper
    }

    @Composable
    private fun getBackgroundProcessingStarted(): Boolean {
        return backgroundProcessingStarted
    }

    @Composable
    private fun getCustomExchangeRateState(): CustomExchangeRateState {
        return customExchangeRateState
    }

    @Composable
    private fun getTags(): ImmutableList<Tag> {
        return tags
    }

    @Composable
    private fun getTransactionAssociatedTags(): ImmutableList<TagId> {
        return transactionAssociatedTags
    }

    @Suppress("CyclomaticComplexMethod")
    override fun onEvent(event: EditTransactionViewEvent) {
        if (isLoading && !event.isAllowedWhileLoading()) return
        when (event) {
            is EditTransactionViewEvent.CreateAccount -> createAccount(event.data)
            is EditTransactionViewEvent.CreateCategory -> createCategory(event.data)
            EditTransactionViewEvent.Delete -> closeOnce(::delete)
            EditTransactionViewEvent.Duplicate -> duplicate()
            is EditTransactionViewEvent.FillFromTemplate -> fillFrom(event.template)
            is EditTransactionViewEvent.SaveAsTemplate -> saveAsTemplate(event.amount)
            is EditTransactionViewEvent.EditCategory -> editCategory(event.updatedCategory)
            is EditTransactionViewEvent.OnAccountChanged -> onAccountChanged(event.newAccount)
            is EditTransactionViewEvent.OnAmountChanged -> onAmountChanged(event.newAmount)
            is EditTransactionViewEvent.OnFeeChanged -> onFeeChanged(event.newFee)
            is EditTransactionViewEvent.OnCategoryChanged -> onCategoryChanged(event.newCategory)
            is EditTransactionViewEvent.OnDescriptionChanged ->
                onDescriptionChanged(event.newDescription)

            EditTransactionViewEvent.OnPayPlannedPayment -> closeIfValid(::onPayPlannedPayment)
            EditTransactionViewEvent.OnChangeDate -> changeDate()
            is EditTransactionViewEvent.OnSetTransactionType ->
                onSetTransactionType(event.newTransactionType)

            is EditTransactionViewEvent.OnTitleChanged -> onTitleChanged(event.newTitle)
            is EditTransactionViewEvent.SuggestTitles -> updateTitleSuggestions(event.title)
            is EditTransactionViewEvent.OnToAccountChanged -> onToAccountChanged(event.newAccount)
            EditTransactionViewEvent.Save -> closeOnce { save() }
            is EditTransactionViewEvent.UpdateExchangeRate -> updateExchangeRate(event.exRate)
            is EditTransactionViewEvent.TagEvent -> handleTagEvent(event)
        }
    }

    private fun EditTransactionViewEvent.isAllowedWhileLoading(): Boolean =
        this is EditTransactionViewEvent.OnAmountChanged ||
                this is EditTransactionViewEvent.OnSetTransactionType

    private fun closeOnce(action: () -> Unit) {
        if (isClosing) return
        isClosing = true
        action()
    }

    private fun closeIfValid(action: () -> Unit) {
        if (validTransaction()) closeOnce(action)
    }

    private fun handleTagEvent(event: EditTransactionViewEvent.TagEvent) {
        when (event) {
            is EditTransactionViewEvent.TagEvent.SaveTag -> onTagSaved(event.name)
            is EditTransactionViewEvent.TagEvent.OnTagSelect -> associateTagToTransaction(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagDeSelect -> removeTagAssociation(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagSearch -> searchTag(event.query)
            is EditTransactionViewEvent.TagEvent.OnTagDelete -> deleteTag(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagEdit -> updateTagInformation(event.newTag)
        }
    }

    private suspend fun defaultAccountId(
        screen: EditTransactionScreen,
        accounts: List<Account>,
    ): UUID {
        if (screen.accountId != null) {
            return screen.accountId!!
        }

        val lastSelectedId = sharedPrefs.getString(
            SharedPrefs.LAST_SELECTED_ACCOUNT_ID,
            null
        )?.let { UUID.fromString(it) }
        if (lastSelectedId != null && ioThread {
                accounts.find {
                    it.id == lastSelectedId
                }
            } != null
        ) {
            // use last selected account
            return lastSelectedId
        }

        return accounts.first().id
    }

    private suspend fun display(transaction: Transaction) {
        title = transaction.title
        dateTime = transaction.dateTime
        description = transaction.description
        dueDate = transaction.dueDate
        paidHistory = transaction.paidFor
        val selectedAccount = accountByIdAct(transaction.accountId) ?: accounts.first()
        account = selectedAccount
        toAccount = transaction.toAccountId?.let {
            accountByIdAct(it)
        }
        category = transaction.categoryId?.let {
            categoryRepository.findById(CategoryId(it))
        }
        // The type and the amount of a new entry can be entered while it loads
        if (editMode) {
            transactionType = transaction.type
            amount = transaction.amount.toDouble()
        }

        updateCurrency(account = selectedAccount)

        customExchangeRateState = if (transaction.toAccountId == null) {
            CustomExchangeRateState()
        } else {
            // BigDecimal division keeps the scale of toAmount, so 8.68 / 160000 would be 0.00
            val exchangeRate = transaction.toAmount.toDouble() / transaction.amount.toDouble()
            val toAccountCurrency =
                accounts.find { acc -> acc.id == transaction.toAccountId }?.currency
            CustomExchangeRateState(
                showCard = toAccountCurrency != account?.currency,
                exchangeRate = exchangeRate,
                convertedAmount = transaction.toAmount.toDouble(),
                toCurrencyCode = toAccountCurrency,
                fromCurrencyCode = currency
            )
        }

        displayLoanHelper = getDisplayLoanHelper(trans = transaction)
    }

    private suspend fun getDisplayLoanHelper(trans: Transaction): EditTransactionDisplayLoan {
        if (trans.loanId == null) {
            return EditTransactionDisplayLoan()
        }

        val loan =
            ioThread { loanDao.findById(trans.loanId!!) } ?: return EditTransactionDisplayLoan()
        val isLoanRecord = trans.loanRecordId != null

        val loanWarningDescription = if (isLoanRecord) {
            context.getString(
                R.string.note_transaction_associated_with_loan_record_of_loan,
                loan.name
            )
        } else {
            context.getString(
                R.string.note_you_are_trying_to_change_the_account_associated_with_the_loan,
                loan.name
            )
        }

        val loanCaption =
            if (isLoanRecord) {
                context.getString(
                    R.string.this_transaction_is_associated_with_loan_record,
                    loan.name
                )
            } else {
                context.getString(
                    R.string.this_transaction_is_associated_with_loan,
                    loan.name
                )
            }

        return EditTransactionDisplayLoan(
            isLoan = true,
            isLoanRecord = isLoanRecord,
            loanCaption = loanCaption,
            loanWarningDescription = loanWarningDescription
        )
    }

    private fun onAmountChanged(newAmount: Double) {
        amount = newAmount
        if (isLoading) return
        loadedTransaction = loadedTransaction().copy(
            amount = newAmount.toBigDecimal()
        )
        // Together with the amount: a save must never store the converted amount of the old number
        customExchangeRateState = if (customExchangeRateState.showCard) {
            customExchangeRateState.copy(
                convertedAmount = customExchangeRateState.exchangeRate * newAmount
            )
        } else {
            CustomExchangeRateState()
        }

        saveIfEditMode()
    }

    private fun canHaveFee(): Boolean {
        // A fee can be opened like any other expense, but does not have a fee of its own
        return screen?.isFee != true && transactionType != TransactionType.INCOME && dueDate == null
    }

    private fun shownFee(): PositiveDouble? = fee?.takeIf { feeCurrency == currencyOf(account) }

    private fun onFeeChanged(newFee: Double) {
        val newValue = PositiveDouble.from(newFee).getOrNull()
        // Confirming an empty field must not delete a fee that is not shown here
        if (!canHaveFee() || newValue == shownFee()) return
        fee = newValue
        feeCurrency = currencyOf(account)
        isFeeRemoved = newValue == null
        isFeeAffected = true

        saveIfEditMode()
    }

    private fun onTitleChanged(newTitle: String?) {
        loadedTransaction = loadedTransaction().copy(
            title = newTitle
        )
        title = newTitle

        saveIfEditMode()

        if (editMode) {
            viewModelScope.launch { others = findOthers(newTitle) }
        }
    }

    /** What else has the name of this entry, such as the earlier visits to the same shop. */
    private suspend fun findOthers(title: String?): ImmutableList<OtherEntry> {
        val name = title?.trim().orEmpty()
        if (name.isEmpty()) return persistentListOf()
        val ownId = loadedTransaction().id
        val accounts = accounts.associateBy(Account::id)
        return ioThread {
            // The query knows wildcards and not every capital letter
            transactionDao.findAllByTitleMatchingPattern(name)
                .filter {
                    it.id != ownId &&
                        it.title?.trim().equals(name, ignoreCase = true) &&
                        !TransactionId(it.id).looksLikeFeeId()
                }
                .mapNotNull { entity ->
                    entity.dateTime?.let { dateTime ->
                        OtherEntry(
                            id = entity.id,
                            type = entity.type,
                            amount = entity.amount,
                            currency = currencyOf(accounts[entity.accountId]),
                            dateTime = dateTime
                        )
                    }
                }
                .sortedByDescending(OtherEntry::dateTime)
                .take(OthersLimit)
        }.toImmutableList()
    }

    private fun onDescriptionChanged(newDescription: String?) {
        loadedTransaction = loadedTransaction().copy(
            description = newDescription
        )
        description = newDescription

        saveIfEditMode()
    }

    private fun onAccountChanged(newAccount: Account) {
        val isSwap = transactionType == TransactionType.TRANSFER && newAccount.id == toAccount?.id
        changeAccounts(from = newAccount, to = if (isSwap) account else toAccount)
    }

    /** Both at once, so that choosing the other account of a transfer swaps them in one save. */
    private fun changeAccounts(from: Account, to: Account?) {
        viewModelScope.launch {
            loadedTransaction = loadedTransaction().copy(
                accountId = from.id,
                toAccountId = to?.id
            )
            if (from.id != account?.id) isFeeAffected = true
            account = from
            toAccount = to
            // Together with the account, or a fee that comes back shows in the old currency
            currency = currencyOf(from)

            updateCustomExchangeRateState()

            accountsChanged = true

            // update last selected account
            sharedPrefs.putString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, from.id.toString())

            saveIfEditMode()

            updateTitleSuggestions()
        }
    }

    private fun currencyOf(account: Account?): String = account?.currency ?: baseUserCurrency

    private suspend fun updateCurrency(account: Account) {
        currency = account.currency ?: baseCurrency()
    }

    private fun onToAccountChanged(newAccount: Account) {
        val from = account ?: return
        if (newAccount.id != from.id) {
            changeAccounts(from = from, to = newAccount)
        } else {
            // Without a destination there is nothing to swap with
            toAccount?.let { changeAccounts(from = it, to = newAccount) }
        }
    }

    private fun onDueDateChanged(newDueDate: LocalDateTime?) {
        val newDueDateUtc = with(timeConverter) { newDueDate?.toUTC() }
        loadedTransaction = loadedTransaction().copy(
            dueDate = newDueDateUtc
        )
        dueDate = newDueDateUtc

        saveIfEditMode()
    }

    /** The time comes right after the date. A payment that is planned has only a date. */
    private fun changeDate() {
        if (dueDate != null && dateTime == null) {
            dateTimePicker.pickDate(initialDate = dueDate) { onDueDateChanged(it.atTime(LocalTime.NOON)) }
            return
        }
        dateTimePicker.pickDate(
            initialDate = loadedTransaction?.dateTime,
        ) { localDate ->
            val localTime = loadedTransaction().dateTime?.let {
                with(timeConverter) { it.toLocalTime() }
            } ?: timeProvider.localTimeNow()
            loadedTransaction = loadedTransaction().copy(
                date = localDate,
            )
            updateDateTime(localDate.atTime(localTime))
            changeTime()
        }
    }

    private fun changeTime() {
        dateTimePicker.pickTime(
            initialTime = loadedTransaction?.dateTime?.let {
                with(timeConverter) {
                    it.toLocalDateTime()
                }
            }?.toLocalTime()
        ) { localTime ->
            val localDate = loadedTransaction().dateTime?.let {
                with(timeConverter) { it.toLocalDate() }
            } ?: timeProvider.localDateNow()
            loadedTransaction = loadedTransaction().copy(
                time = localTime,
            )
            updateDateTime(localDate.atTime(localTime))
        }
    }

    private fun updateDateTime(newDateTime: LocalDateTime) {
        val newDateTimeUtc = with(timeConverter) { newDateTime.toUTC() }
        loadedTransaction = loadedTransaction().copy(
            dateTime = newDateTimeUtc,
        )
        if (newDateTimeUtc != dateTime) isFeeAffected = true
        dateTime = newDateTimeUtc

        saveIfEditMode()
    }

    private fun onSetTransactionType(newTransactionType: TransactionType) {
        if (screen?.isFee == true) return
        if (newTransactionType != transactionType) isFeeAffected = true
        transactionType = newTransactionType
        if (isLoading) return
        // An expense can have moved to the account that an earlier transfer went to
        if (newTransactionType == TransactionType.TRANSFER && toAccount?.id == account?.id) {
            toAccount = null
        }
        saveIfEditMode()
    }

    private fun onPayPlannedPayment() {
        if (!validTransaction()) return
        viewModelScope.launch {
            plannedPaymentsLogic.payOrGetLegacy(
                transaction = loadedTransaction(),
                syncTransaction = false
            ) { paidTransaction ->
                loadedTransaction = paidTransaction
                paidHistory = paidTransaction.paidFor
                dueDate = paidTransaction.dueDate
                dateTime = paidTransaction.dateTime

                saveIfEditMode(
                    closeScreen = true
                )
            }
        }
    }

    private fun delete() {
        viewModelScope.launch {
            val transaction = loadedTransaction
            deletedId = transaction?.id
            saveMutex.withLock {
                ioThread {
                    transaction?.let {
                        plannedPaymentsLogic.skip(TransactionId(it.id))
                    }
                }
            }
            closeScreen()
        }
    }

    /** Opens a new entry with the same values. It is saved when the user does that. */
    private fun duplicate() {
        if (copy != null || !validTransaction()) return
        val original = currentTransaction()
        val screen = EditTransactionScreen(
            initialTransactionId = null,
            type = transactionType,
            accountId = original.accountId,
            categoryId = original.categoryId
        )
        copy = EntryCopy(
            screen = screen,
            transaction = original.copy(
                id = UUID.randomUUID(),
                dateTime = null,
                date = null,
                time = null,
                dueDate = null,
                paidFor = null,
                recurringRuleId = null,
                loanId = null,
                loanRecordId = null,
            ),
            fee = shownFee().takeIf { canHaveFee() },
            tags = transactionAssociatedTags
        )
        nav.navigateTo(screen)
    }

    /** Takes everything that the [template] has. The date, the tags and the fee stay. */
    private fun fillFrom(template: Template) {
        if (editMode) return
        val entity = template.entity
        viewModelScope.launch {
            transactionType = entity.type
            amount = entity.amount
            val filled = loadedTransaction().copy(
                type = entity.type,
                amount = entity.amount.toBigDecimal(),
                accountId = entity.accountId,
                toAccountId = entity.toAccountId,
                toAmount = (entity.toAmount ?: entity.amount).toBigDecimal(),
                title = entity.title,
                description = entity.description,
                categoryId = entity.categoryId
            )
            loadedTransaction = filled
            start = start.copy(title = entity.title, description = entity.description)
            display(filled)
            updateTitleSuggestions()
        }
    }

    /** The template holds what is entered again each time: no date, loan, planned payment or fee. */
    @Suppress("TooGenericExceptionCaught")
    private fun saveAsTemplate(amount: Double) {
        val accountId = account?.id
        if (!validTransaction(amount) || accountId == null) return
        val isTransfer = transactionType == TransactionType.TRANSFER
        val received = receivedAmount(amount)?.takeIf { isTransfer }
        if (isTransfer && currencyOf(account) != currencyOf(toAccount) && (received ?: 0.0) <= 0.0) {
            // The rate of accounts that were just chosen is still being looked up
            viewModelScope.launch { toaster.show(R.string.template_save_failed) }
            return
        }
        val template = TransactionTemplateEntity(
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            type = transactionType,
            amount = amount,
            accountId = accountId,
            toAccountId = toAccount?.id?.takeIf { isTransfer },
            toAmount = received,
            categoryId = category?.id?.value,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            id = UUID.randomUUID(),
        )
        val savedMessage = if (canHaveFee() && shownFee() != null) {
            R.string.template_saved_without_fee
        } else {
            R.string.template_saved
        }
        viewModelScope.launch {
            val message = try {
                if (templates.add(template)) savedMessage else R.string.template_exists
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Cannot save a template")
                R.string.template_save_failed
            }
            toaster.show(message)
            if (!editMode) loadTemplates()
        }
    }

    private suspend fun loadTemplates() {
        templateList = ioThread { templates.findAll() }.toImmutableList()
    }

    /** Null in one currency, where a transfer arrives in full. */
    private fun receivedAmount(sent: Double): Double? = with(customExchangeRateState) {
        when {
            !showCard -> null
            sent == amount -> convertedAmount
            else -> exchangeRate * sent
        }
    }

    private fun createCategory(data: CreateCategoryData) {
        viewModelScope.launch {
            categoryCreator.createCategory(data) {
                categories = sortCategories()

                // Select the newly created category
                onCategoryChanged(it)
            }
        }
    }

    private fun onCategoryChanged(newCategory: Category?) {
        loadedTransaction = loadedTransaction().copy(
            categoryId = newCategory?.id?.value
        )
        category = newCategory

        saveIfEditMode()

        updateTitleSuggestions()
    }

    private fun updateTitleSuggestions(title: String? = loadedTransaction().title) {
        // The suggestions of an older text must not replace the newer ones
        suggestionsJob?.cancel()
        suggestionsJob = viewModelScope.launch {
            titleSuggestions = ioThread {
                smartTitleSuggestionsLogic.suggest(
                    title = title,
                    categoryId = category?.id?.value,
                    accountId = account?.id
                )
            }.toPersistentSet()
        }
    }

    private fun editCategory(updatedCategory: Category) {
        viewModelScope.launch {
            categoryCreator.editCategory(updatedCategory) {
                categories = sortCategories()
                if (category?.id == it.id) category = it
            }
        }
    }

    private fun createAccount(data: CreateAccountData) {
        viewModelScope.launch {
            accountCreator.createAccount(data) {
                accounts = accountsAct(Unit)
            }
        }
    }

    private fun save(closeScreen: Boolean = true) {
        if (!validTransaction()) {
            isClosing = false
            return
        }

        viewModelScope.launch {
            saveInternal(closeScreen = closeScreen)
        }
    }

    private fun currentTransaction(): Transaction {
        val amount = amount.toBigDecimal()
        return loadedTransaction().copy(
            accountId = account?.id ?: error("no accountId"),
            toAccountId = toAccount?.id,
            toAmount = customExchangeRateState.convertedAmount?.toBigDecimal()
                ?: amount,
            title = title?.trim(),
            description = description?.trim(),
            amount = amount,
            type = typeToStore(),
            dueDate = dueDate,
            paidFor = paidHistory,
            dateTime = when {
                loadedTransaction().dateTime == null &&
                        dueDate == null -> {
                    timeProvider.utcNow()
                }

                else -> loadedTransaction().dateTime
            },
            categoryId = category?.id?.value,
            isSynced = false
        )
    }

    /** What becomes a transfer stays what it is stored as until it has a destination. */
    private fun typeToStore(): TransactionType =
        if (hasNotChosenAccountToTransfer()) loadedTransaction().type else transactionType

    private suspend fun storeFee(parent: DomainTransaction, fee: PositiveDouble?) {
        transactionFee.set(
            parent = parent,
            fee = fee,
            label = NotBlankTrimmedString.unsafe(context.getString(R.string.admin_fee))
        )
    }

    private suspend fun saveInternal(closeScreen: Boolean) {
        // A late save of the previous entry must not store the half of this one that is loaded
        if (isLoading) return
        try {
            // Another transaction can open before this save ends, so read the state now
            val transaction = currentTransaction()
            loadedTransaction = transaction
            val storesFee = isFeeAffected && (fee != null || isFeeRemoved) && !hasNotChosenAccountToTransfer()
            val fee = shownFee()
            val accountsChanged = accountsChanged
            this.accountsChanged = false
            val newEntryTags = if (editMode) emptyList() else transactionAssociatedTags

            saveMutex.withLock {
                if (transaction.id == deletedId) return@withLock
                ioThread {
                    if (transaction.loanId != null) {
                        loanTransactionsLogic.updateAssociatedLoanData(
                            transaction,
                            onBackgroundProcessingStart = {
                                backgroundProcessingStarted = true
                            },
                            onBackgroundProcessingEnd = {
                                backgroundProcessingStarted = false
                            },
                            accountsChanged = accountsChanged
                        )
                    }

                    transaction.toDomain(transactionMapper)?.let {
                        val associatedId = AssociationId(transaction.id)
                        newEntryTags.forEach { tagId ->
                            tagRepository.associateTagToEntity(associatedId, tagId)
                        }
                        transactionRepo.save(it)
                        if (storesFee) storeFee(it, fee)
                    }

                    refreshWidget(WalletBalanceWidgetReceiver::class.java)
                }
            }

            if (closeScreen) {
                closeScreen()
            }
        } catch (e: Exception) {
            isClosing = false
            e.printStackTrace()
        }
    }

    private suspend fun baseCurrency(): String = ioThread { settingsDao.findFirst().currency }

    private fun isOpen() = nav.currentScreen is EditTransactionScreen

    private fun closeScreen() {
        // A slow save of an entry that was already left must not close the next one
        if (!isClosing || !isOpen()) return
        if (nav.backStackEmpty()) {
            nav.resetBackStack()
            nav.navigateTo(MainScreen)
        } else {
            nav.back()
        }
    }

    // Comment for push
    @Suppress("ReturnCount")
    private fun validTransaction(amount: Double = this.amount): Boolean {
        if (hasChosenSameSourceAndDestinationAccountToTransfer()) {
            viewModelScope.launch {
                toaster.show(R.string.msg_source_account_destination_account_same_for_transfer)
            }
            return false
        }
        if (hasNotChosenAccountToTransfer()) {
            viewModelScope.launch {
                toaster.show(R.string.msg_select_account_to_transfer)
            }
            return false
        }

        if (amount == 0.0) {
            return false
        }

        return true
    }

    private fun hasNotChosenAccountToTransfer(): Boolean {
        return transactionType == TransactionType.TRANSFER && toAccount == null
    }

    private fun hasChosenSameSourceAndDestinationAccountToTransfer(): Boolean {
        return transactionType == TransactionType.TRANSFER && toAccount == account
    }

    private fun reset() {
        loadedTransaction = null

        title = null
        description = null
        dueDate = null
        category = null
        fee = null
        isFeeRemoved = false
        isFeeAffected = false
        accountsChanged = false
        suggestionsJob?.cancel()
        titleSuggestions = persistentSetOf()
    }

    private fun loadedTransaction() = loadedTransaction ?: error("Loaded transaction is null")

    private fun updateExchangeRate(exRate: Double?) {
        viewModelScope.launch {
            updateCustomExchangeRateState(exchangeRate = exRate, resetRate = exRate == null)
            saveIfEditMode()
        }
    }

    private suspend fun updateCustomExchangeRateState(
        exchangeRate: Double? = null,
        resetRate: Boolean = false
    ) {
        computationThread {
            val toAcc = toAccount
            val fromAcc = account

            val toAccCurrencyCode = toAcc?.currency ?: baseUserCurrency
            val fromAccCurrencyCode = fromAcc?.currency ?: baseUserCurrency

            if (toAcc == null || fromAcc == null || (toAccCurrencyCode == fromAccCurrencyCode)) {
                customExchangeRateState = CustomExchangeRateState()
                return@computationThread
            }

            val exRate = exchangeRate
                ?: if (isCustomExchangeRateCurrencyCodeMatchingWithSourceAndDestinationAccountCurrencyCode(
                        toAccCurrencyCode = toAccCurrencyCode,
                        fromAccCurrencyCode = fromAccCurrencyCode
                    ) && !resetRate
                ) {
                    customExchangeRateState.exchangeRate
                } else {
                    exchangeRatesLogic.convertAmount(
                        baseCurrency = baseUserCurrency,
                        amount = 1.0,
                        fromCurrency = fromAccCurrencyCode,
                        toCurrency = toAccCurrencyCode
                    )
                }

            customExchangeRateState = CustomExchangeRateState(
                showCard = true,
                toCurrencyCode = toAccCurrencyCode,
                fromCurrencyCode = fromAccCurrencyCode,
                exchangeRate = exRate,
                convertedAmount = exRate * amount
            )
        }
    }

    private fun isCustomExchangeRateCurrencyCodeMatchingWithSourceAndDestinationAccountCurrencyCode(
        toAccCurrencyCode: String,
        fromAccCurrencyCode: String
    ): Boolean {
        return customExchangeRateState.showCard &&
                toAccCurrencyCode == customExchangeRateState.toCurrencyCode &&
                fromAccCurrencyCode == customExchangeRateState.fromCurrencyCode
    }

    private fun saveIfEditMode(closeScreen: Boolean = false) {
        if (!editMode) return
        if (closeScreen || !hasNotChosenAccountToTransfer()) {
            save(closeScreen)
        } else if (amount > 0) {
            // A new transfer has no destination yet: do not complain, and keep the other changes
            viewModelScope.launch { saveInternal(closeScreen = false) }
        }
    }

    private suspend fun getAllTags(): ImmutableList<Tag> =
        tagRepository.findAll().toImmutableList()

    private fun onTagSaved(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            NotBlankTrimmedString.from(name.toLowerCaseLocal())
                .onRight {
                    val tag = with(tagMapper) { createNewTag(name = it) }
                    tagRepository.save(tag)
                    this@EditTransactionViewModel.tags = getAllTags()
                    // It was made for this entry
                    associateTagToTransaction(tag)
                }

            saveIfEditMode()
        }
    }

    private fun associateTagToTransaction(selectedTag: Tag) {
        // A new entry can still be discarded, so its tags are stored when it is saved
        if (!editMode) {
            transactionAssociatedTags =
                (transactionAssociatedTags - selectedTag.id + selectedTag.id).toImmutableList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val associatedId = AssociationId(loadedTransaction().id)
            tagRepository.associateTagToEntity(associatedId, selectedTag.id)
            transactionAssociatedTags =
                tagRepository.findByAssociatedId(associatedId).map(Tag::id).toImmutableList()
        }
    }

    private fun removeTagAssociation(selectedTag: Tag) {
        if (!editMode) {
            transactionAssociatedTags =
                (transactionAssociatedTags - selectedTag.id).toImmutableList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val associatedId = AssociationId(loadedTransaction().id)
            tagRepository.removeTagAssociation(associatedId, selectedTag.id)
            transactionAssociatedTags =
                tagRepository.findByAssociatedId(associatedId).map(Tag::id).toImmutableList()
        }
    }

    private fun searchTag(query: String) {
        tagSearchJob?.cancel()
        tagSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(tagSearchDebounceTimeInMills) // Debounce effect
            NotBlankTrimmedString.from(query.toLowerCaseLocal())
                .onRight {
                    tags =
                        tagRepository.findByText(text = it.value).toImmutableList()
                }
                .onLeft {
                    tags = tagRepository.findAll().toImmutableList()
                }
        }
    }

    private fun deleteTag(selectedTag: Tag) {
        transactionAssociatedTags =
            (transactionAssociatedTags - selectedTag.id).toImmutableList()
        viewModelScope.launch(Dispatchers.IO) {
            tagRepository.deleteById(selectedTag.id)
            tags = tagRepository.findAll().toImmutableList()
        }
    }

    private fun updateTagInformation(newTag: Tag) {
        viewModelScope.launch(Dispatchers.IO) {
            tagRepository.save(newTag)
            tags = tagRepository.findAll().toImmutableList()
        }
    }

    private suspend fun sortCategories(): ImmutableList<Category> {
        val categories = categoryRepository.findAll()
        return if (shouldSortCategoriesAscending()) {
            categories.sortedBy { it.name.value }.toImmutableList()
        } else {
            categories.toImmutableList()
        }
    }

    private suspend fun shouldSortCategoriesAscending(): Boolean {
        return features.sortCategoriesAscending.isEnabled(context)
    }
}
