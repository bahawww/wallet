package com.ivy.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.model.looksLikeFeeId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.utils.hideKeyboard
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.EditTransactionDisplayLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.edit.AccountStrip
import com.ivy.legacy.ui.component.edit.AddFeeButton
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.CategoryRow
import com.ivy.legacy.ui.component.edit.CategoryStrip
import com.ivy.legacy.ui.component.edit.DateTimeRow
import com.ivy.legacy.ui.component.edit.DescriptionRow
import com.ivy.legacy.ui.component.edit.DetailRow
import com.ivy.legacy.ui.component.edit.DueDateRow
import com.ivy.legacy.ui.component.edit.EditAction
import com.ivy.legacy.ui.component.edit.EditMoneyScaffold
import com.ivy.legacy.ui.component.edit.EditRows
import com.ivy.legacy.ui.component.edit.EntryContent
import com.ivy.legacy.ui.component.edit.EntryForm
import com.ivy.legacy.ui.component.edit.EntryFrame
import com.ivy.legacy.ui.component.edit.ExchangeRateRow
import com.ivy.legacy.ui.component.edit.FeeRow
import com.ivy.legacy.ui.component.edit.TagsRow
import com.ivy.legacy.ui.component.edit.TitleRow
import com.ivy.legacy.ui.component.edit.isCompactEntry
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.legacy.ui.component.tags.ShowTagModal
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.motion.OpeningPart
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.ui.motion.rememberOpeningParts
import com.ivy.wallet.domain.data.CustomExchangeRateState
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.wallet.ui.theme.components.DeleteButton
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.ChooseCategoryModal
import com.ivy.wallet.ui.theme.modal.edit.DescriptionModal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.EditTransactionScreen(screen: EditTransactionScreen) {
    val viewModel: EditTransactionViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) viewModel.start(screen)
    }
    val view = LocalView.current
    val nav = navigation()
    val isNew = screen.initialTransactionId == null
    val started = uiState.takeIf { viewModel.isShowing(screen) }
    val typed = started.takeIf { isNew }

    EntryForm(
        loaded = started?.takeIf { !it.isLoading },
        frame = EntryFrame(
            type = typed?.transactionType ?: screen.type,
            types = if (screen.isFee) emptyList() else EntryTypes,
            isNew = isNew,
            action = if (isNew) {
                EditAction(stringResource(R.string.add), R.drawable.ic_plus, "modal_add") {}
            } else {
                EditAction(stringResource(R.string.save), R.drawable.ic_check, "modal_save") {}
            },
            onBack = { nav.leaveEntry() },
            amount = typed?.amount ?: 0.0,
            onAmountChange = {
                if (viewModel.isShowing(screen)) {
                    viewModel.onEvent(EditTransactionViewEvent.OnAmountChanged(it))
                }
            },
            onTypeChange = {
                if (viewModel.isShowing(screen)) {
                    viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(it))
                }
            }
        )
    ) { shown, entry ->
        entryContent(
            screen = screen,
            transactionType = shown.transactionType,
            baseCurrency = shown.currency,
            initialTitle = shown.initialTitle,
            titleSuggestions = shown.titleSuggestions,
            description = shown.description,
            dateTime = shown.dateTime,
            category = shown.category,
            account = shown.account,
            toAccount = shown.toAccount,
            dueDate = shown.dueDate,
            amount = shown.amount,
            fee = shown.fee,
            canHaveFee = shown.canHaveFee,
            entry = entry,
            loanData = shown.displayLoanHelper,
            backgroundProcessing = shown.backgroundProcessingStarted,
            customExchangeRateState = shown.customExchangeRateState,

            categories = shown.categories,
            accounts = shown.accounts,
            tags = shown.tags,
            transactionAssociatedTags = shown.transactionAssociatedTags,
            hasChanges = shown.hasChanges,
            onSetDate = {
                viewModel.onEvent(EditTransactionViewEvent.OnChangeDate)
            },
            onSetTime = {
                viewModel.onEvent(EditTransactionViewEvent.OnChangeTime)
            },
            onTitleChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnTitleChanged(it))
            },
            onFeeChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnFeeChanged(it))
            },
            onDescriptionChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnDescriptionChanged(it))
            },
            onCategoryChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnCategoryChanged(it))
            },
            onAccountChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnAccountChanged(it))
            },
            onToAccountChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnToAccountChanged(it))
            },
            onDueDateChange = {
                viewModel.onEvent(EditTransactionViewEvent.OnDueDateChanged(it))
            },
            onSetTransactionType = {
                viewModel.onEvent(EditTransactionViewEvent.OnSetTransactionType(it))
            },
            onCreateCategory = {
                viewModel.onEvent(EditTransactionViewEvent.CreateCategory(it))
            },
            onEditCategory = {
                viewModel.onEvent(EditTransactionViewEvent.EditCategory(it))
            },
            onPayPlannedPayment = {
                viewModel.onEvent(EditTransactionViewEvent.OnPayPlannedPayment)
            },
            onSave = {
                view.hideKeyboard()
                viewModel.onEvent(EditTransactionViewEvent.Save(it))
            },
            onSetHasChanges = {
                viewModel.onEvent(EditTransactionViewEvent.SetHasChanges(it))
            },
            onDelete = {
                viewModel.onEvent(EditTransactionViewEvent.Delete)
            },
            onDuplicate = {
                viewModel.onEvent(EditTransactionViewEvent.Duplicate)
            },
            onSaveAsTemplate = {
                viewModel.onEvent(EditTransactionViewEvent.SaveAsTemplate(it))
            },
            onCreateAccount = {
                viewModel.onEvent(EditTransactionViewEvent.CreateAccount(it))
            },
            onExchangeRateChange = {
                viewModel.onEvent(EditTransactionViewEvent.UpdateExchangeRate(it))
            },
            onTagOperation = {
                viewModel.onEvent(it)
            }
        )
    }
}

