package com.ivy.accounts

import kotlinx.collections.immutable.persistentMapOf
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCardColor
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.AccountCard
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.benda.CardKind
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitInsets
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.ClearFocusOnKeyboardHide
import com.ivy.ui.kit.input.QuickNames
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.kitBankOf
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.AccountUi
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

private val RowHeight = 54.dp
private val NameWidth = 220.dp
private val NameFieldHeight = 36.dp
private val RowIcon = 24.dp
private val QuickBottom = 10.dp
private const val ColorFadeMillis = 300

// The fade behind "Simpan", from the lower edge of the screen: all of the page color from 42% on
private val FadeBase = 84.dp
private val FadeStep = 60.dp
private const val FadeSolidAt = .42f
private val SlotGap = 16.dp
private const val NameFieldKey = "name"

/** The sheet or popup that is open above the form. */
internal enum class EditPopup { None, Type, Icon, Currency, Balance, Delete }

private val FormSaver = listSaver<AccountForm, Any?>(
    save = {
        listOf(
            it.name,
            it.picked,
            it.wasBranded,
            it.pickedIcon,
            it.pickedType?.name,
            it.currency,
            it.balance,
            it.isBalanceTyped,
            it.isInTotal,
            it.previousName,
            it.previousPicked,
            it.previousType?.name,
        )
    },
    restore = {
        AccountForm(
            name = it[0] as String,
            picked = it[1] as Int?,
            wasBranded = it[2] as Boolean,
            pickedIcon = it[3] as String?,
            pickedType = (it[4] as String?)?.let(AccountType::valueOf),
            currency = it[5] as String,
            balance = it[6] as Double?,
            isBalanceTyped = it[7] as Boolean,
            isInTotal = it[8] as Boolean,
            previousName = it[9] as String?,
            previousPicked = it[10] as Int?,
            previousType = (it[11] as String?)?.let(AccountType::valueOf),
        )
    },
)

/**
 * "Akun baru" and "Edit akun". [opened] and [seed] are for a snapshot: the popup that is open and
 * what was typed already.
 */
@Composable
internal fun EditAccountPage(
    state: EditAccountState,
    isNew: Boolean,
    onEvent: (EditAccountEvent) -> Unit,
    onBack: () -> Unit,
    opened: EditPopup = EditPopup.None,
    seed: AccountForm? = null,
) {
    val title = stringResource(
        if (isNew) R.string.k3_common_new_account else R.string.k3_accountedit_title
    )
    if (state.isLoading) {
        KitPage(bar = { KitBar(title = title, onBack = onBack) }) {}
    } else {
        FormPage(state, title, onEvent, onBack, opened, seed)
    }
}

@Composable
private fun FormPage(
    state: EditAccountState,
    title: String,
    onEvent: (EditAccountEvent) -> Unit,
    onBack: () -> Unit,
    opened: EditPopup,
    seed: AccountForm?,
) {
    val stored = state.stored
    val start = remember(stored, state.baseCurrency) { formOf(stored, state.baseCurrency) }
    var form by rememberSaveable(stateSaver = FormSaver) { mutableStateOf(seed ?: start) }
    var popup by rememberSaveable { mutableStateOf(opened) }
    val missing = rememberMissingField()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val overlay = LocalKitOverlay.current
    val scroll = rememberKitScroll()
    val nameFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    val card = form.cardColor(stored, state.others)
    val face = previewFace(form, stored, card, state)
    val guard = rememberDraftGuard(
        isChanged = form.isChanged(start) && state.done == null,
        onLeave = onBack,
        title = stringResource(
            if (stored == null) {
                R.string.k3_accountedit_discard_new
            } else {
                R.string.k3_common_draft_title_edit
            }
        ),
    )

    val deleteLabel = stringResource(R.string.k3_accountedit_delete)
    val savedAs = stringResource(R.string.k3_accountedit_saved_as)
    val onNameLeft = {
        val typed = form.name.trim()
        if (typed.isNotEmpty() && typed != stored?.name) {
            val unique = uniqueName(typed, state.others.map { it.first })
            if (unique != typed) {
                form = form.named(unique)
                overlay.show(KitToast(savedAs.format(unique)))
            }
        }
    }
    val save: () -> Unit = {
        if (form.name.isBlank()) {
            missing.ask(NameFieldKey)
            scope.launch {
                // From the top, the name is about in the middle
                scroll.animateScrollToItem(0)
                nameFocus.requestFocus()
            }
        } else {
            onEvent(EditAccountEvent.Save(form.draft(stored, state.others)))
            focus.clearFocus()
        }
    }

    KitPage(
        bar = {
            KitBar(
                title = title,
                onBack = guard::leave,
                right = {
                    if (stored != null) {
                        BarIcon(
                            icon = R.drawable.kit_b_trash,
                            description = deleteLabel,
                            onClick = { popup = EditPopup.Delete },
                        )
                    }
                },
            )
        },
        scroll = scroll,
        bottom = { SaveButton(onClick = save) },
    ) {
        item(key = "card") {
            PreviewCard(face)
        }
        item(key = "colors") {
            ColorDots(selected = ringOf(card), onPick = { form = form.tapColor(it) })
        }
        item(key = "quick") {
            QuickAccounts(
                used = state.others.map { it.first }.toImmutableList(),
                selected = kitBankOf(form.name)?.name.takeIf { stored != null },
                onPick = {
                    missing.clear()
                    form = form.toggleTemplate(it)
                },
            )
        }
        item(key = "name") {
            KitRow(
                title = stringResource(R.string.k3_common_name),
                isQuiet = true,
                minHeight = RowHeight,
                end = {
                    NameField(
                        value = form.name,
                        isMissing = missing.field == NameFieldKey,
                        onChange = {
                            missing.clear()
                            form = form.named(it)
                        },
                        onLeave = onNameLeft,
                        modifier = Modifier.focusRequester(nameFocus),
                    )
                },
            )
        }
        item(key = "rows") {
            FormRows(
                form = form,
                stored = stored,
                onOpen = {
                    keyboard?.hide()
                    focus.clearFocus()
                    popup = it
                },
                onInTotal = { form = form.copy(isInTotal = it) },
            )
        }
    }

    EditPopups(
        popup = popup,
        state = state,
        form = form,
        face = face,
        onForm = { form = it },
        onDelete = { onEvent(EditAccountEvent.Delete) },
        onClose = { popup = EditPopup.None },
    )
    EditFailure(state.failed, onEvent)
}

