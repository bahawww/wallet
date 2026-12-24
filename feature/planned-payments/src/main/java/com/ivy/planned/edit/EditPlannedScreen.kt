package com.ivy.planned.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.IntervalType
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.edit.AccountStrip
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.CategoryStrip
import com.ivy.legacy.ui.component.edit.DescriptionRow
import com.ivy.legacy.ui.component.edit.EditAction
import com.ivy.legacy.ui.component.edit.EditMoneyScaffold
import com.ivy.legacy.ui.component.edit.EditRows
import com.ivy.legacy.ui.component.edit.EntryContent
import com.ivy.legacy.ui.component.edit.EntryForm
import com.ivy.legacy.ui.component.edit.EntryFrame
import com.ivy.legacy.ui.component.edit.TitleRow
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.wallet.ui.theme.components.DeleteButton
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.RecurringRuleModal
import com.ivy.wallet.ui.theme.modal.RecurringRuleModalData
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.ChooseCategoryModal
import com.ivy.wallet.ui.theme.modal.edit.DescriptionModal
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.EditPlannedScreen(screen: EditPlannedScreen) {
    val viewModel: EditPlannedViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) viewModel.start(screen)
    }

    val nav = navigation()
    val isNew = screen.plannedPaymentRuleId == null
    val started = uiState.takeIf { viewModel.isShowing(screen) }
    val typed = started.takeIf { isNew }
    val amount = typed?.amount ?: screen.amount ?: 0.0

    EntryForm(
        loaded = started?.takeIf { !it.isLoading },
        frame = EntryFrame(
            type = typed?.transactionType ?: screen.type,
            types = PlannedTypes,
            isNew = isNew,
            // A transaction that is turned into a planned payment has its amount already
            isKeypadOpen = isNew && amount == 0.0,
            action = EditAction(
                stringResource(R.string.save),
                R.drawable.ic_check,
                "editPlannedScreen_set"
            ) {},
            onBack = { nav.back() },
            amount = amount,
            onAmountChange = {
                if (viewModel.isShowing(screen)) {
                    viewModel.onEvent(EditPlannedScreenEvent.OnAmountChanged(it))
                }
            },
            onTypeChange = {
                if (viewModel.isShowing(screen)) {
                    viewModel.onEvent(EditPlannedScreenEvent.OnSetTransactionType(it))
                }
            }
        )
    ) { shown, entry ->
        entryContent(
            screen = screen,
            state = shown,
            entry = entry,
            onEvent = viewModel::onEvent
        )
    }
}

private val PlannedTypes = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