/** A fee stays an expense, because its transaction can't find it as anything else. */
internal val EditTransactionScreen.isFee: Boolean
    get() = initialTransactionId?.let { TransactionId(it).looksLikeFeeId() } == true

private val EntryTypes =
    listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

private fun Navigation.leaveEntry() {
    if (backStackEmpty()) {
        // Opened from the widget
        resetBackStack()
        navigateTo(MainScreen)
    } else {
        back()
    }
}

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ExperimentalFoundationApi
@Composable
private fun BoxWithConstraintsScope.entryContent(
    screen: EditTransactionScreen,
    transactionType: TransactionType,
    baseCurrency: String,
    initialTitle: String?,
    titleSuggestions: ImmutableSet<String>,
    description: String?,
    category: Category?,
    dateTime: Instant?,
    account: Account?,
    toAccount: Account?,
    dueDate: Instant?,
    amount: Double,
    fee: Double?,
    canHaveFee: Boolean,
    entry: AmountEntry,

    customExchangeRateState: CustomExchangeRateState,
    categories: ImmutableList<Category>,
    accounts: ImmutableList<Account>,
    tags: ImmutableList<Tag>,
    transactionAssociatedTags: ImmutableList<TagId>,
    onTitleChange: (String?) -> Unit,
    onFeeChange: (Double) -> Unit,
    onDescriptionChange: (String?) -> Unit,
    onCategoryChange: (Category?) -> Unit,
    onAccountChange: (Account) -> Unit,
    onToAccountChange: (Account) -> Unit,
    onDueDateChange: (LocalDateTime?) -> Unit,
    onSetDate: () -> Unit,
    onSetTime: () -> Unit,
    onSetTransactionType: (TransactionType) -> Unit,

    onCreateCategory: (CreateCategoryData) -> Unit,
    onEditCategory: (Category) -> Unit,
    onPayPlannedPayment: () -> Unit,
    onSave: (closeScreen: Boolean) -> Unit,
    onSetHasChanges: (hasChanges: Boolean) -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onSaveAsTemplate: (amount: Double) -> Unit,
    onCreateAccount: (CreateAccountData) -> Unit,
    onExchangeRateChange: (Double?) -> Unit = { },
    onTagOperation: (EditTransactionViewEvent.TagEvent) -> Unit = {},
    loanData: EditTransactionDisplayLoan = EditTransactionDisplayLoan(),
    backgroundProcessing: Boolean = false,
    hasChanges: Boolean = false,

    ): EntryContent {
    val parts = rememberOpeningParts(afterMovement = true)
    val hasFields by remember(parts) { derivedStateOf { parts.intValue > 1 } }
    val fieldsAlpha = animateFloatAsState(
        targetValue = if (hasFields) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "fields"
    )
    var chooseCategoryModalVisible by remember { mutableStateOf(false) }
    var tagModelVisible by remember { mutableStateOf(false) }
    var categoryModalData: CategoryModalData? by remember { mutableStateOf(null) }
    var accountModalData: AccountModalData? by remember { mutableStateOf(null) }
    var descriptionModalVisible by remember { mutableStateOf(false) }
    var deleteTrnModalVisible by remember { mutableStateOf(false) }
    var discardModalVisible by remember { mutableStateOf(false) }
    var exchangeRateAmountModalShown by remember { mutableStateOf(false) }
    var feeModalShown by remember { mutableStateOf(false) }
    var newLoanAccount: Account? by remember { mutableStateOf(null) }

    val exchangeRateModalId = remember(customExchangeRateState.exchangeRate) { UUID.randomUUID() }
    val feeModalId = remember(fee) { UUID.randomUUID() }
    var title by rememberSaveable(initialTitle, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(selectEndTextFieldValue(initialTitle))
    }

    val isNew = screen.initialTransactionId == null
    val nav = navigation()
    val ivyContext = ivyWalletCtx()
    val timeConverter = LocalTimeConverter.current
    val associatedTags = remember(tags, transactionAssociatedTags) {
        tags.filter { it.id in transactionAssociatedTags }.map { it.name.value }
    }

    // An existing transaction is saved on every change, a new one would be lost
    val isUnsaved = isNew &&
        (amount > 0 || fee != null || title.text.isNotBlank() || !description.isNullOrBlank())
    val hasTypedAmount = !isNew && entry.draft != null
    val leave = {
        when {
            isUnsaved -> discardModalVisible = true
            hasTypedAmount -> {
                entry.close()
                onSave(true)
            }

            else -> nav.leaveEntry()
        }
    }
    // A screen that closes must not take the back press of the one below
    BackHandler(
        enabled = (isUnsaved || hasTypedAmount) && nav.currentScreen == screen,
        onBack = leave
    )

    val isCompact = isCompactEntry()
    // Banks charge for transfers. Elsewhere a fee is rare, and an empty row would push the date away.
    val showsFeeRow = canHaveFee && (transactionType == TransactionType.TRANSFER || fee != null)

    val content = EntryContent(
        type = transactionType,
        types = if (loanData.isLoanRecord || screen.isFee) {
            emptyList()
        } else {
            EntryTypes
        },
        onTypeChange = onSetTransactionType,
        amount = amount,
        currency = baseCurrency,
        entry = entry,
        convertedAmount = customExchangeRateState.convertedAmount
            ?.takeIf { transactionType == TransactionType.TRANSFER && customExchangeRateState.showCard }
            ?.let {
                val toCurrency = customExchangeRateState.toCurrencyCode.orEmpty()
                "${it.format(toCurrency)} $toCurrency"
            },
        action = when {
            isNew -> EditAction(stringResource(R.string.add), R.drawable.ic_plus, "modal_add") {
                onSave(true)
            }

            dueDate == null -> EditAction(
                stringResource(R.string.save),
                R.drawable.ic_check,
                "modal_save"
            ) {
                entry.close()
                onSave(true)
            }

            entry.draft != null -> EditAction(
                stringResource(R.string.save),
                R.drawable.ic_check,
                "modal_save"
            ) {
                // Closing saves the amount. Paying is a separate tap on the saved amount.
                entry.close()
            }

            hasChanges -> EditAction(
                stringResource(R.string.save),
                R.drawable.ic_check,
                "modal_save"
            ) {
                onSave(false)
                onSetHasChanges(false)
            }

            else -> EditAction(
                stringResource(
                    if (transactionType == TransactionType.EXPENSE) R.string.pay else R.string.get
                ),
                R.drawable.ic_check,
                "modal_check"
            ) {
                onPayPlannedPayment()
            }
        },
        onBack = leave,
        actions = if (isNew) {
            null
        } else {
            {
                val enteredAmount = entry.value(amount)
                IconButton(
                    modifier = Modifier.testTag("save_as_template_button"),
                    shapes = IconButtonDefaults.shapes(),
                    enabled = enteredAmount > 0,
                    onClick = { onSaveAsTemplate(enteredAmount) }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_vue_edu_bookmark),
                        contentDescription = stringResource(R.string.save_as_template)
                    )
                }
                IconButton(
                    modifier = Modifier.testTag("duplicate_button"),
                    shapes = IconButtonDefaults.shapes(),
                    onClick = {
                        entry.close()
                        onDuplicate()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.duplicate)
                    )
                }
                DeleteButton { deleteTrnModalVisible = true }
            }
        },
        contentAlpha = { fieldsAlpha.value }
    ) {
        loanData.loanCaption?.let { caption ->
            Text(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val onAddAccount = {
            accountModalData = AccountModalData(
                account = null,
                baseCurrency = baseCurrency,
                balance = 0.0
            )
        }
        val onSelectAccount: (Account) -> Unit = {
            if (loanData.isLoan && account?.currency != it.currency) {
                newLoanAccount = it
            } else {
                onAccountChange(it)
            }
        }
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        OpeningPart(parts, part = 2) {
            AnimatedContent(
                targetState = transactionType == TransactionType.TRANSFER,
                transitionSpec = {
                    fadeIn(effects) togetherWith fadeOut(effects) using SizeTransform { _, _ -> spatial }
                },
                label = "transfer fields"
            ) { isTransfer ->
                if (isTransfer) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        AccountStrip(
                            label = stringResource(R.string.from),
                            accounts = accounts,
                            selected = account,
                            testTag = "from_account",
                            onSelect = onSelectAccount,
                            onAdd = onAddAccount
                        )
                        Spacer(Modifier.height(8.dp))
                        OpeningPart(parts, part = 3) {
                            AccountStrip(
                                label = stringResource(R.string.to),
                                accounts = accounts,
                                selected = toAccount,
                                testTag = "to_account",
                                onSelect = onToAccountChange,
                                onAdd = onAddAccount,
                                onOther = if (screen.isFee) {
                                    null
                                } else {
                                    { onSetTransactionType(TransactionType.EXPENSE) }
                                }
                            )
                        }
                    }
                } else {
                    Column {
                        CategoryStrip(
                            categories = categories,
                            selected = category,
                            onSelect = onCategoryChange,
                            onEdit = { categoryModalData = CategoryModalData(it) },
                            onAdd = { categoryModalData = CategoryModalData(null) },
                            onShowAll = { chooseCategoryModalVisible = true }
                        )
                        Spacer(Modifier.height(8.dp))
                        OpeningPart(parts, part = 3) {
                            AccountStrip(
                                label = stringResource(
                                    if (transactionType == TransactionType.INCOME) {
                                        R.string.add_money_to
                                    } else {
                                        R.string.pay_with
                                    }
                                ),
                                accounts = accounts,
                                selected = account,
                                testTag = "account",
                                onSelect = onSelectAccount,
                                onAdd = onAddAccount
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(if (isCompact) 8.dp else 16.dp))

        EditRows(
            shownRows = { parts.intValue - 3 },
            rows = buildList {
                add { index, count ->
                    TitleRow(
                        index = index,
                        count = count,
                        type = transactionType,
                        title = title,
                        suggestions = titleSuggestions,
                        onTitleChange = {
                            val isEdited = it.text != title.text
                            title = it
                            if (isEdited) onTitleChange(it.text)
                        },
                        onFocus = entry::close,
                        onDone = { if (amount > 0) onSave(true) else entry.open() },
                        trailing = if (canHaveFee && !showsFeeRow) {
                            { AddFeeButton(onClick = { feeModalShown = true }) }
                        } else {
                            null
                        }
                    )
                }
                if (showsFeeRow) {
                    add { index, count ->
                        FeeRow(
                            index = index,
                            count = count,
                            fee = fee,
                            total = entry.value(amount) + (fee ?: 0.0),
                            currency = baseCurrency,
                            onClick = { feeModalShown = true }
                        )
                    }
                }
                if (transactionType == TransactionType.TRANSFER) {
                    if (customExchangeRateState.showCard) {
                        add { index, count ->
                            ExchangeRateRow(
                                index = index,
                                count = count,
                                fromCurrency = baseCurrency,
                                toCurrency = customExchangeRateState.toCurrencyCode ?: baseCurrency,
                                rate = customExchangeRateState.exchangeRate,
                                onReset = { onExchangeRateChange(null) },
                                onClick = { exchangeRateAmountModalShown = true }
                            )
                        }
                    }
                    add { index, count ->
                        CategoryRow(index, count, category) { chooseCategoryModalVisible = true }
                    }
                }
                if (dueDate != null) {
                    add { index, count ->
                        DueDateRow(index, count, dueDate) {
                            ivyContext.datePicker(
                                initialDate = with(timeConverter) { dueDate.toLocalDate() }
                            ) {
                                onDueDateChange(it.atTime(12, 0))
                            }
                        }
                    }
                }
                if (dueDate == null || dateTime != null) {
                    add { index, count ->
                        DateTimeRow(index, count, dateTime, onSetDate, onSetTime)
                    }
                }
                add { index, count ->
                    DescriptionRow(index, count, description) { descriptionModalVisible = true }
                }
                add { index, count ->
                    TagsRow(index, count, associatedTags) { tagModelVisible = true }
                }
                if (isNew && dueDate == null && transactionType != TransactionType.TRANSFER && dateTime == null) {
                    add { index, count ->
                        DetailRow(
                            index = index,
                            count = count,
                            icon = R.drawable.ic_planned_payments,
                            text = null,
                            placeholder = stringResource(R.string.add_planned_date_payment),
                            onClick = {
                                nav.leaveEntry()
                                nav.navigateTo(
                                    EditPlannedScreen(
                                        plannedPaymentRuleId = null,
                                        type = transactionType,
                                        amount = amount,
                                        accountId = account?.id,
                                        categoryId = category?.id?.value,
                                        title = title.text,
                                        description = description,
                                    )
                                )
                            }
                        )
                    }
                }
                val enteredAmount = entry.value(amount)
                if (isNew && enteredAmount > 0 && account != null) {
                    add { index, count ->
                        DetailRow(
                            index = index,
                            count = count,
                            icon = R.drawable.ic_vue_edu_bookmark,
                            text = null,
                            placeholder = stringResource(R.string.save_as_template),
                            onClick = { onSaveAsTemplate(enteredAmount) }
                        )
                    }
                }
            }
        )
    }

    OpeningPart(parts, part = Int.MAX_VALUE) {
        ChooseCategoryModal(
            visible = chooseCategoryModalVisible,
            initialCategory = category,
            categories = categories,
            showCategoryModal = { categoryModalData = CategoryModalData(it) },
            onCategoryChanged = onCategoryChange,
            dismiss = {
                chooseCategoryModalVisible = false
            }
        )

        CategoryModal(modal = categoryModalData, onCreateCategory = { createData ->
            onCreateCategory(createData)
            chooseCategoryModalVisible = false
        }, onEditCategory = onEditCategory, dismiss = {
            categoryModalData = null
        })

        AccountModal(
            modal = accountModalData,
            onCreateAccount = onCreateAccount,
            onEditAccount = { _, _ -> },
            dismiss = {
                accountModalData = null
            }
        )

        DescriptionModal(
            visible = descriptionModalVisible,
            description = description,
            onDescriptionChanged = onDescriptionChange,
            dismiss = {
                descriptionModalVisible = false
            }
        )

        DeleteModal(
            visible = deleteTrnModalVisible,
            title = stringResource(R.string.confirm_deletion),
            description = stringResource(R.string.transaction_confirm_deletion_description),
            dismiss = { deleteTrnModalVisible = false }
        ) {
            onDelete()
        }

        DeleteModal(
            visible = discardModalVisible,
            title = stringResource(R.string.discard_entry_title),
            description = stringResource(R.string.discard_entry_description),
            buttonText = stringResource(R.string.discard),
            dismiss = { discardModalVisible = false }
        ) {
            discardModalVisible = false
            nav.leaveEntry()
        }

        DeleteModal(
            visible = newLoanAccount != null,
            title = stringResource(R.string.confirm_account_change),
            description = stringResource(R.string.confirm_account_change_description),
            buttonText = stringResource(R.string.confirm),
            iconStart = R.drawable.ic_agreed,
            dismiss = { newLoanAccount = null }
        ) {
            newLoanAccount?.let(onAccountChange)
            newLoanAccount = null
        }

        ProgressModal(
            title = stringResource(R.string.confirm_account_change),
            description = stringResource(R.string.confirm_account_loan_change),
            visible = backgroundProcessing
        )

        AmountModal(
            id = exchangeRateModalId,
            visible = exchangeRateAmountModalShown,
            currency = "",
            initialAmount = customExchangeRateState.exchangeRate,
            dismiss = { exchangeRateAmountModalShown = false },
            decimalCountMax = 12,
            onAmountChanged = {
                if (it > 0) onExchangeRateChange(it)
            }
        )

        AmountModal(
            id = feeModalId,
            visible = feeModalShown,
            currency = baseCurrency,
            initialAmount = fee,
            dismiss = { feeModalShown = false },
            Header = if (baseCurrency == QuickFeeCurrency) {
                {
                    QuickFees {
                        onFeeChange(it)
                        feeModalShown = false
                    }
                }
            } else {
                null
            },
            isEmptyZero = true,
            onAmountChanged = onFeeChange
        )

        ShowTagModal(
            visible = tagModelVisible,
            onDismiss = {
                tagModelVisible = false
                // Reset TagList, avoids showing incorrect tag list when user has searched for a tag
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagSearch(""))
            },
            allTagList = tags,
            selectedTagList = transactionAssociatedTags,
            onTagAdd = {
                onTagOperation(EditTransactionViewEvent.TagEvent.SaveTag(name = it))
            },
            onTagEdit = { oldTag, newTag ->
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagEdit(oldTag, newTag))
            },
            onTagDelete = {
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagDelete(it))
            },
            onTagSelected = {
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagSelect(it))
            },
            onTagDeSelected = {
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagDeSelect(it))
            },
            onTagSearch = {
                onTagOperation(EditTransactionViewEvent.TagEvent.OnTagSearch(it))
            }
        )
    }
    return content
}