/** The card as it will look: it follows every field. */
@Composable
private fun previewFace(
    form: AccountForm,
    stored: StoredAccount?,
    card: KitCardColor,
    state: EditAccountState,
): AccountFace {
    val amount = form.balance
    return accountFace(
        account = AccountUi(
            id = stored?.id ?: UUID(0, 0),
            name = form.name.ifBlank { stringResource(R.string.k3_common_new_account) },
            currency = form.currency,
            color = card.card.toArgb(),
            icon = form.icon(stored),
            balance = amount,
            converted = if (amount == null || form.currency == state.baseCurrency) {
                null
            } else {
                exchanged(amount, form.currency, state.baseCurrency, state.baseCurrency, state.rates)
            },
            isInTotal = form.isInTotal,
        ),
        baseCurrency = state.baseCurrency,
    )
}

/** Read once as a preview, it is not a button. */
@Composable
private fun PreviewCard(face: AccountFace) {
    val color by animateColorAsState(face.color, kitFade(ColorFadeMillis), label = "card")
    val said = listOfNotNull(face.name, face.amount, face.converted).joinToString(", ")
    AccountCard(
        face = AccountFace(
            key = face.key,
            name = face.name,
            amount = face.amount,
            color = color,
            brand = face.brand,
            logo = face.logo,
            logoHeight = face.logoHeight,
            logoAspect = face.logoAspect,
            icon = face.icon,
            converted = face.converted,
        ),
        m = cardMetrics(),
        kind = CardKind.Stack,
        dark = Kit.colors.isDark,
        font = Kit.type.font,
        modifier = Modifier.clearAndSetSemantics { contentDescription = said },
    )
}

@Composable
private fun QuickAccounts(
    used: ImmutableList<String>,
    selected: String?,
    onPick: (String) -> Unit,
) {
    val names = stringArrayResource(R.array.k3_input_quick_account)
        .filter { name -> used.none { it.equals(name, ignoreCase = true) } }
    if (names.isNotEmpty()) {
        QuickNames(names = names, onPick = onPick, selected = selected)
        Spacer(Modifier.height(QuickBottom))
    }
}

