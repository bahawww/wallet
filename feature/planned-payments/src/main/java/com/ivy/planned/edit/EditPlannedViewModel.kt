package com.ivy.planned.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.AccountId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.AssetCode
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.navigation.AllSchedulesScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Picked
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.planned.list.BillWriter
import com.ivy.planned.list.BillsMemory
import com.ivy.planned.list.WriteResult
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/**
 * One subscription and the form of a new one. A subscription that exists is saved on every change,
 * a new one with "Simpan".
 */
@Suppress("LongParameterList", "TooManyFunctions", "LargeClass")
@Stable
@HiltViewModel
class EditPlannedViewModel @Inject constructor(
    private val loader: PlannedLoader,
    private val store: PlannedStore,
    private val billsUseCase: BillsUseCase,
    private val paymentsLogic: PlannedPaymentsLogic,
    private val writer: BillWriter,
    private val memory: BillsMemory,
    private val sharedPrefs: SharedPrefs,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val nav: Navigation,
) : ComposeViewModel<EditPlannedScreenState, EditPlannedScreenEvent>() {

    // By reference: a new entry is equal to the previous one, and would not be stored
    private var screen by mutableStateOf<EditPlannedScreen?>(null, referentialEqualityPolicy())
    private var refs by mutableStateOf<PlannedRefs?>(null)
    private var rule by mutableStateOf(ruleOf(EditPlannedScreen(null, TransactionType.EXPENSE)))
    private var tags by mutableStateOf<Set<UUID>>(emptySet())
    private var madeTags by mutableStateOf<Set<UUID>>(emptySet())
    private var draft by mutableStateOf<PayDraft?>(null)

    /** The form as it was opened. */
    private var opened by mutableStateOf<Pair<PlannedPaymentRule, Set<UUID>>>(rule to tags)

    /** The category that each type had, for as long as the screen is open. */
    private val categoryOfType = mutableMapOf<TransactionType, UUID?>()

    // What is read while a change is being saved can be older than what the screen shows
    private var pendingSaves = 0

    // A second tap must not save twice
    private var isSaving = false

    private val loadMutex = Mutex()
    private val saveMutex = Mutex()

    private val isNew: Boolean get() = screen?.plannedPaymentRuleId == null

    @Composable
    override fun uiState(): EditPlannedScreenState {
        LaunchedEffect(Unit) {
            // A payment can be undone, or paid from a notification
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange) viewModelScope.launch { reload() }
            }
        }
        val state by remember { derivedStateOf { content().toState() } }
        return state
    }

    private fun content(): PlannedContent = PlannedContent(
        refs = refs,
        rule = rule,
        tags = tags,
        isNew = isNew,
        madeTags = madeTags,
        draft = draft,
        isChanged = isNew && (rule to tags) != opened,
        today = refs?.bills?.money?.today ?: timeProvider.localDateNow(),
        zone = timeProvider.getZoneId(),
    )

    /** False while the state is still, or already, that of another entry. */
    fun isShowing(screen: EditPlannedScreen): Boolean = this.screen === screen

    fun start(screen: EditPlannedScreen) {
        // Again after a rotation or the way back from another screen: what was entered must stay
        if (this.screen !== screen) {
            this.screen = screen
            refs = null
            rule = ruleOf(screen)
            tags = screen.tagIds.toSet()
            opened = rule to tags
            madeTags = emptySet()
            draft = null
            categoryOfType.clear()
            isSaving = false
        }
        viewModelScope.launch { reload() }
    }

    /** What is known about the entry before anything is read. */
    private fun ruleOf(screen: EditPlannedScreen): PlannedPaymentRule {
        val isOnce = screen.oneTime == true
        val day = screen.startDate ?: defaultStart(timeProvider.localDateNow())
        return PlannedPaymentRule(
            id = screen.plannedPaymentRuleId ?: UUID.randomUUID(),
            startDate = startAt(day, old = null, zone = timeProvider.getZoneId()),
            intervalN = if (isOnce) null else screen.intervalN ?: 1,
            intervalType = if (isOnce) null else screen.intervalType ?: IntervalType.MONTH,
            oneTime = isOnce,
            // A transfer repeats as an expense, there are no planned transfers
            type = screen.type.takeUnless { it == TransactionType.TRANSFER } ?: TransactionType.EXPENSE,
            accountId = screen.accountId ?: NoAccount,
            amount = screen.amount ?: 0.0,
            categoryId = screen.categoryId,
            title = screen.title,
            description = screen.description,
        )
    }

    private suspend fun reload() {
        loadMutex.withLock {
            val shown = screen ?: return
            val loaded = loader.load()
            if (screen !== shown) return
            if (shown.plannedPaymentRuleId == null) {
                if (refs == null) fillDefaults(shown, loaded)
                refs = loaded
            } else {
                show(shown, loaded)
            }
        }
    }

    private fun show(shown: EditPlannedScreen, loaded: PlannedRefs) {
        val stored = loaded.bills.rules.find { it.id == shown.plannedPaymentRuleId }
        if (stored == null) {
            // Deleted meanwhile, opened from an old notification
            if (nav.currentScreen === shown) goBackToBills()
            return
        }
        if (pendingSaves == 0) {
            rule = stored
            tags = loaded.tagged[stored.id].orEmpty()
        }
        refs = loaded
    }

    /** The account and the category of a new one, where the screen that opened the form named none. */
    private fun fillDefaults(shown: EditPlannedScreen, loaded: PlannedRefs) {
        val account = rule.accountId.takeIf { loaded.bills.accounts.containsKey(AccountId(it)) }
            ?: loaded.accounts.firstOrNull()?.id?.value
            ?: NoAccount
        // A copy without a category stays without one
        val isCopy = shown.fromEntry || shown.oneTime != null
        val category = rule.categoryId
            ?: defaultCategory(loaded.categories(rule.type), rule.type).takeUnless { isCopy }
        rule = rule.copy(accountId = account, categoryId = category)
        opened = opened.first.copy(accountId = account, categoryId = category) to opened.second
    }

    override fun onEvent(event: EditPlannedScreenEvent) {
        when (event) {
            EditPlannedScreenEvent.Back -> if (isNew) nav.back() else goBackToBills()
            is EditPlannedScreenEvent.Open -> nav.navigateTo(event.screen)
            is EditPlannedScreenEvent.OnPicked -> take(event)
            is EditPlannedScreenEvent.OnChange -> change(event.change, event.onProblem)
            is EditPlannedScreenEvent.OnTags -> setTags(event.selected, event.newName)
            is EditPlannedScreenEvent.OnCreateTag -> createTag(event.name)
            is EditPlannedScreenEvent.OnRenameTag -> renameTag(event.id, event.name)
            is EditPlannedScreenEvent.OnDeleteTag -> deleteTag(event.id)
            EditPlannedScreenEvent.OnCopy -> copy()
            is EditPlannedScreenEvent.OnSave -> create(event)
            EditPlannedScreenEvent.OnOpenBill -> openBill()
            EditPlannedScreenEvent.OnCloseBill -> draft = null
            is EditPlannedScreenEvent.OnBill -> changeBill(event.change, event.onProblem)
            is EditPlannedScreenEvent.OnPay -> pay(event.onResult)
            is EditPlannedScreenEvent.OnSkip -> skip(event.onResult)
            is EditPlannedScreenEvent.OnStop -> stop(event.onResult)
            is EditPlannedScreenEvent.OnResume -> resume(event.onResult)
        }
    }

    private fun take(event: EditPlannedScreenEvent.OnPicked) {
        viewModelScope.launch {
            // The new one has to be known first
            reload()
            val change = when (val picked = event.picked) {
                is Picked.Account -> PlannedChange.Account(picked.id)
                is Picked.Category -> PlannedChange.Category(picked.id)
            }
            change(change, event.onProblem)
        }
    }

    private fun change(change: PlannedChange, onProblem: (PlannedProblem) -> Unit) {
        val before = rule
        val after = changed(before, change)
        if (after == null) {
            onProblem(PlannedProblem.NoRate)
        } else if (after != before) {
            rule = after
            if (!isNew) saveChange(before, change, onProblem)
        }
    }

    private fun saveChange(before: PlannedPaymentRule, change: PlannedChange, onProblem: (PlannedProblem) -> Unit) {
        val after = rule
        val isSchedule = change is PlannedChange.Schedule || change is PlannedChange.Date
        save(
            write = { if (isSchedule) store.reschedule(after) else store.update(after) },
            onFailed = {
                if (rule == after) rule = before
                onProblem(PlannedProblem.NotSaved { change(change, onProblem) })
            }
        )
    }

    private fun save(write: suspend () -> Unit, onFailed: () -> Unit) {
        pendingSaves++
        viewModelScope.launch {
            try {
                saveMutex.withLock { write() }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                onFailed()
            } finally {
                pendingSaves--
            }
            reload()
        }
    }

    /** Null without the rate that the change needs. */
    private fun changed(rule: PlannedPaymentRule, change: PlannedChange): PlannedPaymentRule? =
        when (change) {
            is PlannedChange.Amount -> rule.copy(amount = change.amount)
            // The box of the form keeps the spaces while the name is typed
            is PlannedChange.Title -> rule.copy(title = if (isNew) change.title else change.title.tidied())
            is PlannedChange.Note -> rule.copy(description = change.note.tidied())
            is PlannedChange.Account -> withAccount(rule, change.id)
            is PlannedChange.Category -> rule.copy(categoryId = change.id)
            is PlannedChange.Type -> withType(rule, change.type)
            is PlannedChange.Schedule -> withSchedule(rule, change)
            is PlannedChange.Date -> rule.copy(
                startDate = startAt(change.date, rule.startDate.takeUnless { isNew }, timeProvider.getZoneId())
            )
        }

    private fun String.tidied(): String? = trim().ifEmpty { null }

    /** The price of a subscription moves to the currency of the account, the typed number of a form stays. */
    private fun withAccount(rule: PlannedPaymentRule, id: UUID): PlannedPaymentRule? {
        val bills = refs?.bills
        val to = bills?.accounts?.get(AccountId(id))?.asset
        if (isNew || bills == null || to == null) return rule.copy(accountId = id)
        val from: AssetCode = bills.accounts[AccountId(rule.accountId)]?.asset ?: bills.money.base
        return bills.money.convert(rule.amount, from, to)?.let { rule.copy(accountId = id, amount = it) }
    }

    private fun withType(rule: PlannedPaymentRule, type: TransactionType): PlannedPaymentRule {
        if (type == rule.type) return rule
        categoryOfType[rule.type] = rule.categoryId
        val options = refs?.categories(type).orEmpty()
        val category = when {
            isNew -> defaultCategory(options, type)
            type in categoryOfType -> categoryOfType[type]
            else -> options.firstOrNull()?.id?.value
        }
        return rule.copy(type = type, categoryId = category)
    }

    /** The next date of a subscription stays where it is, the new schedule starts there. */
    private fun withSchedule(rule: PlannedPaymentRule, change: PlannedChange.Schedule): PlannedPaymentRule {
        val repeated = rule.repeating(change.every)
        val next = refs?.bills?.takeUnless { isNew }?.next(rule)?.bill?.due
        val isSame = repeated.copy(startDate = rule.startDate) == rule
        return if (next == null || isSame) {
            repeated
        } else {
            repeated.copy(startDate = startAt(next, rule.startDate, timeProvider.getZoneId()))
        }
    }

    private fun setTags(selected: Set<UUID>, newName: String?) {
        val before = tags
        tags = selected
        madeTags = emptySet()
        val ruleId = rule.id.takeUnless { isNew }
        if (newName == null && ruleId == null) return
        save(
            write = {
                val made = newName?.let { store.createTag(it) }
                if (made != null) tags = selected + made
                if (ruleId != null) store.setTags(ruleId, before, selected + listOfNotNull(made))
            },
            onFailed = { tags = before }
        )
    }

    private fun createTag(name: String) {
        viewModelScope.launch {
            store.createTag(name)?.let { madeTags = madeTags + it }
            reload()
        }
    }

    private fun renameTag(id: UUID, name: String) {
        viewModelScope.launch {
            val kept = store.renameTag(id, name)
            if (id in tags) tags = tags - id + kept
            if (id in madeTags) madeTags = madeTags - id + kept
            reload()
        }
    }

    private fun deleteTag(id: UUID) {
        viewModelScope.launch {
            store.deleteTag(id)
            tags = tags - id
            madeTags = madeTags - id
            reload()
        }
    }

    /** The form with everything of this one. It starts with the next date, not before this month. */
    private fun copy() {
        val bills = refs?.bills ?: return
        val today = bills.money.today
        val since = if (rule.isDeleted) today else today.withDayOfMonth(1)
        val first = firstDate(since)
        val next = bills.takeUnless { rule.isDeleted }?.next(rule)?.bill?.due
        nav.navigateTo(
            EditPlannedScreen(
                plannedPaymentRuleId = null,
                type = rule.type,
                amount = rule.amount,
                accountId = rule.accountId,
                categoryId = rule.categoryId,
                title = rule.title,
                description = rule.description,
                intervalN = rule.intervalN,
                intervalType = rule.intervalType,
                oneTime = rule.oneTime,
                startDate = if (next != null && next > first) next else first,
                tagIds = tags.toList(),
            )
        )
    }

    private fun firstDate(since: LocalDate): LocalDate {
        val zone = timeProvider.getZoneId()
        val occurrence = refs?.bills?.occurrences?.invoke(rule)
        val dates = if (occurrence == null) {
            listOfNotNull(rule.startDate).asSequence()
        } else {
            generateSequence(0) { it + 1 }.map(occurrence)
        }
        return dates.map { it.atZone(zone).toLocalDate() }.firstOrNull { it >= since } ?: since
    }

    private fun create(event: EditPlannedScreenEvent.OnSave) {
        val shown = screen ?: return
        val hasAccount = refs?.bills?.accounts?.containsKey(AccountId(rule.accountId)) == true
        val isComplete = event.amount > 0 && !rule.title.isNullOrBlank() && hasAccount
        if (isSaving || !isComplete) return
        isSaving = true
        val new = rule.copy(
            amount = event.amount,
            title = rule.title?.tidied(),
            isSynced = false,
        )
        rule = new
        viewModelScope.launch {
            try {
                val isFirst = store.isFirst()
                store.create(new, tags)
                showInBills(shown, new, isFirst, event.canNotify)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                isSaving = false
                event.onProblem(PlannedProblem.NotSaved { onEvent(event) })
            }
        }
    }

    private fun showInBills(
        shown: EditPlannedScreen,
        new: PlannedPaymentRule,
        isFirst: Boolean,
        canNotify: Boolean,
    ) {
        val isNotifying = canNotify && sharedPrefs.getBoolean(SharedPrefs.NOTIF_BILLS, false)
        val start = new.startDate?.atZone(timeProvider.getZoneId())?.toLocalDate() ?: return
        memory.show(
            day = start,
            asksNotification = isFirst && !isNotifying &&
                !sharedPrefs.getBoolean(SharedPrefs.NOTIF_ASKED, false),
        )
        // A slow save of a form that was already left must not close another screen
        if (nav.currentScreen !== shown) return
        nav.backTo(PlannedPaymentsScreen) {
            // The new transaction that was turned into this subscription is not wanted anymore
            shown.fromEntry && it is EditTransactionScreen && it.initialTransactionId == null
        }
    }

    private fun openBill() {
        val bills = refs?.bills ?: return
        val bill = bills.next(rule)?.bill ?: return
        draft = bills.draftOf(rule, bill)
    }

    private fun changeBill(change: PayChange, onProblem: (PlannedProblem) -> Unit) {
        val old = draft ?: return
        val new = when (change) {
            is PayChange.Amount -> old.withAmount(change.amount)
            is PayChange.Account -> old.withAccount(change.id)
            is PayChange.Time -> old.copy(time = change.time)
            is PayChange.Note -> old.copy(note = change.note.tidied())
        }
        if (new == null) onProblem(PlannedProblem.NoRate) else draft = new
    }

    /** In the currency that the draft has. */
    private fun PayDraft.withAmount(amount: Double): PayDraft {
        val money = refs?.bills?.money
        val asset = AssetCode.unsafe(bill.currency)
        val converted = money?.takeIf { asset != it.base }?.inBase(amount, asset)
        return copy(bill = bill.copy(amount = amount, converted = converted))
    }

    /** Another currency: the amount at the rate of today. Null without a rate, the account stays then. */
    private fun PayDraft.withAccount(id: UUID): PayDraft? {
        val bills = refs?.bills
        val account = bills?.accounts?.get(AccountId(id)) ?: return this
        return bills.money.convert(bill.amount, AssetCode.unsafe(bill.currency), account.asset)?.let { amount ->
            val moved = bill.copy(currency = account.asset.code, account = account.name.value)
            copy(accountId = id, bill = moved).withAmount(amount)
        }
    }

    private fun pay(onResult: (WriteResult) -> Unit) {
        val bills = refs?.bills ?: return
        val paid = draft ?: return
        val unsaved = bills.unsaved(rule, paid.bill)
        val zone = timeProvider.getZoneId()
        draft = null
        // A payment that comes once is over with it
        if (rule.oneTime) leave()
        writer.write(onResult) {
            unsaved?.let { store.save(it) }
            billsUseCase.pay(paid.bill.id) { it.paidAs(paid, zone) }
        }
    }

    private fun skip(onResult: (WriteResult) -> Unit) {
        val bills = refs?.bills ?: return
        val bill = draft?.bill ?: bills.next(rule)?.bill ?: return
        val unsaved = bills.unsaved(rule, bill)
        draft = null
        if (rule.oneTime) leave() else memory.clearDay()
        writer.write(onResult) {
            unsaved?.let { store.save(it) }
            billsUseCase.skip(listOf(bill.id))
        }
    }

    private fun stop(onResult: (WriteResult) -> Unit) {
        val id = rule.id
        leave()
        writer.write(onResult) { billsUseCase.stop(id) }
    }

    private fun resume(onResult: (WriteResult) -> Unit) {
        val id = rule.id
        writer.write(onResult) {
            paymentsLogic.resume(id)
            null
        }
    }

    /** Back after Stop, or after what ends the subscription. */
    private fun leave() {
        // The date may have lost its mark
        memory.clearDay()
        goBackToBills()
    }

    /** Langganan or Semua jadwal is below. A subscription can also be opened from Beranda or a notification. */
    fun isListBelow(): Boolean {
        var isBelow = false
        // Nothing is dropped: this is the way to see what is below
        nav.forget {
            if (it == PlannedPaymentsScreen || it == AllSchedulesScreen) isBelow = true
            false
        }
        return isBelow
    }

    private fun goBackToBills() {
        if (isListBelow()) nav.back() else nav.backTo(PlannedPaymentsScreen)
    }
}
