package com.ivy.planned.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.design.utils.hideKeyboard
import com.ivy.legacy.ui.component.edit.AccountRow
import com.ivy.legacy.ui.component.edit.AccountSheet
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.CategoryChoice
import com.ivy.legacy.ui.component.edit.DayRow
import com.ivy.legacy.ui.component.edit.DeleteEntryButton
import com.ivy.legacy.ui.component.edit.DeleteSheet
import com.ivy.legacy.ui.component.edit.EntryAmount
import com.ivy.legacy.ui.component.edit.EntryInputFrame
import com.ivy.legacy.ui.component.edit.EntryRow
import com.ivy.legacy.ui.component.edit.NameRow
import com.ivy.legacy.ui.component.edit.NameSheet
import com.ivy.legacy.ui.component.edit.NoteRow
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.RecurringRuleModal
import com.ivy.wallet.ui.theme.modal.RecurringRuleModalData
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.DescriptionModal

@Composable
fun BoxWithConstraintsScope.EditPlannedScreen(screen: EditPlannedScreen) {
    val viewModel: EditPlannedViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) viewModel.start(screen)
    }

    val started = uiState.takeIf { viewModel.isShowing(screen) }
    // While the screen moves away the view model can already load another payment
    val last = remember { Ref<EditPlannedScreenState>() }
    if (started?.isLoading == false) last.value = started

    PlannedInput(
        screen = screen,
        type = started?.transactionType ?: last.value?.transactionType ?: screen.type,
        state = last.value,
        onEvent = remember(viewModel, screen) {
            { event -> if (viewModel.isShowing(screen)) viewModel.onEvent(event) }
        }
    )
}

private val PlannedTypes = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

private enum class PlannedSheet { Account, Delete, Discard, Name, Note }

