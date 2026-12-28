package com.ivy.templates

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.domain.money.currencyDecimals
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.Screen
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.component.top
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.keyHeight
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.TileUi
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.serialization.json.Json

private val CalculatorIcon = 23.dp
private val ScrollToLower = 14.dp
private val RowHeight = 54.dp
private const val SegmentCap = 4.2f
private const val KeyRows = 4
private val KeySpaces = 32.dp
private const val MaxName = 24
private val Types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

/** The sheet of a row. Account is "Dari" of a transfer. */
internal enum class FormSheet { Account, ToAccount, Received, Category, Note }

private val EntitySaver = Saver<TransactionTemplateEntity?, String>(
    save = { entity -> entity?.let { Json.encodeToString(TransactionTemplateEntity.serializer(), it) } },
    restore = { Json.decodeFromString(TransactionTemplateEntity.serializer(), it) }
)

/** "Template baru" and "Edit template". Nothing is stored before "Simpan". */
@Composable
internal fun EditTemplatePage(
    state: EditTemplateState,
    isNew: Boolean,
    picked: Picked?,
    onPick: () -> Unit,
    onEvent: (EditTemplateEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    opened: FormSheet? = null,
) {
    // What was changed in the form. Null = it is still what it started with.
    var edited by rememberSaveable(stateSaver = EntitySaver) { mutableStateOf<TransactionTemplateEntity?>(null) }
    val title = stringResource(if (isNew) R.string.k3_common_new_template else R.string.k3_template_edit)
    state.message?.let { Messages(it, isNew, onEvent, onBack) }

    val start = state.initial
    val entity = edited ?: start
    if (start == null || entity == null) {
        KitPage(bar = { KitBar(title = title, onBack = onBack) }) {}
    } else {
        val draft = state.draftOf(entity)
        TemplateForm(
            state = state,
            draft = draft,
            isNew = isNew,
            isChanged = draft.cleaned() != state.draftOf(start).cleaned(),
            title = title,
            picked = picked,
            onPick = onPick,
            onChange = { edited = it },
            onEvent = onEvent,
            onBack = onBack,
            onOpen = onOpen,
            opened = opened
        )
    }
}

internal fun EditTemplateState.draftOf(entity: TransactionTemplateEntity): TemplateDraft = TemplateDraft(
    entity = entity,
    account = accounts.find { it.id.value == entity.accountId },
    toAccount = accounts.find { it.id.value == entity.toAccountId },
    category = categories.find { it.id.value == entity.categoryId }
)

@Suppress("LongParameterList") // what the page passes on
@Composable
private fun TemplateForm(
    state: EditTemplateState,
    draft: TemplateDraft,
    isNew: Boolean,
    isChanged: Boolean,
    title: String,
    picked: Picked?,
    onPick: () -> Unit,
    onChange: (TransactionTemplateEntity) -> Unit,
    onEvent: (EditTemplateEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    opened: FormSheet?,
) {
    var sheet by rememberSaveable { mutableStateOf(opened) }
    // Which side asked for a new account
    var side by rememberSaveable { mutableStateOf(FormSheet.Account) }
    // Kept while the amount is typed, so it does not drift with each rounding
    var keptRate by rememberSaveable { mutableStateOf<Double?>(null) }
    var isAsking by rememberSaveable { mutableStateOf(false) }
    val currency = draft.account?.asset?.code ?: LocalBaseCurrency.current
    val entry = rememberKitEntry(value = draft.entity.amount, currency = currency)
    val keypad = rememberKeypadState()
    val guard = rememberDraftGuard(
        isChanged = isChanged,
        onLeave = onBack,
        title = stringResource(
            if (isNew) R.string.k3_template_draft_new else R.string.k3_common_draft_title_edit
        )
    )

    val addAccount = { from: FormSheet ->
        side = from
        sheet = null
        onOpen(EditAccountScreen(accountId = null))
    }
    val save = {
        when (val missing = draft.missing()) {
            null -> onEvent(EditTemplateEvent.Save(draft.cleaned(), isNew))
            else -> {
                keypad.isUp = false
                val target = FormSheet.valueOf(missing.name)
                if (state.accounts.isEmpty()) addAccount(target) else sheet = target
            }
        }
    }
    val apply = { change: TransactionTemplateEntity ->
        // Another account or another received amount has its own rate
        val isSameRate = change.accountId == draft.entity.accountId &&
            change.toAccountId == draft.entity.toAccountId &&
            change.toAmount == draft.entity.toAmount
        if (!isSameRate) keptRate = null
        onChange(change)
    }

    KitPage(
        bar = {
            KitBar(title = title, onBack = { guard.leave() }) {
                BarIcon(
                    icon = R.drawable.kit_b_calc,
                    description = stringResource(R.string.k3_input_calculator),
                    onClick = {
                        keypad.isUp = true
                        entry.toggleCalculator()
                    },
                    size = CalculatorIcon,
                    isOn = entry.isCalculating
                )
                if (!isNew) {
                    BarIcon(
                        icon = R.drawable.kit_b_trash,
                        description = stringResource(R.string.k3_template_delete_a11y),
                        onClick = { isAsking = true },
                        size = CalculatorIcon
                    )
                }
            }
        },
        modifier = lowerOnDrag(keypad),
        bottom = {
            KeypadPanel(
                entry = entry,
                state = keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = save
            )
        }
    ) {
        item(key = "type") {
            Segmented(
                items = Types.map { typeName(it) }.toImmutableList(),
                selected = Types.indexOf(draft.entity.type),
                onSelect = { apply(state.withType(draft, Types[it])) },
                cap = SegmentCap
            )
        }
        item(key = "number") { Amount(draft, entry, keypad) }
        item(key = "name") { Name(draft, keypad, apply) }
        rows(
            draft = draft,
            accounts = state.accounts.size,
            onSheet = { target ->
                keypad.isUp = false
                val needsAccount = target == FormSheet.Account || target == FormSheet.ToAccount
                val others = if (target == FormSheet.ToAccount) 1 else 0
                if (needsAccount && state.accounts.size <= others) addAccount(target) else sheet = target
            }
        )
        item(key = "end") {
            // The page does not jump when the keys go down: what they leave free can still be scrolled
            val keys = keyHeight(isInSheet = false) * KeyRows + KeySpaces
            Spacer(Modifier.height(if (keypad.isUp) 0.dp else keys))
        }
    }

    AmountEffects(entry, currency, draft) { amount ->
        val rate = keptRate ?: draft.rate
        keptRate = rate
        onChange(draft.withAmount(amount, rate))
    }
    PickedEffect(state, draft, picked, side, onPick, apply)
    sheet?.let {
        FormSheets(
            sheet = it,
            state = state,
            draft = draft,
            onChange = apply,
            onNewAccount = addAccount,
            onOpen = { screen ->
                sheet = null
                onOpen(screen)
            },
            onDismiss = { sheet = null }
        )
    }
    if (isAsking) {
        ConfirmPopup(
            title = stringResource(
                R.string.k3_template_delete_title,
                draft.name() ?: typeName(draft.entity.type)
            ),
            confirm = stringResource(R.string.k3_common_delete),
            onConfirm = {
                isAsking = false
                onEvent(EditTemplateEvent.Delete(draft.entity))
            },
            onDismiss = { isAsking = false },
            item = { KitTile(draft.tile()) }
        )
    }
}

private fun TemplateDraft.name(): String? =
    entity.title?.takeIf { it.isNotBlank() } ?: category?.name?.value

private fun TemplateDraft.tile(): TileUi = templateTile(entity.type, category, entity.title)

/** The category starts again, the accounts and the amount stay. */
private fun EditTemplateState.withType(draft: TemplateDraft, type: TransactionType): TransactionTemplateEntity {
    val entity = draft.entity
    val category = when (type) {
        TransactionType.EXPENSE -> expenseCategories.firstOrNull()
        TransactionType.INCOME -> incomeCategories.firstOrNull()
        TransactionType.TRANSFER -> null
    }
    val others = accounts.filter { it.id.value != entity.accountId }
    val to = entity.toAccountId?.takeIf { it != entity.accountId }
        ?: others.find { it.name.value.equals(CashName, ignoreCase = true) }?.id?.value
        ?: others.firstOrNull()?.id?.value
    return if (type == entity.type) {
        entity
    } else {
        entity.copy(
            type = type,
            categoryId = category?.id?.value,
            toAccountId = if (type == TransactionType.TRANSFER) to else entity.toAccountId
        )
    }
}

/** The account that a transfer goes to, when there is one with this name. */
private const val CashName = "Tunai"

@Composable
private fun Amount(draft: TemplateDraft, entry: KitEntry, keypad: KeypadState) {
    // A number that came filled stays covered until the first key
    val isCovered = LocalAmountsHidden.current && !entry.isTouched && draft.entity.amount != 0.0
    val typed = entry.text.takeUnless { isCovered }
    Box(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { keypad.isUp = true }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        BigNumber(
            value = draft.entity.amount,
            label = stringResource(R.string.k3_common_amount),
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.Form,
            top = BigPlace.Form.top(),
            bottom = BigPlace.Form.bottom(),
            typed = typed,
            hasCursor = typed != null && keypad.isUp
        )
    }
}

@Composable
private fun Name(
    draft: TemplateDraft,
    keypad: KeypadState,
    onChange: (TransactionTemplateEntity) -> Unit,
) {
    val name = draft.entity.title.orEmpty()
    NameRow(
        value = name,
        onChange = { onChange(draft.entity.copy(title = it)) },
        placeholder = draft.category?.name?.value ?: typeName(draft.entity.type),
        tile = { KitTile(draft.tile()) },
        modifier = Modifier.focusGroup(),
        max = MaxName,
        onFocus = { keypad.isUp = false }
    )
}

private fun LazyListScope.rows(draft: TemplateDraft, accounts: Int, onSheet: (FormSheet) -> Unit) {
    val entity = draft.entity
    if (entity.type == TransactionType.TRANSFER) {
        item(key = "from") {
            val isDeleted = entity.accountId != NoAccount
            AccountRow(R.string.k3_common_from, draft.account?.name?.value, accounts == 0, isDeleted) {
                onSheet(FormSheet.Account)
            }
        }
        item(key = "to") {
            val isDeleted = entity.toAccountId != null && draft.toAccount == null
            AccountRow(R.string.k3_common_to, draft.toAccount?.name?.value, accounts <= 1, isDeleted) {
                onSheet(FormSheet.ToAccount)
            }
        }
        if (draft.arrivesInOtherCurrency) {
            item(key = "received") {
                val received = entity.toAmount?.takeIf { it > 0 }
                Row(
                    label = stringResource(R.string.k3_common_received),
                    value = received?.let { money(it, draft.toAccount?.asset?.code.orEmpty()) }
                ) { onSheet(FormSheet.Received) }
            }
        }
    }
    item(key = "category") {
        Row(stringResource(R.string.k3_common_category), draft.category?.name?.value) {
            onSheet(FormSheet.Category)
        }
    }
    if (entity.type != TransactionType.TRANSFER) {
        item(key = "account") {
            AccountRow(R.string.k3_common_account, draft.account?.name?.value, accounts == 0, true) {
                onSheet(FormSheet.Account)
            }
        }
    }
    item(key = "note") {
        Row(stringResource(R.string.k3_common_note), entity.description?.takeIf { it.isNotBlank() }) {
            onSheet(FormSheet.Note)
        }
    }
}

@Composable
private fun Row(label: String, value: String?, isQuiet: Boolean = value == null, onClick: () -> Unit) {
    DetailRow(
        label = label,
        value = value,
        isValueQuiet = isQuiet,
        isOneLine = true,
        minHeight = RowHeight,
        onClick = onClick
    )
}

/** [name] null = "Akun baru" without an account to pick, "Akun dihapus" for a deleted one, else "Tambah". */
@Composable
private fun AccountRow(label: Int, name: String?, hasNone: Boolean, isDeleted: Boolean, onClick: () -> Unit) {
    val value = name ?: when {
        hasNone -> stringResource(R.string.k3_common_new_account)
        isDeleted -> stringResource(R.string.k3_common_account_deleted)
        else -> null
    }
    Row(stringResource(label), value, isQuiet = name == null, onClick = onClick)
}

/** The typed number goes to the form, and the keys follow the currency of the account. */
@Composable
private fun AmountEffects(
    entry: KitEntry,
    currency: String,
    draft: TemplateDraft,
    onAmount: (Double) -> Unit,
) {
    val send by rememberUpdatedState(onAmount)
    val amount by rememberUpdatedState(draft.entity.amount)
    LaunchedEffect(entry) {
        // A calculation without a result keeps the number that was there
        snapshotFlow { entry.value.takeIf { entry.isTouched && !entry.isCalculating } }
            .filterNotNull()
            .collect { if (it != amount) send(it) }
    }
    // An account with fewer decimals drops the others
    LaunchedEffect(currency) {
        val value = entry.value ?: return@LaunchedEffect
        val cut = BigDecimal.valueOf(value).setScale(currencyDecimals(currency), RoundingMode.DOWN).toDouble()
        if (cut != value) {
            entry.set(cut)
            send(cut)
        }
    }
}

/** What a new account or category form gave back. It waits until the lists have it. */
@Composable
private fun PickedEffect(
    state: EditTemplateState,
    draft: TemplateDraft,
    picked: Picked?,
    side: FormSheet,
    onPick: () -> Unit,
    onChange: (TransactionTemplateEntity) -> Unit,
) {
    val done by rememberUpdatedState(onPick)
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(picked, state.accounts, state.categories) {
        when (picked) {
            is Picked.Account -> state.accounts.find { it.id.value == picked.id }?.let {
                change(if (side == FormSheet.ToAccount) draft.withToAccount(it) else draft.withAccount(it))
                done()
            }

            is Picked.Category -> if (state.categories.any { it.id.value == picked.id }) {
                change(draft.entity.copy(categoryId = picked.id))
                done()
            }

            null -> Unit
        }
    }
}

@Composable
private fun Messages(
    message: EditTemplateMessage,
    isNew: Boolean,
    onEvent: (EditTemplateEvent) -> Unit,
    onBack: () -> Unit,
) {
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    val send by rememberUpdatedState(onEvent)
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(message) {
        send(EditTemplateEvent.MessageShown(message))
        val toast = when (message) {
            EditTemplateMessage.Saved -> {
                back()
                val text = if (isNew) R.string.k3_template_saved else R.string.k3_common_saved
                KitToast(context.getString(text))
            }

            EditTemplateMessage.Exists -> KitToast(context.getString(R.string.k3_template_exists))
            is EditTemplateMessage.Failed -> KitToast(
                text = context.getString(R.string.k3_common_not_saved),
                action = context.getString(R.string.k3_common_retry),
                isError = true
            ) { send(EditTemplateEvent.Save(message.template, isNew)) }

            is EditTemplateMessage.Deleted -> {
                back()
                KitToast(
                    text = context.getString(R.string.k3_common_deleted),
                    action = context.getString(R.string.k3_common_undo)
                ) { send(EditTemplateEvent.Restore(message.template)) }
            }

            EditTemplateMessage.DeleteFailed ->
                KitToast(context.getString(R.string.k3_common_not_saved), isError = true)
        }
        overlay.show(toast)
    }
}

/** Scrolling the content on by more than 14 lowers the keypad. */
@Composable
private fun lowerOnDrag(keypad: KeypadState): Modifier {
    val line = with(LocalDensity.current) { ScrollToLower.toPx() }
    val connection = remember(keypad, line) {
        object : NestedScrollConnection {
            private var dragged = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    dragged = (dragged - available.y).coerceAtLeast(0f)
                    if (dragged > line) keypad.isUp = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dragged = 0f
                return Velocity.Zero
            }
        }
    }
    return Modifier.nestedScroll(connection)
}
