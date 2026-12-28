package com.ivy.transaction

import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.domain.money.loanSum
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.LoanStep
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.base.model.LoanRecordType
import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.AccountRepository
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction as DomainTransaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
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
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.DeleteTransactionUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.legacy.utils.computationThread
import com.ivy.legacy.utils.ioThread
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Picked
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.action.account.AccountByIdAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.TrnByIdAct
import com.ivy.wallet.domain.data.CustomExchangeRateState
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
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
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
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

/** A shown rate that differs more than this from the one of today was typed. */
private const val RateTolerance = 0.0005

/** A new entry as far as leaving it matters. */
private data class EntryFields(
    val type: TransactionType,
    val account: UUID?,
    val toAccount: UUID?,
    val category: UUID?,
    val amount: Double,
    val title: String?,
    val description: String?,
    val dateTime: Instant?,
    val tags: Set<TagId>,
    val fee: Double?,
    val typedRate: Double?,
)

/** In the place of the account id while there is no account. */
private val NoAccount = UUID(0, 0)

/** What one save writes, so that "Coba lagi" writes the same. */
private class Write(
    val transaction: Transaction,
    val fee: PositiveDouble?,
    val storesFee: Boolean,
    /** Of a new entry. */
    val tags: List<TagId>,
    val accountsChanged: Boolean,
)