/**
 * A payment that comes later, once or again and again. One that exists is saved on every change, and
 * its amount as soon as the screen is left.
 *
 * @param type can be changed while the payment still loads.
 * @param state null while the payment loads.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun BoxWithConstraintsScope.PlannedInput(
    screen: EditPlannedScreen,
    type: TransactionType,
    state: EditPlannedScreenState?,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    entry: AmountEntry = rememberAmountEntry(),
) {
    val nav = navigation()
    val view = LocalView.current
    val isNew = screen.plannedPaymentRuleId == null
    val amount = state?.amount ?: screen.amount ?: 0.0
    // The keys do not change after the payment has loaded
    val currency = state?.currency ?: remember { IvyCurrency.getDefault().code }
    val hasRule = state != null && hasRecurringRule(
        startDate = state.startDate,
        intervalN = state.intervalN,
        intervalType = state.intervalType,
        oneTime = state.oneTime
    )

    var sheet: PlannedSheet? by remember { mutableStateOf(null) }
    var category: CategoryModalData? by remember { mutableStateOf(null) }
    var account: AccountModalData? by remember { mutableStateOf(null) }
    var rule: RecurringRuleModalData? by remember { mutableStateOf(null) }
    val showRule = {
        rule = RecurringRuleModalData(
            initialStartDate = state?.startDate,
            initialIntervalN = state?.intervalN,
            initialIntervalType = state?.intervalType,
            initialOneTime = state?.oneTime == true
        )
    }
    val save = {
        view.hideKeyboard()
        if (hasRule) onEvent(EditPlannedScreenEvent.OnSave(entry.value(amount))) else showRule()
    }

    val hasTypedAmount by remember(entry, amount) {
        derivedStateOf {
            entry.draft != null && entry.value(amount) > 0 && entry.value(amount) != amount
        }
    }
    val isUnsaved = isNew && (
        amount > 0 || hasTypedAmount || !state?.title.isNullOrBlank() || !state?.description.isNullOrBlank()
        )
    val leave: () -> Unit = {
        when {
            isUnsaved -> sheet = PlannedSheet.Discard
            hasTypedAmount -> save()
            else -> nav.back()
        }
    }
    // A screen that closes must not take the back press of the one below
    BackHandler(
        enabled = (isUnsaved || hasTypedAmount) && nav.currentScreen == screen,
        onBack = leave
    )

    val name = state?.title?.takeIf { it.isNotBlank() }
        ?: state?.category?.name?.value
        ?: stringResource(R.string.planned_payments)
    EntryInputFrame(
        title = when {
            isNew -> stringResource(R.string.new_planned_payment)
            state == null -> ""
            else -> name
        },
        type = type,
        types = PlannedTypes,
        amount = EntryAmount(
            entry = entry,
            amount = amount,
            currency = currency,
            canSave = state != null,
            saveTestTag = "editPlannedScreen_set",
            onSave = save,
            shownCurrency = state?.currency?.takeIf { it != state.baseCurrency }
        ),
        rows = plannedRows(
            state = state,
            hasRule = hasRule,
            onAccount = { sheet = PlannedSheet.Account },
            onRule = { if (state != null) showRule() },
            onName = { sheet = PlannedSheet.Name },
            onNote = { sheet = PlannedSheet.Note }
        ),
        onBack = leave,
        onTypeChange = { onEvent(EditPlannedScreenEvent.OnSetTransactionType(it)) },
        actions = {
            if (!isNew) DeleteEntryButton { if (state != null) sheet = PlannedSheet.Delete }
        }
    ) {
        CategoryChoice(
            categories = state?.categories.orEmpty(),
            selected = state?.category,
            isKnown = state != null,
            onSelect = { onEvent(EditPlannedScreenEvent.OnCategoryChanged(it)) },
            onEdit = { category = CategoryModalData(it) },
            onAdd = { category = CategoryModalData(null) }
        )
    }

    if (state == null) return
    // A transaction that is turned into a planned payment only misses its date
    LaunchedEffect(Unit) {
        if (isNew && screen.mandatoryFilled() && !hasRule) showRule()
    }

    AccountSheet(
        visible = sheet == PlannedSheet.Account,
        title = stringResource(R.string.account),
        accounts = state.accounts,
        selected = state.account,
        onSelect = { onEvent(EditPlannedScreenEvent.OnAccountChanged(it)) },
        onAdd = {
            account = AccountModalData(account = null, baseCurrency = state.currency, balance = 0.0)
        },
        dismiss = { sheet = null }
    )
    NameSheet(
        visible = sheet == PlannedSheet.Name,
        name = state.title,
        suggestions = emptySet(),
        onType = {},
        onSave = { if (it != state.title.orEmpty()) onEvent(EditPlannedScreenEvent.OnTitleChanged(it)) },
        dismiss = { sheet = null }
    )
    DescriptionModal(
        visible = sheet == PlannedSheet.Note,
        title = stringResource(R.string.note),
        description = state.description,
        onDescriptionChanged = { onEvent(EditPlannedScreenEvent.OnDescriptionChanged(it)) },
        dismiss = { sheet = null }
    )
    RecurringRuleModal(
        modal = rule,
        onRuleChanged = { startDate, oneTime, intervalN, intervalType ->
            onEvent(EditPlannedScreenEvent.OnRuleChanged(startDate, oneTime, intervalN, intervalType))
        },
        dismiss = { rule = null }
    )
    DeleteSheet(
        visible = sheet == PlannedSheet.Delete,
        name = name,
        description = stringResource(R.string.planned_payment_confirm_deletion_description),
        onDelete = { onEvent(EditPlannedScreenEvent.OnDelete) },
        dismiss = { sheet = null }
    )
    DeleteModal(
        visible = sheet == PlannedSheet.Discard,
        title = stringResource(R.string.discard_entry_title),
        description = stringResource(R.string.discard_entry_description),
        buttonText = stringResource(R.string.discard),
        dismiss = { sheet = null }
    ) {
        sheet = null
        nav.back()
    }
    CategoryModal(
        modal = category,
        onCreateCategory = { onEvent(EditPlannedScreenEvent.OnCreateCategory(it)) },
        onEditCategory = { onEvent(EditPlannedScreenEvent.OnEditCategory(it)) },
        dismiss = { category = null }
    )
    AccountModal(
        modal = account,
        onCreateAccount = { onEvent(EditPlannedScreenEvent.OnCreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { account = null }
    )
}

private fun plannedRows(
    state: EditPlannedScreenState?,
    hasRule: Boolean,
    onAccount: () -> Unit,
    onRule: () -> Unit,
    onName: () -> Unit,
    onNote: () -> Unit,
): List<EntryRow> = listOf(
    { index, count ->
        AccountRow(index, count, state?.account, isKnown = state != null, onClick = onAccount)
    },
    { index, count ->
        DayRow(
            index = index,
            count = count,
            date = state?.startDate?.toLocalDate().takeIf { hasRule },
            label = stringResource(
                if (state?.oneTime == true) R.string.csv_col_date else R.string.starts_on
            ),
            onClick = onRule
        )
    },
    { index, count ->
        RepeatsRow(
            index = index,
            count = count,
            hasRule = hasRule,
            intervalN = state?.intervalN,
            intervalType = state?.intervalType,
            oneTime = state?.oneTime == true,
            onClick = onRule
        )
    },
    { index, count -> NameRow(index, count, state?.title, onClick = onName) },
    { index, count -> NoteRow(index, count, state?.description, onClick = onNote) }
)