@Composable
private fun NameField(
    value: String,
    isMissing: Boolean,
    onChange: (String) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var hasFocus by remember { mutableStateOf(false) }
    ClearFocusOnKeyboardHide(hasFocus)
    val style = Kit.type.body.copy(color = colors.on, textAlign = TextAlign.End)
    val name = stringResource(R.string.k3_common_name)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier
            .width(NameWidth)
            .height(NameFieldHeight)
            .onFocusChanged {
                if (hasFocus && !it.isFocused) onLeave()
                hasFocus = it.isFocused
            }
            .semantics { contentDescription = name },
        textStyle = style,
        cursorBrush = SolidColor(colors.on),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                keyboard?.hide()
                focus.clearFocus(force = true)
            },
        ),
        decorationBox = { input ->
            Box(contentAlignment = Alignment.CenterEnd) {
                if (value.isEmpty()) {
                    BasicText(
                        text = stringResource(
                            if (isMissing) {
                                R.string.k3_input_need_name
                            } else {
                                R.string.k3_accountedit_name_hint
                            }
                        ),
                        // Said aloud when the name is what is missing
                        modifier = Modifier.fillMaxWidth().semantics {
                            if (isMissing) liveRegion = LiveRegionMode.Assertive
                        },
                        style = if (isMissing) {
                            Kit.type.row.copy(color = colors.on, textAlign = TextAlign.End)
                        } else {
                            style.copy(color = colors.on2)
                        },
                        maxLines = 1,
                    )
                }
                // The field is as wide as what is in it
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    input()
                }
            }
        },
    )
}

@Composable
private fun FormRows(
    form: AccountForm,
    stored: StoredAccount?,
    onOpen: (EditPopup) -> Unit,
    onInTotal: (Boolean) -> Unit,
) {
    DetailRow(
        label = stringResource(R.string.k3_common_type),
        value = stringResource(form.type(stored).label),
        onClick = { onOpen(EditPopup.Type) },
    )
    val icon = kitIconOf(form.icon(stored))
    val iconName = icon?.let { stringResource(it.label) }.orEmpty()
    KitRow(
        title = stringResource(R.string.k3_common_icon),
        isQuiet = true,
        minHeight = RowHeight,
        end = {
            Image(
                painter = painterResource(icon?.res ?: R.drawable.kit_cat_dompet),
                contentDescription = iconName,
                modifier = Modifier.size(RowIcon),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
        },
        onClick = { onOpen(EditPopup.Icon) },
    )
    DetailRow(
        label = stringResource(R.string.k3_common_currency),
        value = form.currency,
        onClick = { onOpen(EditPopup.Currency) },
    )
    DetailRow(
        label = stringResource(
            if (stored == null) R.string.k3_account_opening else R.string.k3_common_balance
        ),
        value = form.balance?.let { money(it, form.currency) },
        empty = stringResource(R.string.k3_account_enter),
        onClick = { onOpen(EditPopup.Balance) },
    )
    SwitchRow(
        title = stringResource(R.string.k3_accountedit_in_total),
        checked = form.isInTotal,
        onChange = onInTotal,
        isQuiet = true,
        minHeight = RowHeight,
    )
}

/** Fixed at the bottom, the form fades out behind it. */
@Composable
private fun SaveButton(onClick: () -> Unit) {
    val colors = Kit.colors
    val density = LocalDensity.current
    val navigation = kitInsets().nav
    val keyboard = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val below = maxOf(navigation, keyboard) + SlotGap
    val fade = FadeBase + FadeStep * Kit.type.k
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val bottom = size.height + below.toPx()
                val top = bottom - fade.toPx()
                val side = KitSize.Side.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to colors.bg.copy(alpha = 0f),
                        FadeSolidAt to colors.bg,
                        1f to colors.bg,
                        startY = top,
                        endY = bottom,
                    ),
                    topLeft = Offset(-side, top),
                    size = Size(size.width + 2 * side, bottom - top),
                )
            }
    ) {
        KitButton(text = stringResource(R.string.k3_common_save), onClick = onClick)
    }
}

@Composable
private fun EditFailure(failed: EditAccountEvent?, onEvent: (EditAccountEvent) -> Unit) {
    FailureToast(
        failed = failed,
        onShown = { onEvent(EditAccountEvent.FailureShown) },
        onRetry = onEvent,
    )
}

/** "Edit akun" of an account in rupiah without its viewModel: for the pictures of a wide window. */
@Composable
fun EditAccountUi(
    id: UUID,
    name: String,
    color: Int,
    icon: String?,
    balance: Double,
    others: ImmutableList<Pair<String, Int>>,
    modifier: Modifier = Modifier,
) {
    val stored = StoredAccount(
        id = id,
        name = name,
        color = color,
        icon = icon,
        currency = "IDR",
        balance = balance,
        isInTotal = true,
        savedType = null,
    )
    val state = EditAccountState(
        isLoading = false,
        stored = stored,
        others = others,
        baseCurrency = "IDR",
        rates = persistentMapOf(),
        losses = Losses(transactions = 0, subscriptions = 0, goals = 0, templates = 0),
        isWaiting = false,
        done = null,
        failed = null,
    )
    Box(modifier) {
        EditAccountPage(state = state, isNew = false, onEvent = {}, onBack = {})
    }
}