/** What Indonesian banks charge for BI-FAST and for an online transfer. */
private val QuickFeeAmounts = listOf(2_500.0, 6_500.0)
private const val QuickFeeCurrency = "IDR"

@Composable
private fun QuickFees(onSelect: (Double) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        QuickFeeAmounts.forEach { fee ->
            SuggestionChip(
                onClick = { onSelect(fee) },
                label = { Text(text = fee.format(QuickFeeCurrency)) }
            )
        }
    }
}

private const val PreviewAmount = 3_250_450_000_000.0
private val PreviewTime = LocalDateTime.of(2023, 4, 27, 0, 35).toInstant(ZoneOffset.UTC)

private fun previewCategory(name: String, icon: String, color: Long) = Category(
    name = NotBlankTrimmedString.unsafe(name),
    color = ColorInt(color.toInt()),
    icon = IconAsset.unsafe(icon),
    id = CategoryId(UUID.nameUUIDFromBytes(name.toByteArray())),
    orderNum = 0.0,
)

@Suppress("MagicNumber")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoxWithConstraintsScope.PreviewUi(
    type: TransactionType,
    isNew: Boolean,
    amount: Double,
    fee: Double?,
    isFee: Boolean,
) {
    val id = TransactionId(UUID.randomUUID())
    val categories = persistentListOf(
        previewCategory("Groceries", "groceries", 0xFF12B886),
        previewCategory("Transport", "transport", 0xFF3D5AFE),
        previewCategory("Restaurants and cafes", "restaurant", 0xFFFF7043),
        previewCategory("Health", "health", 0xFFE53950),
        previewCategory("Education", "education", 0xFF7E57C2),
        previewCategory("Travel", "travel", 0xFFFFC107),
    )
    val accounts = persistentListOf(
        Account(name = "Cash", color = 0xFF14CC9E.toInt(), currency = "IDR", icon = "cash"),
        Account(name = "Bank", color = 0xFF352A7D.toInt(), currency = "USD", icon = "bank"),
        Account(name = "Savings", color = 0xFFFFB74D.toInt(), currency = "IDR"),
    )
    val isTransfer = type == TransactionType.TRANSFER
    val exchangeRate = 0.00006
    val content = entryContent(
        screen = EditTransactionScreen(
            initialTransactionId = (if (isFee) id.feeId() else id).value.takeUnless { isNew },
            type = type
        ),
        transactionType = type,
        initialTitle = "Weekly shopping".takeUnless { isNew },
        titleSuggestions = if (isNew || isTransfer) {
            persistentSetOf()
        } else {
            persistentSetOf("Indomaret", "Hangout", "Kantin", "Spbu", "Warung")
        },
        tags = persistentListOf(),
        transactionAssociatedTags = persistentListOf(),
        baseCurrency = "IDR",
        dateTime = PreviewTime,
        description = null,
        category = categories.first().takeUnless { isTransfer },
        account = accounts.first(),
        toAccount = accounts[if (fee == null) 1 else 2].takeIf { isTransfer },
        amount = amount,
        fee = fee,
        canHaveFee = type != TransactionType.INCOME && !isFee,
        entry = rememberAmountEntry(isNew = isNew, onAmountChange = {}),
        dueDate = null,
        customExchangeRateState = CustomExchangeRateState(
            showCard = isTransfer && fee == null,
            toCurrencyCode = "USD",
            exchangeRate = exchangeRate,
            convertedAmount = amount * exchangeRate
        ),
        categories = categories,
        accounts = accounts,
        onDueDateChange = {},
        onCategoryChange = {},
        onAccountChange = {},
        onToAccountChange = {},
        onFeeChange = {},
        onDescriptionChange = {},
        onTitleChange = {},
        onCreateCategory = { },
        onEditCategory = {},
        onPayPlannedPayment = {},
        onSave = {},
        onSetHasChanges = {},
        onDelete = {},
        onDuplicate = {},
        onSaveAsTemplate = {},
        onCreateAccount = { },
        onSetDate = {},
        onSetTime = {},
        onSetTransactionType = {}
    )
    EditMoneyScaffold(content)
}

/** For screenshot testing */
@Composable
fun EditTransactionScreenUiTest(
    theme: Theme,
    type: TransactionType = TransactionType.EXPENSE,
    isNew: Boolean = true,
    amount: Double = if (isNew) 0.0 else PreviewAmount,
    fee: Double? = null,
    isFee: Boolean = false,
) {
    IvyWalletPreview(theme) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            PreviewUi(type, isNew, amount, fee, isFee)
        }
    }
}