@Suppress("LongMethod")
@ExperimentalFoundationApi
@Composable
private fun BoxWithConstraintsScope.entryContent(
    screen: EditPlannedScreen,
    state: EditPlannedScreenState,
    entry: AmountEntry,
    onEvent: (EditPlannedScreenEvent) -> Unit,
): EntryContent {
    var title by rememberSaveable(state.initialTitle, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(selectEndTextFieldValue(state.initialTitle))
    }
    var discardModalVisible by remember { mutableStateOf(false) }

    val nav = navigation()
    val isNew = screen.plannedPaymentRuleId == null
    val hasRule = hasRecurringRule(
        startDate = state.startDate,
        intervalN = state.intervalN,
        intervalType = state.intervalType,
        oneTime = state.oneTime
    )
    val showRule = {
        onEvent(
            EditPlannedScreenEvent.OnRecurringRuleModalDataChanged(
                RecurringRuleModalData(
                    initialStartDate = state.startDate,
                    initialIntervalN = state.intervalN,
                    initialIntervalType = state.intervalType,
                    initialOneTime = state.oneTime
                )
            )
        )
    }
    val save = {
        entry.close()
        if (hasRule) onEvent(EditPlannedScreenEvent.OnSave()) else showRule()
    }

    // An existing payment is saved on every change, a new one would be lost
    val isUnsaved = isNew &&
        (state.amount > 0 || title.text.isNotBlank() || !state.description.isNullOrBlank())
    val hasTypedAmount = !isNew && entry.draft != null
    val leave = {
        when {
            isUnsaved -> discardModalVisible = true
            hasTypedAmount -> save()
            else -> {
                nav.back()
                Unit
            }
        }
    }
    // A screen that closes must not take the back press of the one below
    BackHandler(
        enabled = (isUnsaved || hasTypedAmount) && nav.currentScreen == screen,
        onBack = leave
    )

    val content = EntryContent(
        type = state.transactionType,
        types = PlannedTypes,
        onTypeChange = { onEvent(EditPlannedScreenEvent.OnSetTransactionType(it)) },
        amount = state.amount,
        currency = state.currency,
        entry = entry,
        action = EditAction(
            label = stringResource(R.string.save),
            icon = R.drawable.ic_check,
            testTag = "editPlannedScreen_set",
            onClick = save
        ),
        onBack = leave,
        actions = if (isNew) {
            null
        } else {
            {
                DeleteButton {
                    onEvent(EditPlannedScreenEvent.OnDeleteTransactionModalVisible(true))
                }
            }
        }
    ) {
        CategoryStrip(
            categories = state.categories,
            selected = state.category,
            onSelect = { onEvent(EditPlannedScreenEvent.OnCategoryChanged(it)) },
            onEdit = {
                onEvent(EditPlannedScreenEvent.OnCategoryModalDataChanged(CategoryModalData(it)))
            },
            onAdd = {
                onEvent(EditPlannedScreenEvent.OnCategoryModalDataChanged(CategoryModalData(null)))
            },
            onShowAll = { onEvent(EditPlannedScreenEvent.OnCategoryModalVisible(true)) }
        )
        Spacer(Modifier.height(8.dp))
        AccountStrip(
            label = stringResource(
                if (state.transactionType == TransactionType.INCOME) {
                    R.string.add_money_to
                } else {
                    R.string.pay_with
                }
            ),
            accounts = state.accounts,
            selected = state.account,
            testTag = "account",
            onSelect = { onEvent(EditPlannedScreenEvent.OnAccountChanged(it)) },
            onAdd = {
                onEvent(
                    EditPlannedScreenEvent.OnAccountModalDataChanged(
                        AccountModalData(
                            account = null,
                            baseCurrency = state.currency,
                            balance = 0.0
                        )
                    )
                )
            }
        )

        Spacer(Modifier.height(16.dp))

        EditRows(
            rows = listOf(
                { index, count ->
                    RecurringRuleRow(
                        index = index,
                        count = count,
                        startDate = state.startDate.takeIf { hasRule },
                        intervalN = state.intervalN,
                        intervalType = state.intervalType,
                        oneTime = state.oneTime,
                        onClick = showRule
                    )
                },
                { index, count ->
                    TitleRow(
                        index = index,
                        count = count,
                        type = state.transactionType,
                        title = title,
                        suggestions = emptySet(),
                        onTitleChange = {
                            val isEdited = it.text != title.text
                            title = it
                            if (isEdited) onEvent(EditPlannedScreenEvent.OnTitleChanged(it.text))
                        },
                        onFocus = entry::close,
                        onDone = { if (state.amount > 0) save() else entry.open() }
                    )
                },
                { index, count ->
                    DescriptionRow(index, count, state.description) {
                        onEvent(EditPlannedScreenEvent.OnDescriptionModalVisible(true))
                    }
                }
            )
        )
    }

    // A transaction that is turned into a planned payment only misses its date
    LaunchedEffect(Unit) {
        if (isNew && screen.mandatoryFilled() && !hasRule) showRule()
    }

    // Modals
    ChooseCategoryModal(
        visible = state.categoryModalVisible,
        initialCategory = state.category,
        categories = state.categories,
        showCategoryModal = {
            onEvent(
                EditPlannedScreenEvent.OnCategoryModalDataChanged(
                    CategoryModalData(it)
                )
            )
        },
        onCategoryChanged = { onEvent(EditPlannedScreenEvent.OnCategoryChanged(it)) },
        dismiss = {
            onEvent(EditPlannedScreenEvent.OnCategoryModalVisible(false))
        }
    )

    CategoryModal(
        modal = state.categoryModalData,
        onCreateCategory = { onEvent(EditPlannedScreenEvent.OnCreateCategory(it)) },
        onEditCategory = {
            onEvent(EditPlannedScreenEvent.OnEditCategory(it))
        },
        dismiss = {
            onEvent(EditPlannedScreenEvent.OnCategoryModalDataChanged(null))
        }
    )

    AccountModal(
        modal = state.accountModalData,
        onCreateAccount = { onEvent(EditPlannedScreenEvent.OnCreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = {
            onEvent(EditPlannedScreenEvent.OnAccountModalDataChanged(null))
        }
    )

    DescriptionModal(
        visible = state.descriptionModalVisible,
        description = state.description,
        onDescriptionChanged = { onEvent(EditPlannedScreenEvent.OnDescriptionChanged(it)) },
        dismiss = {
            onEvent(EditPlannedScreenEvent.OnDescriptionModalVisible(false))
        }
    )

    DeleteModal(
        visible = state.deleteTransactionModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.planned_payment_confirm_deletion_description),
        dismiss = { onEvent(EditPlannedScreenEvent.OnDeleteTransactionModalVisible(false)) }
    ) {
        onEvent(EditPlannedScreenEvent.OnDelete)
    }

    DeleteModal(
        visible = discardModalVisible,
        title = stringResource(R.string.discard_entry_title),
        description = stringResource(R.string.discard_entry_description),
        buttonText = stringResource(R.string.discard),
        dismiss = { discardModalVisible = false }
    ) {
        discardModalVisible = false
        nav.back()
    }

    RecurringRuleModal(
        modal = state.recurringRuleModalData,
        onRuleChanged = { newStartDate, newOneTime, newIntervalN, newIntervalType ->
            onEvent(
                EditPlannedScreenEvent.OnRuleChanged(
                    newStartDate,
                    newOneTime,
                    newIntervalN,
                    newIntervalType
                )
            )
        },
        dismiss = {
            onEvent(EditPlannedScreenEvent.OnRecurringRuleModalDataChanged(null))
        }
    )
    return content
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("MagicNumber")
@Composable
private fun PreviewUi(theme: Theme, isNew: Boolean) {
    IvyWalletPreview(theme) {
        val account = Account(name = "Cash", color = 0xFF14CC9E.toInt(), icon = "cash")
        val content = entryContent(
            screen = EditPlannedScreen(
                plannedPaymentRuleId = if (isNew) null else UUID.randomUUID(),
                type = TransactionType.EXPENSE
            ),
            state = EditPlannedScreenState(
                isLoading = false,
                oneTime = false,
                startDate = LocalDateTime.of(2027, 1, 5, 12, 0).takeUnless { isNew },
                intervalN = 1,
                intervalType = IntervalType.MONTH,
                initialTitle = "Rent".takeUnless { isNew },
                currency = "EUR",
                description = null,
                category = null,
                account = account,
                amount = if (isNew) 0.0 else 850.0,
                transactionType = TransactionType.EXPENSE,
                categories = persistentListOf(),
                accounts = persistentListOf(account),
                categoryModalVisible = false,
                categoryModalData = null,
                accountModalData = null,
                descriptionModalVisible = false,
                deleteTransactionModalVisible = false,
                recurringRuleModalData = null
            ),
            entry = rememberAmountEntry(isNew = isNew, onAmountChange = {}),
            onEvent = {}
        )
        EditMoneyScaffold(content)
    }
}

/** For screenshot testing */
@Composable
fun EditPlannedScreenUiTest(theme: Theme, isNew: Boolean) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        PreviewUi(theme, isNew)
    }
}