@Suppress("LargeClass")
@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class EditTransactionViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val loanDao: LoanDao,
    private val settingsDao: SettingsDao,
    private val nav: Navigation,
    private val sharedPrefs: SharedPrefs,
    private val exchangeRatesLogic: ExchangeRatesLogic,
    private val categoryCreator: CategoryCreator,
    private val accountCreator: AccountCreator,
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
    private val sortedCategories: SortedCategoriesAct,
    private val categoryTypes: CategoryTypesUseCase,
    private val dataObserver: DataObserver,
    private val accountRepository: AccountRepository,
    private val accountOrder: AccountOrder,
    private val ruleDao: PlannedPaymentRuleDao,
    private val deleteTransaction: DeleteTransactionUseCase,
    private val bills: BillsUseCase,
    private val undo: UndoUseCase,
    private val saveLoan: SaveLoanUseCase,
    private val loanRecordDao: LoanRecordDao,
) : ComposeViewModel<EditTransactionViewState, EditTransactionViewEvent>() {

    private var transactionType by mutableStateOf(TransactionType.EXPENSE)
    private var title by mutableStateOf<String?>(null)
    private var titleSuggestions by mutableStateOf(persistentSetOf<String>())
    private var currency by mutableStateOf("")
    private var description by mutableStateOf<String?>(null)
    private var dateTime by mutableStateOf<Instant?>(null)
    private var dueDate by mutableStateOf<Instant?>(null)
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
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

    // Only of a transaction that exists
    private var isGone by mutableStateOf(false)
    private var loan by mutableStateOf<DetailLink?>(null)
    private var subscription by mutableStateOf<DetailLink?>(null)
    private var feeParent by mutableStateOf<DetailLink?>(null)
    private var rateAsk by mutableStateOf<Account?>(null)
    private var notice by mutableStateOf<DetailNotice?>(null)
    private var noticeSerial = 0
    private var failedWrite: Write? = null

    private var others by mutableStateOf<ImmutableList<OtherEntry>>(persistentListOf())
    private var templateList by mutableStateOf<ImmutableList<Template>>(persistentListOf())

    // What a new entry had before the user changed anything, null while it loads
    private var initialFields by mutableStateOf<EntryFields?>(null)

    // Entered while the entry loads, so the load does not replace it
    private var isAmountTyped by mutableStateOf(false)
    private var isTypeChosen = false

    // Only of a new entry
    private var balances by mutableStateOf<ImmutableMap<UUID, Double>?>(null)
    private var names by mutableStateOf<Map<TransactionType, List<NameUse>>>(emptyMap())
    private var tagUses by mutableStateOf<ImmutableMap<UUID, Int>>(persistentMapOf())
    private var order by mutableStateOf<ImmutableList<UUID>>(persistentListOf())
    private var madeTags by mutableStateOf<ImmutableList<TagId>>(persistentListOf())
    private var isRateTyped by mutableStateOf(false)
    private var fill by mutableIntStateOf(0)
    private var strips by mutableStateOf<Map<TransactionType, List<Category>>>(emptyMap())
    private val categoryOfType = mutableMapOf<TransactionType, Category?>()

    private var paidHistory: Instant? = null

    private var customExchangeRateState by mutableStateOf(CustomExchangeRateState())

    private var loadedTransaction: Transaction? = null
    private var editMode = false

    // Used for optimising in updating all loan/loanRecords
    private var accountsChanged = false

    private var loanMove by mutableStateOf<LoanMoveAsk?>(null)
    private var isLoanMoving by mutableStateOf(false)

    private var baseUserCurrency by mutableStateOf("")
    private var tagSearchJob: Job? = null
    private var historyJob: Job? = null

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
        if (this.screen === screen) {
            // Back from another page, which can have changed what is shown
            if (editMode && !isLoading) reload(screen)
            return
        }
        this.screen = screen
        isLoading = true
        isClosing = false
        if (deletedId == screen.initialTransactionId) deletedId = null

        // A slower load of the previous entry must not end up on this one
        loadJob?.cancel()
        historyJob?.cancel()
        editMode = screen.initialTransactionId != null
        initialFields = null
        isAmountTyped = false
        isTypeChosen = false
        isGone = false
        rateAsk = null
        loanMove = null
        notice = null
        if (!editMode) {
            transactionType = screen.type
            amount = screen.amount ?: 0.0
            balances = null
        }
        loadJob = viewModelScope.launch {
            baseUserCurrency = baseCurrency()

            val tagList = async { getAllTags() }

            accounts = accountsAct(Unit)
            reset()
            tags = tagList.await()

            val id = screen.initialTransactionId
            if (id == null) {
                loadNew(screen)
            } else if (!loadExisting(screen, id)) {
                return@launch
            }
            isLoading = false
            loadHistory()
            // The page doesn't wait for the rate of today
            if (editMode) isRateTyped = isOwnRate() else loadTemplates()
        }
    }

    /** Reads again what is stored, after what is still being saved. What shows stays meanwhile. */
    private fun reload(screen: EditTransactionScreen) {
        val id = screen.initialTransactionId ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            saveMutex.withLock {}
            accounts = accountsAct(Unit)
            tags = getAllTags()
            isFeeRemoved = false
            isFeeAffected = false
            accountsChanged = false
            if (!loadExisting(screen, id)) return@launch
            loadHistory()
            isRateTyped = isOwnRate()
        }
    }

    /** False: there is nothing to show here, the page closes or makes way for another one. */
    private suspend fun loadExisting(screen: EditTransactionScreen, id: UUID): Boolean {
        val stored = trnByIdAct(id)?.takeUnless { ioThread { transactionDao.findById(id) }?.isDeleted == true }
        if (stored == null) isGone = true
        if (stored == null || openSchedule(screen, stored)) return false

        loadStrips()
        loadedTransaction = stored
        transactionAssociatedTags =
            tagRepository.findByAssociatedId(AssociationId(stored.id)).map(Tag::id)
                .toImmutableList()
        display(stored)
        fee = transactionFee.find(TransactionId(id))
        feeCurrency = currencyOf(account)
        others = findOthers(title)
        loadLinks(stored)
        return true
    }

    /** A planned payment that is not paid yet and has its schedule is shown on the page of that. */
    private suspend fun openSchedule(screen: EditTransactionScreen, transaction: Transaction): Boolean {
        val isPlanned = transaction.dueDate != null && transaction.dateTime == null
        val rule = transaction.recurringRuleId.takeIf { isPlanned }?.let { ioThread { ruleDao.findById(it) } }
        if (rule != null && nav.currentScreen === screen) {
            nav.navigateTo(EditPlannedScreen(plannedPaymentRuleId = rule.id, type = transaction.type))
            nav.forget { it === screen }
        }
        return rule != null
    }

    /** What the transaction belongs to: a debt, a subscription, or what the fee was paid for. */
    private suspend fun loadLinks(transaction: Transaction) {
        loan = transaction.loanId?.let { id -> ioThread { loanDao.findById(id) } }?.let {
            DetailLink(id = it.id, name = it.name, type = transaction.type)
        }
        subscription = transaction.recurringRuleId?.let { id -> ioThread { ruleDao.findById(id) } }?.let {
            val name = it.title?.takeIf(String::isNotBlank) ?: category?.name?.value
            DetailLink(id = it.id, name = name, type = it.type)
        }
        feeParent = findFeeParent(transaction)
    }

    /** The id of a fee is derived one way, so the parent is searched at the time and account of the fee. */
    private suspend fun findFeeParent(fee: Transaction): DetailLink? {
        val id = TransactionId(fee.id)
        val time = fee.dateTime?.takeIf { id.looksLikeFeeId() }
        val parent = time?.let {
            ioThread { transactionDao.findAllByAccountAndBetween(fee.accountId, it, it) }
        }?.find { TransactionId(it.id).feeId() == id }
        return parent?.let {
            val category = it.categoryId?.takeIf { _ -> it.type != TransactionType.TRANSFER }
                ?.let { categoryId -> categoryRepository.findById(CategoryId(categoryId)) }
            val name = it.title?.takeIf(String::isNotBlank) ?: category?.name?.value
            DetailLink(id = it.id, name = name, type = it.type)
        }
    }

    /** Whether the stored rate is not the one of today. */
    private suspend fun isOwnRate(): Boolean {
        val state = customExchangeRateState.takeIf { it.showCard } ?: return false
        val today = rateBetween(currencyOf(account), currencyOf(toAccount))
        return today != null && abs(state.exchangeRate - today) / today > RateTolerance
    }

    private suspend fun loadNew(screen: EditTransactionScreen) {
        loadStrips()
        val original = screen.copyOf
        val copied = original?.let { trnByIdAct(it) }?.asCopy()
        val template = screen.templateId?.takeIf { copied == null }?.let { id ->
            ioThread { templates.findAll() }.find { it.entity.id == id }
        }
        val entry = copied ?: template?.asEntry() ?: screen.asEntry()

        val from = accountOf(entry.accountId) ?: defaultAccount()
        account = from
        toAccount = destinationFor(from, entry.toAccountId)
        currency = currencyOf(from)

        val chosen = entry.categoryId?.let { categoryRepository.findById(CategoryId(it)) }
        // A copy or a template without a category has none
        val initialCategory = chosen ?: if (copied ?: template == null) defaultCategory(entry.type) else null
        val initialAmount = entry.amount.toDouble()
        if (!isTypeChosen) transactionType = entry.type
        if (!isAmountTyped) amount = initialAmount
        categoryOfType[entry.type] = initialCategory
        category = if (transactionType == entry.type) initialCategory else defaultCategory(transactionType)

        title = entry.title
        description = entry.description
        takeExtras(original.takeIf { copied != null })
        feeCurrency = currencyOf(from)
        // The entry that it is copied from keeps its own fee
        isFeeAffected = fee != null

        loadedTransaction = entry.copy(
            accountId = from?.id ?: NoAccount,
            toAccountId = toAccount?.id,
            categoryId = category?.id?.value
        )
        val isSamePair = from?.id == entry.accountId && toAccount?.id == entry.toAccountId
        applyStoredRate(
            received = entry.toAmount.toDouble().takeIf { isSamePair },
            sent = initialAmount
        )
        initialFields = fields().copy(
            type = entry.type,
            toAccount = toAccount?.id.takeIf { entry.type == TransactionType.TRANSFER },
            category = initialCategory?.id?.value,
            amount = initialAmount
        )
    }

    /** The tags and the fee of what is copied. */
    private suspend fun takeExtras(original: UUID?) {
        transactionAssociatedTags = original?.let { id ->
            tagRepository.findByAssociatedId(AssociationId(id)).map(Tag::id).toImmutableList()
        } ?: persistentListOf()
        fee = original?.let { transactionFee.find(TransactionId(it)) }
    }

    private fun EditTransactionScreen.asEntry(): Transaction = Transaction(
        accountId = accountId ?: NoAccount,
        toAccountId = toAccountId,
        categoryId = categoryId,
        type = type,
        amount = BigDecimal.valueOf(amount ?: 0.0),
        toAmount = BigDecimal.ZERO
    )

    /** What is taken over to a new entry: everything but the date, the loan and the schedule. */
    private fun Transaction.asCopy(): Transaction = copy(
        id = UUID.randomUUID(),
        dateTime = null,
        date = null,
        time = null,
        dueDate = null,
        paidFor = null,
        recurringRuleId = null,
        loanId = null,
        loanRecordId = null,
    )

    private fun Template.asEntry(): Transaction = Transaction(
        accountId = entity.accountId,
        toAccountId = entity.toAccountId,
        categoryId = entity.categoryId,
        type = entity.type,
        amount = BigDecimal.valueOf(entity.amount),
        toAmount = BigDecimal.valueOf(entity.toAmount ?: 0.0),
        title = entity.title,
        description = entity.description,
    )

    private fun accountOf(id: UUID?): Account? = accounts.find { it.id == id }

    /** The one that was used the last time, else the first one. */
    private fun defaultAccount(): Account? {
        val last = sharedPrefs.getString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, null)
        return accounts.find { it.id.toString() == last } ?: accounts.firstOrNull()
    }

    /** A transfer always has a destination while there are two accounts. */
    private fun destinationFor(from: Account?, wanted: UUID?): Account? =
        accountOf(wanted)?.takeIf { it.id != from?.id } ?: accounts.firstOrNull { it.id != from?.id }

    private fun defaultCategory(type: TransactionType): Category? =
        if (type == TransactionType.TRANSFER) null else strips[type]?.firstOrNull()

    private suspend fun loadStrips() {
        strips = listOf(TransactionType.EXPENSE, TransactionType.INCOME)
            .associateWith { sortedCategories(it) }
    }

    /** The balances and the names come after the form: it does not wait for the whole history. */
    private fun loadHistory() {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            // Without balances: the order that Beranda and Akun calculated the last time
            order = accountOrder.sorted(accountRepository.findAll(), balances = null, newApp = false)
                .map { it.id.value }
                .toImmutableList()
            val history = transactionRepo.findAllWithOpening()
            val unfilled = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "")
                .orEmpty().split(",")
            val filled = accounts.map { it.id }.filterNot { it.toString() in unfilled }.toSet()
            val today = timeProvider.localDateNow()
            balances = computationThread {
                balancesOf(history, filled, today) { with(timeConverter) { it.toLocalDate() } }
                    .toImmutableMap()
            }
            names = computationThread { namesByType(history) }
            updateTitleSuggestions()
            loadTagUses()
        }
    }

    private suspend fun loadTagUses() {
        tagUses = tagRepository.findByAllTagsForAssociations().values.flatten()
            .groupingBy { it.id.value }.eachCount().toImmutableMap()
    }

    private fun fields(): EntryFields = EntryFields(
        type = transactionType,
        account = account?.id,
        toAccount = toAccount?.id.takeIf { transactionType == TransactionType.TRANSFER },
        category = category?.id?.value,
        amount = amount,
        title = title?.trim()?.takeIf { it.isNotEmpty() },
        description = description?.trim()?.takeIf { it.isNotEmpty() },
        dateTime = dateTime,
        tags = transactionAssociatedTags.toSet(),
        fee = fee?.value,
        typedRate = customExchangeRateState.exchangeRate.takeIf { isRateTyped },
    )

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
            customExchangeRateState = getCustomExchangeRateState(),
            tags = getTags(),
            transactionAssociatedTags = getTransactionAssociatedTags(),
            entry = getEntry(),
            detail = getDetail()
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
        val selected = category
        val type = transactionType
        val strip = strips[if (type == TransactionType.INCOME) type else TransactionType.EXPENSE].orEmpty()
        // One of the other type, from a copy or a template, comes first
        val isOther = type != TransactionType.TRANSFER && selected != null && strip.none { it.id == selected.id }
        return remember(strip, selected, isOther) {
            (if (isOther) listOfNotNull(selected) + strip else strip).toImmutableList()
        }
    }

    @Composable
    private fun getEntry(): NewEntryData {
        val isSuggesting = features.showTitleSuggestions.asEnabledState()
        val uses = names[transactionType].takeIf { isSuggesting }.orEmpty()
        return NewEntryData(
            balances = balances,
            names = remember(uses) { uses.toImmutableList() },
            tagUses = tagUses,
            accountOrder = order,
            madeTags = madeTags,
            isRateTyped = isRateTyped,
            fill = fill,
        )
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
        if (editMode) return false
        return initialFields?.let { it != fields() } ?: (isAmountTyped && amount != 0.0)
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

    @Composable
    private fun getDetail(): DetailData = DetailData(
        isGone = isGone,
        loan = loan,
        subscription = subscription,
        feeParent = feeParent,
        rateAsk = rateAsk,
        notice = notice,
        loanMove = loanMove,
        isLoanMoving = isLoanMoving,
    )

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    override fun onEvent(event: EditTransactionViewEvent) {
        if (isLoading && !event.isAllowedWhileLoading()) return
        when (event) {
            is EditTransactionViewEvent.CreateAccount -> createAccount(event.data)
            is EditTransactionViewEvent.CreateCategory -> createCategory(event.data)
            is EditTransactionViewEvent.Delete -> closeOnce { delete(event.onDeleted) }
            is EditTransactionViewEvent.PayPlanned -> closeOnce { payPlanned(event.onPaid) }
            is EditTransactionViewEvent.SkipPlanned -> closeOnce { skipPlanned(event.onSkipped) }
            is EditTransactionViewEvent.Undo -> undo.launch(event.token, event.onFailed)
            EditTransactionViewEvent.Duplicate -> duplicate()
            is EditTransactionViewEvent.ToTransfer -> toTransfer(event.destination)
            is EditTransactionViewEvent.OnDestinationRate -> onDestinationRate(event.rate)
            EditTransactionViewEvent.RetrySave -> retrySave()
            EditTransactionViewEvent.OnMoveLoan -> moveLoan()
            EditTransactionViewEvent.OnKeepLoanAccount -> loanMove = null
            EditTransactionViewEvent.NoticeShown -> notice = null
            is EditTransactionViewEvent.FillFromTemplate -> fillFrom(event.template)
            is EditTransactionViewEvent.SaveAsTemplate -> saveAsTemplate(event.amount, event.onResult)
            is EditTransactionViewEvent.SaveEntry -> closeOnce { saveEntry(event) }
            is EditTransactionViewEvent.OnDateTimeChanged -> updateDateTime(event.dateTime)
            is EditTransactionViewEvent.Refresh -> refresh(event.picked, event.side)
            EditTransactionViewEvent.OnSomeoneElse -> payToSomeoneElse()
            is EditTransactionViewEvent.EditCategory -> editCategory(event.updatedCategory)
            is EditTransactionViewEvent.OnAccountChanged -> onAccountChanged(event.newAccount)
            is EditTransactionViewEvent.OnAmountChanged -> onAmountChanged(event.newAmount)
            is EditTransactionViewEvent.OnFeeChanged -> onFeeChanged(event.newFee)
            is EditTransactionViewEvent.OnCategoryChanged -> onCategoryChanged(event.newCategory)
            is EditTransactionViewEvent.OnDescriptionChanged ->
                onDescriptionChanged(event.newDescription)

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

    private fun EditTransactionViewEvent.isAllowedWhileLoading(): Boolean = when (this) {
        is EditTransactionViewEvent.OnAmountChanged,
        is EditTransactionViewEvent.OnSetTransactionType,
        is EditTransactionViewEvent.Undo,
        EditTransactionViewEvent.RetrySave,
        EditTransactionViewEvent.NoticeShown -> true

        else -> false
    }

    private fun closeOnce(action: () -> Unit) {
        if (isClosing) return
        isClosing = true
        action()
    }

    private fun handleTagEvent(event: EditTransactionViewEvent.TagEvent) {
        when (event) {
            is EditTransactionViewEvent.TagEvent.SaveTag -> onTagSaved(event.name)
            is EditTransactionViewEvent.TagEvent.OnTagSelect -> associateTagToTransaction(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagDeSelect -> removeTagAssociation(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagSearch -> searchTag(event.query)
            is EditTransactionViewEvent.TagEvent.OnTagDelete -> deleteTag(event.selectedTag)
            is EditTransactionViewEvent.TagEvent.OnTagEdit -> updateTagInformation(event.newTag)
            is EditTransactionViewEvent.TagEvent.CreateTag -> createTag(event.name) { madeTags = it }
            is EditTransactionViewEvent.TagEvent.SetTags -> setTags(event.ids, event.newName)
            is EditTransactionViewEvent.TagEvent.RenameTag -> renameTag(event.tag, event.name)
        }
    }

    private suspend fun display(transaction: Transaction) {
        title = transaction.title
        dateTime = transaction.dateTime
        description = transaction.description
        dueDate = transaction.dueDate
        paidHistory = transaction.paidFor
        // A deleted account stays unnamed, the transaction keeps its id until another one is chosen
        account = accountByIdAct(transaction.accountId)
        toAccount = transaction.toAccountId?.let {
            accountByIdAct(it)
        }
        category = transaction.categoryId?.let {
            categoryRepository.findById(CategoryId(it))
        }
        transactionType = transaction.type
        amount = transaction.amount.toDouble()

        currency = currencyOf(account)

        customExchangeRateState = if (transaction.toAccountId == null) {
            CustomExchangeRateState()
        } else {
            // BigDecimal division keeps the scale of toAmount, so 8.68 / 160000 would be 0.00
            val exchangeRate = transaction.toAmount.toDouble() / transaction.amount.toDouble()
            val toAccountCurrency = currencyOf(accountOf(transaction.toAccountId))
            CustomExchangeRateState(
                showCard = toAccountCurrency != currency,
                exchangeRate = exchangeRate,
                convertedAmount = transaction.toAmount.toDouble(),
                toCurrencyCode = toAccountCurrency,
                fromCurrencyCode = currency
            )
        }
    }

    private fun onAmountChanged(newAmount: Double) {
        amount = newAmount
        isAmountTyped = true
        if (isLoading) return
        loadedTransaction = loadedTransaction().copy(
            amount = newAmount.toBigDecimal()
        )
        // Together with the amount: a save must never store the converted amount of the old number
        customExchangeRateState = if (customExchangeRateState.showCard) {
            customExchangeRateState.copy(convertedAmount = receivedAt(newAmount))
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
        val month = loadedTransaction().dateTime?.let(::monthOf)
        if (name.isEmpty() || month == null) return persistentListOf()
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
                    entity.dateTime?.takeIf { monthOf(it) == month }?.let { dateTime ->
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
        }.toImmutableList()
    }

    private fun monthOf(time: Instant): YearMonth = with(timeConverter) { YearMonth.from(time.toLocalDate()) }

    private fun onDescriptionChanged(newDescription: String?) {
        loadedTransaction = loadedTransaction().copy(
            description = newDescription
        )
        description = newDescription

        saveIfEditMode()
    }

    private fun onAccountChanged(newAccount: Account) {
        val isSwap = transactionType == TransactionType.TRANSFER && newAccount.id == toAccount?.id
        moveAccounts(from = newAccount, to = if (isSwap) account else toAccount)
    }

    /**
     * The amount of a transaction that exists is in the currency of its account: another one converts
     * it at the rate of today. A transfer between two currencies needs a rate as well.
     */
    private fun moveAccounts(from: Account, to: Account?) {
        if (!editMode) {
            changeAccounts(from = from, to = to)
            return
        }
        val shown = screen
        viewModelScope.launch {
            val old = account?.let(::currencyOf)
            val new = currencyOf(from)
            val rate = if (old == null || old == new) 1.0 else rateBetween(old, new)
            val isPairUnknown = isRateUnknown(from, to)
            // Another transaction can have opened while the rate was looked up
            if (screen !== shown) return@launch
            when {
                rate == null -> say(isSaveFailed = false)
                // The rate of a new destination can be typed, the source stays as it was without one
                isPairUnknown && from.id == account?.id -> rateAsk = to
                isPairUnknown -> say(isSaveFailed = false)
                // A debt moves into the new currency together with its transaction, after "Pindah"
                old != null && old != new && loadedTransaction?.loanId != null -> askLoanMove(from, rate, old)
                else -> {
                    if (old != null && old != new) convertAmount(rate, new)
                    changeAccounts(from = from, to = to)
                }
            }
        }
    }

    private suspend fun askLoanMove(to: Account, rate: Double, currency: String) {
        val transaction = loadedTransaction()
        val loanId = transaction.loanId ?: return
        val isRecord = transaction.loanRecordId != null
        val (name, shown) = ioThread {
            val stored = loanDao.findById(loanId) ?: return@ioThread null
            // Of a record its own money, of the loan all that is left
            val left = if (isRecord) {
                amount
            } else {
                val steps = loanRecordDao.findAllByLoanId(loanId)
                    .sortedBy { it.dateTime }
                    .map { it.toStep() }
                loanSum(
                    amount = stored.amount.toBigDecimal(),
                    installments = stored.installments,
                    steps = steps,
                    decimals = currencyDecimals(currency),
                ).rest.abs().toDouble()
            }
            stored.name to left
        } ?: return
        loanMove = LoanMoveAsk(
            account = to,
            name = name,
            isRecord = isRecord,
            amount = shown,
            currency = currency,
            newAmount = convertedTo(shown, rate, currencyOf(to)),
        )
    }

    private fun LoanRecordEntity.toStep(): LoanStep = LoanStep(
        amount = (convertedAmount ?: amount).toBigDecimal(),
        isIncrease = loanRecordType == LoanRecordType.INCREASE,
        isInterest = interest,
    )

    /** The debt and its transaction are saved together, then the page reads them again. */
    private fun moveLoan() {
        val ask = loanMove ?: return
        val transaction = loadedTransaction()
        val shown = screen ?: return
        loanMove = null
        isLoanMoving = !ask.isRecord
        viewModelScope.launch {
            val isSaved = saveMutex.withLock { ioThread { saveMovedLoan(transaction, ask) } }
            isLoanMoving = false
            if (isSaved) {
                sharedPrefs.putString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, ask.account.id.toString())
                if (screen === shown) reload(shown)
            } else {
                loanMove = ask
                say(isSaveFailed = true)
            }
        }
    }

    private suspend fun saveMovedLoan(transaction: Transaction, ask: LoanMoveAsk): Boolean {
        val recordId = transaction.loanRecordId
            ?: return transaction.loanId?.let { loanDao.findById(it) }?.toLegacyDomain()
                ?.let { saveLoan.loan(it.copy(accountId = ask.account.id), hasTransaction = true) } == true
        val record = loanRecordDao.findById(recordId)?.toLegacyDomain()
        // The money of the account changes, what it is worth in the debt stays
        return record != null && saveLoan.record(
            record.copy(
                accountId = ask.account.id,
                amount = ask.newAmount,
                convertedAmount = record.convertedAmount ?: record.amount,
            ),
            hasTransaction = true,
        )
    }

    private fun convertAmount(rate: Double, currency: String) {
        amount = convertedTo(amount, rate, currency)
        loadedTransaction = loadedTransaction().copy(amount = amount.toBigDecimal())
    }

    /** A pair of currencies that neither the transaction nor the rates of today have a rate for. */
    private suspend fun isRateUnknown(from: Account, to: Account?): Boolean {
        val sent = currencyOf(from)
        val received = currencyOf(to)
        val isPair = transactionType == TransactionType.TRANSFER && to != null && sent != received
        val isStored = customExchangeRateState.showCard && customExchangeRateState.exchangeRate > 0 &&
            customExchangeRateState.fromCurrencyCode == sent &&
            customExchangeRateState.toCurrencyCode == received
        return isPair && !isStored && rateBetween(sent, received) == null
    }

    private suspend fun rateBetween(from: String, to: String): Double? =
        exchangeRatesLogic.convertAmountOrNull(
            baseCurrency = baseUserCurrency,
            amount = 1.0,
            fromCurrency = from,
            toCurrency = to
        )?.takeIf { it > 0 }

    private fun say(isSaveFailed: Boolean) {
        noticeSerial++
        notice = DetailNotice(isSaveFailed = isSaveFailed, serial = noticeSerial)
    }

    /** What exists becomes a transfer only together with its destination. */
    private fun toTransfer(destination: Account) {
        val from = account
        if (!editMode || from == null || destination.id == from.id) return
        val shown = screen
        viewModelScope.launch {
            val isForeign = currencyOf(from) != currencyOf(destination)
            val isUnknown = isForeign && rateBetween(currencyOf(from), currencyOf(destination)) == null
            if (screen !== shown) return@launch
            if (isUnknown) {
                rateAsk = destination
            } else {
                becomeTransfer()
                changeAccounts(from = from, to = destination)
            }
        }
    }

    private fun becomeTransfer() {
        if (transactionType != TransactionType.TRANSFER) isFeeAffected = true
        transactionType = TransactionType.TRANSFER
    }

    /** [rate] is destination per source, null when the sheet was closed. */
    private fun onDestinationRate(rate: Double?) {
        val to = rateAsk ?: return
        val from = account
        rateAsk = null
        if (from == null || rate == null || rate <= 0) return
        becomeTransfer()
        customExchangeRateState = CustomExchangeRateState(
            showCard = true,
            toCurrencyCode = currencyOf(to),
            fromCurrencyCode = currencyOf(from),
            exchangeRate = rate,
            convertedAmount = convertedTo(amount, rate, currencyOf(to))
        )
        isRateTyped = true
        changeAccounts(from = from, to = to)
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

    private fun onToAccountChanged(newAccount: Account) {
        val from = account ?: return
        if (newAccount.id != from.id) {
            moveAccounts(from = from, to = newAccount)
        } else {
            // Without a destination there is nothing to swap with
            toAccount?.let { moveAccounts(from = it, to = newAccount) }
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

    /** A payment that is planned has only a day. */
    private fun updateDateTime(newDateTime: LocalDateTime) {
        if (dueDate != null && dateTime == null) {
            onDueDateChanged(newDateTime.toLocalDate().atTime(LocalTime.NOON))
            return
        }
        val newDateTimeUtc = with(timeConverter) { newDateTime.toUTC() }
        loadedTransaction = loadedTransaction().copy(
            dateTime = newDateTimeUtc,
        )
        if (newDateTimeUtc != dateTime) isFeeAffected = true
        dateTime = newDateTimeUtc

        saveIfEditMode()

        // The others are those of the same month
        if (editMode) viewModelScope.launch { others = findOthers(title) }
    }

    private fun onSetTransactionType(newTransactionType: TransactionType) {
        when {
            screen?.isFee == true -> Unit
            editMode -> setDetailType(newTransactionType)
            else -> setEntryType(newTransactionType)
        }
    }

    private fun setDetailType(newTransactionType: TransactionType) {
        if (newTransactionType != transactionType) isFeeAffected = true
        transactionType = newTransactionType
        if (isLoading) return
        // An expense can have moved to the account that an earlier transfer went to
        if (newTransactionType == TransactionType.TRANSFER && toAccount?.id == account?.id) {
            toAccount = null
        }
        val kept = category
        if (newTransactionType == TransactionType.TRANSFER || kept == null) {
            saveIfEditMode()
            return
        }
        viewModelScope.launch {
            val type = categoryTypes()[kept.id]
            // A category of the other type does not come along
            if (type != null && type != newTransactionType) {
                category = null
                loadedTransaction = loadedTransaction().copy(categoryId = null)
            }
            saveIfEditMode()
        }
    }

    /** The category is remembered for each type. */
    private fun setEntryType(type: TransactionType) {
        isTypeChosen = true
        if (isLoading) {
            transactionType = type
            return
        }
        if (type == transactionType) return
        categoryOfType[transactionType] = category
        transactionType = type
        category = if (type in categoryOfType) categoryOfType[type] else defaultCategory(type)
        isFeeAffected = fee != null
        updateTitleSuggestions()
        if (type == TransactionType.TRANSFER) {
            toAccount = destinationFor(account, toAccount?.id)
            viewModelScope.launch { updateCustomExchangeRateState() }
        }
    }

    private fun payToSomeoneElse() {
        if (editMode) return
        setEntryType(TransactionType.EXPENSE)
        onCategoryChanged(null)
    }

    private fun refresh(picked: Picked?, side: AccountSide) {
        if (isLoading) return
        if (editMode) {
            takePicked(picked, side)
            return
        }
        viewModelScope.launch {
            accounts = accountsAct(Unit)
            loadStrips()
            tags = getAllTags()
            takeAccounts(picked, side)
            takeCategory(picked)
            if (transactionType == TransactionType.TRANSFER) updateCustomExchangeRateState()
            loadHistory()
            loadTemplates()
        }
    }

    /** What was just made goes to the row whose sheet asked for it, after the lists are read again. */
    private fun takePicked(picked: Picked?, side: AccountSide) {
        val reading = loadJob
        viewModelScope.launch {
            reading?.join()
            val account = accountOf((picked as? Picked.Account)?.id)
            when {
                account == null -> Unit
                side == AccountSide.Source -> onAccountChanged(account)
                transactionType == TransactionType.TRANSFER -> onToAccountChanged(account)
                else -> toTransfer(account)
            }
            val category = (picked as? Picked.Category)?.let { categoryRepository.findById(CategoryId(it.id)) }
            if (category != null) onCategoryChanged(category)
        }
    }

    private fun takeAccounts(picked: Picked?, side: AccountSide) {
        val new = accountOf((picked as? Picked.Account)?.id)
        var from = accountOf(account?.id) ?: defaultAccount()
        var to = accountOf(toAccount?.id)
        if (new != null) {
            if (side == AccountSide.Destination && from?.id != new.id) to = new else from = new
        }
        account = from
        toAccount = destinationFor(from, to?.id)
        currency = currencyOf(from)
        // What the form got by itself is not a change of the user
        initialFields = initialFields?.let {
            it.copy(account = it.account ?: from?.id)
        }
    }

    private suspend fun takeCategory(picked: Picked?) {
        val new = (picked as? Picked.Category)?.let { categoryRepository.findById(CategoryId(it.id)) }
        if (new != null) {
            val type = categoryTypes()[new.id]
            if (transactionType != TransactionType.TRANSFER && type != null) setEntryType(type)
            category = new
        } else {
            category = category?.let { categoryRepository.findById(it.id) }
        }
        categoryOfType[transactionType] = category
    }

    private fun payPlanned(onPaid: (UndoToken) -> Unit) {
        finishWith(onPaid) { id ->
            bills.pay(id).also { refreshWidget(WalletBalanceWidgetReceiver::class.java) }
        }
    }

    private fun skipPlanned(onSkipped: (UndoToken) -> Unit) {
        finishWith(onSkipped) { id ->
            bills.skip(listOf(id)).also { refreshWidget(WalletBalanceWidgetReceiver::class.java) }
        }
    }

    private fun delete(onDeleted: (UndoToken) -> Unit) {
        deletedId = loadedTransaction?.id
        finishWith(onDeleted) { id ->
            deleteTransaction(id).also {
                // A page of it that is further down has nothing to show anymore
                nav.forget { it is EditTransactionScreen && it.initialTransactionId == id }
            }
        }
    }

    /** After what is still being saved: [action], the page closes, and [onDone] offers the way back. */
    private fun finishWith(onDone: (UndoToken) -> Unit, action: suspend (UUID) -> UndoToken?) {
        val id = loadedTransaction?.id ?: return
        viewModelScope.launch {
            val token = saveMutex.withLock { action(id) }
            closeScreen()
            token?.let(onDone)
        }
    }

    /** Opens a new entry with the same values. It is saved when the user does that. */
    private fun duplicate() {
        val id = loadedTransaction?.id
        if (!editMode || id == null || hasNotChosenAccountToTransfer()) return
        val type = transactionType
        viewModelScope.launch {
            // The new entry reads what is stored
            saveMutex.withLock {}
            nav.navigateTo(EditTransactionScreen(initialTransactionId = null, type = type, copyOf = id))
        }
    }

    /** Replaces everything but the date with what the [template] has. */
    private fun fillFrom(template: Template) {
        if (editMode) return
        val entity = template.entity
        viewModelScope.launch {
            val from = accountOf(entity.accountId) ?: accountOf(initialFields?.account) ?: account
            account = from
            toAccount = destinationFor(from, entity.toAccountId)
            currency = currencyOf(from)
            transactionType = entity.type
            category = entity.categoryId?.let { categoryRepository.findById(CategoryId(it)) }
            categoryOfType.clear()
            categoryOfType[entity.type] = category
            title = entity.title
            description = entity.description
            fee = null
            isFeeAffected = false
            transactionAssociatedTags = persistentListOf()
            madeTags = persistentListOf()
            amount = entity.amount
            loadedTransaction = loadedTransaction().copy(
                type = entity.type,
                amount = entity.amount.toBigDecimal(),
                accountId = from?.id ?: NoAccount,
                toAccountId = toAccount?.id,
                title = entity.title,
                description = entity.description,
                categoryId = entity.categoryId
            )
            val isSamePair = from?.id == entity.accountId && toAccount?.id == entity.toAccountId
            applyStoredRate(received = entity.toAmount.takeIf { isSamePair }, sent = entity.amount)
            fill++
            updateTitleSuggestions()
        }
    }

    /** The rate that a copy or a template brings, else the one of today. */
    private suspend fun applyStoredRate(received: Double?, sent: Double) {
        customExchangeRateState = CustomExchangeRateState()
        isRateTyped = false
        val from = currencyOf(account)
        val to = currencyOf(toAccount)
        val stored = received?.takeIf { it > 0 && sent > 0 }
        if (toAccount != null && from != to && stored != null) {
            customExchangeRateState = CustomExchangeRateState(
                showCard = true,
                toCurrencyCode = to,
                fromCurrencyCode = from,
                exchangeRate = stored / sent,
                convertedAmount = stored
            )
        } else if (transactionType == TransactionType.TRANSFER) {
            updateCustomExchangeRateState()
        }
    }

    /** The template holds what is entered again each time: no date, loan, planned payment or fee. */
    @Suppress("TooGenericExceptionCaught")
    private fun saveAsTemplate(amount: Double, onResult: (TemplateResult) -> Unit) {
        val accountId = account?.id
        val isValid = validTransaction(amount) && accountId != null
        val isTransfer = transactionType == TransactionType.TRANSFER
        val received = receivedAmount(amount)?.takeIf { isTransfer }
        // The rate of accounts that were just chosen can still be looked up
        val hasRate = !isTransfer || currencyOf(account) == currencyOf(toAccount) || (received ?: 0.0) > 0.0
        if (!isValid || !hasRate) {
            onResult(TemplateResult.Failed)
            return
        }
        val template = TransactionTemplateEntity(
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            type = transactionType,
            amount = amount,
            accountId = requireNotNull(accountId),
            toAccountId = toAccount?.id?.takeIf { isTransfer },
            toAmount = received,
            categoryId = category?.id?.value,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            id = UUID.randomUUID(),
        )
        val saved = if (canHaveFee() && shownFee() != null) {
            TemplateResult.SavedWithoutFee
        } else {
            TemplateResult.Saved
        }
        viewModelScope.launch {
            val result = try {
                if (templates.add(template)) saved else TemplateResult.Exists
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Cannot save a template")
                TemplateResult.Failed
            }
            if (!editMode) loadTemplates()
            onResult(result)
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
            else -> receivedAt(sent)
        }
    }

    /** What [sent] arrives as at the rate of the state, null without a rate. */
    private fun receivedAt(sent: Double): Double? = with(customExchangeRateState) {
        exchangeRate.takeIf { it > 0 }?.let { convertedTo(sent, it, toCurrencyCode ?: baseUserCurrency) }
    }

    private fun isRateMissing(): Boolean = transactionType == TransactionType.TRANSFER &&
        toAccount != null &&
        currencyOf(account) != currencyOf(toAccount) &&
        !(customExchangeRateState.showCard && customExchangeRateState.exchangeRate > 0)

    private fun createCategory(data: CreateCategoryData) {
        viewModelScope.launch {
            categoryCreator.createCategory(data) {
                loadStrips()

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
        categoryOfType[transactionType] = newCategory

        saveIfEditMode()

        updateTitleSuggestions()
    }

    private fun updateTitleSuggestions(title: String? = loadedTransaction().title) {
        titleSuggestions = suggestNames(
            uses = names[transactionType].orEmpty(),
            typed = title.orEmpty(),
            category = category?.id?.value,
            account = account?.id
        ).toPersistentSet()
    }

    private fun editCategory(updatedCategory: Category) {
        viewModelScope.launch {
            categoryCreator.editCategory(updatedCategory) {
                loadStrips()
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

    private fun saveEntry(event: EditTransactionViewEvent.SaveEntry) {
        if (!validTransaction()) {
            isClosing = false
            return
        }
        viewModelScope.launch {
            saveInternal(closeScreen = true, onSaved = event.onSaved, onFailed = event.onFailed)
        }
    }

    private fun currentTransaction(): Transaction {
        val amount = amount.toBigDecimal()
        return loadedTransaction().copy(
            accountId = account?.id ?: loadedTransaction().accountId,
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
            label = NotBlankTrimmedString.unsafe(context.getString(R.string.k3_common_fee))
        )
    }

    private suspend fun saveInternal(
        closeScreen: Boolean,
        onSaved: () -> Unit = {},
        onFailed: () -> Unit = {},
    ) {
        // A late save of the previous entry must not store the half of this one that is loaded
        if (isLoading) return
        var write: Write? = null
        try {
            write = takeWrite()
            persist(write)
            dataObserver.post(DataWriteEvent.TransactionsChange)
            onSaved()
            if (closeScreen) {
                closeScreen()
            } else if (editMode) {
                // The balances are another now
                loadHistory()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            isClosing = false
            Timber.e(e, "Cannot save a transaction")
            onFailed()
            if (editMode) takeBack(write)
        }
    }

    /** Another transaction can open before the save ends, so the state is read now. */
    private fun takeWrite(): Write {
        val transaction = currentTransaction()
        loadedTransaction = transaction
        val write = Write(
            transaction = transaction,
            // A new entry can keep a fee that its type does not use
            fee = shownFee()?.takeIf { editMode || canHaveFee() },
            storesFee = isFeeAffected && (fee != null || isFeeRemoved) && !hasNotChosenAccountToTransfer(),
            tags = if (editMode) emptyList() else transactionAssociatedTags,
            accountsChanged = accountsChanged
        )
        accountsChanged = false
        return write
    }

    private suspend fun persist(write: Write) {
        val transaction = write.transaction
        saveMutex.withLock {
            if (transaction.id == deletedId) return@withLock
            ioThread {
                if (transaction.loanId != null) {
                    loanTransactionsLogic.updateAssociatedLoanData(
                        transaction,
                        accountsChanged = write.accountsChanged
                    )
                }

                val domain = checkNotNull(transaction.toDomain(transactionMapper)) { "Not a transaction" }
                val associatedId = AssociationId(transaction.id)
                write.tags.forEach { tagId ->
                    tagRepository.associateTagToEntity(associatedId, tagId)
                }
                transactionRepo.save(domain)
                if (write.storesFee) storeFee(domain, write.fee)

                refreshWidget(WalletBalanceWidgetReceiver::class.java)
            }
        }
    }

    /** A change that could not be saved does not stay on the page. */
    private fun takeBack(write: Write?) {
        failedWrite = write
        say(isSaveFailed = true)
        screen?.let(::reload)
    }

    private fun retrySave() {
        if (loanMove != null) return moveLoan()
        val write = failedWrite ?: return
        failedWrite = null
        viewModelScope.launch {
            try {
                persist(write)
                dataObserver.post(DataWriteEvent.TransactionsChange)
                screen?.takeIf { it.initialTransactionId == write.transaction.id }?.let(::reload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Cannot save a transaction")
                takeBack(write)
            }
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

    private fun validTransaction(amount: Double = this.amount): Boolean {
        val hasDestination = !hasNotChosenAccountToTransfer() && !hasChosenSameSourceAndDestinationAccountToTransfer()
        // What exists can be of a deleted account
        return hasDestination && amount != 0.0 && (account != null || editMode) && !isRateMissing()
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
        dateTime = null
        dueDate = null
        paidHistory = null
        account = null
        toAccount = null
        category = null
        categoryOfType.clear()
        transactionAssociatedTags = persistentListOf()
        madeTags = persistentListOf()
        customExchangeRateState = CustomExchangeRateState()
        isRateTyped = false
        loan = null
        subscription = null
        feeParent = null
        fee = null
        isFeeRemoved = false
        isFeeAffected = false
        accountsChanged = false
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
                isRateTyped = false
                return@computationThread
            }

            val isKept = exchangeRate == null && !resetRate && customExchangeRateState.exchangeRate > 0 &&
                isCustomExchangeRateCurrencyCodeMatchingWithSourceAndDestinationAccountCurrencyCode(
                    toAccCurrencyCode = toAccCurrencyCode,
                    fromAccCurrencyCode = fromAccCurrencyCode
                )
            // Without a rate there is none, never 1
            val exRate = exchangeRate
                ?: if (isKept) {
                    customExchangeRateState.exchangeRate
                } else {
                    exchangeRatesLogic.convertAmountOrNull(
                        baseCurrency = baseUserCurrency,
                        amount = 1.0,
                        fromCurrency = fromAccCurrencyCode,
                        toCurrency = toAccCurrencyCode
                    ) ?: 0.0
                }
            if (!isKept) isRateTyped = exchangeRate != null

            customExchangeRateState = CustomExchangeRateState(
                showCard = true,
                toCurrencyCode = toAccCurrencyCode,
                fromCurrencyCode = fromAccCurrencyCode,
                exchangeRate = exRate,
                convertedAmount = exRate.takeIf { it > 0 }?.let { convertedTo(amount, it, toAccCurrencyCode) }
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
        // A transfer without a rate waits for one
        if (!editMode || isRateMissing()) return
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
            NotBlankTrimmedString.from(name)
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

    /** Makes a tag and hands [made] the ids of all that the open TagSheet made. */
    private fun createTag(name: String, made: (ImmutableList<TagId>) -> Unit) {
        viewModelScope.launch {
            NotBlankTrimmedString.from(name).onRight {
                val tag = with(tagMapper) { createNewTag(name = it) }
                tagRepository.save(tag)
                tags = getAllTags()
                made((madeTags + tag.id).toImmutableList())
            }
        }
    }

    /** The tags of a new entry, stored with it. */
    private fun setTags(ids: Set<TagId>, newName: String?) {
        madeTags = persistentListOf()
        putTags(ids)
        if (newName != null) {
            createTag(newName) { made -> putTags((transactionAssociatedTags + made).toSet()) }
        }
    }

    /** Those of a new entry are stored with it, those of one that exists at once. */
    private fun putTags(ids: Set<TagId>) {
        val old = transactionAssociatedTags.toSet()
        transactionAssociatedTags = ids.toImmutableList()
        if (!editMode || ids == old) return
        val transaction = loadedTransaction().id
        viewModelScope.launch {
            saveMutex.withLock {
                if (transaction == deletedId) return@withLock
                val associatedId = AssociationId(transaction)
                (ids - old).forEach { tagRepository.associateTagToEntity(associatedId, it) }
                (old - ids).forEach { tagRepository.removeTagAssociation(associatedId, it) }
            }
            dataObserver.post(DataWriteEvent.TransactionsChange)
            loadTagUses()
        }
    }

    private fun renameTag(id: TagId, name: String) {
        val newName = NotBlankTrimmedString.from(name).getOrNull() ?: return
        viewModelScope.launch {
            val same = tags.find { it.id != id && it.name.value.equals(newName.value, ignoreCase = true) }
            if (same == null) {
                tags.find { it.id == id }?.let { tagRepository.save(it.copy(name = newName)) }
            } else {
                tagRepository.findByAllAssociatedIdForTagId(listOf(id))[id].orEmpty().forEach {
                    tagRepository.associateTagToEntity(it.associatedId, same.id)
                }
                tagRepository.deleteById(id)
                if (id in transactionAssociatedTags) {
                    transactionAssociatedTags =
                        (transactionAssociatedTags - id - same.id + same.id).toImmutableList()
                }
            }
            tags = getAllTags()
            loadTagUses()
            if (editMode) dataObserver.post(DataWriteEvent.TransactionsChange)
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
            dataObserver.post(DataWriteEvent.TransactionsChange)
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
            dataObserver.post(DataWriteEvent.TransactionsChange)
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
        madeTags = (madeTags - selectedTag.id).toImmutableList()
        viewModelScope.launch(Dispatchers.IO) {
            tagRepository.deleteById(selectedTag.id)
            tags = tagRepository.findAll().toImmutableList()
            if (editMode) dataObserver.post(DataWriteEvent.TransactionsChange)
        }
    }

    private fun updateTagInformation(newTag: Tag) {
        viewModelScope.launch(Dispatchers.IO) {
            tagRepository.save(newTag)
            tags = tagRepository.findAll().toImmutableList()
            if (editMode) dataObserver.post(DataWriteEvent.TransactionsChange)
        }
    }
}
