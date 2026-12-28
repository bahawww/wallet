package com.ivy.savingsgoals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.domain.money.currencyDecimals
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.IconSheet
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.KitEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private const val NameMax = 26
private const val SavingsIcon = "kit_cat_tabungan"
private const val Target = "target"
private const val Name = "name"
private const val NoDeadline = -1L
private val CalculatorIcon = 24.dp
private val ScrollToLower = 14.dp
private val KeysSpace = 232.dp

/** What the form holds. */
internal data class GoalForm(
    val name: String,
    val icon: String?,
    val deadline: YearMonth?,
    val account: AccountUi?,
)

/** What can be open over the form. */
internal enum class NewGoalSheet { None, Icon, Deadline, Account }

/** The account of savings, else the first one. */
internal fun defaultAccount(accounts: List<AccountUi>): AccountUi? =
    accounts.find { kitIconOf(it.icon)?.id == SavingsIcon } ?: accounts.firstOrNull()

/** [picked] null = the default account. */
@Composable
internal fun NewGoalPage(
    data: GoalsData?,
    picked: String?,
    onPick: (String) -> Unit,
    onNewAccount: () -> Unit,
    onBack: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit,
    initialName: String = "",
    initialTarget: Double = 0.0,
    initialDeadline: YearMonth? = null,
    opened: NewGoalSheet = NewGoalSheet.None,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var icon by rememberSaveable { mutableStateOf<String?>(null) }
    var deadline by rememberSaveable {
        mutableStateOf(initialDeadline?.lastEpochDay() ?: NoDeadline)
    }
    var sheet by rememberSaveable { mutableStateOf(opened) }
    val id = rememberSaveable { UUID.randomUUID().toString() }
    val accounts = data?.accounts.orEmpty()
    val account = accounts.find { it.id.toString() == picked } ?: defaultAccount(accounts)
    val currency = account?.currency ?: data?.base.orEmpty()
    val entry = rememberKitEntry(value = initialTarget, currency = currency)
    val keypad = rememberKeypadState()
    val missing = rememberMissingField()
    val scope = rememberCoroutineScope()
    val nameFocus = remember { FocusRequester() }
    val scroll = rememberLazyListState()
    val target = entry.value ?: 0.0
    val month = deadline.takeIf { it != NoDeadline }
        ?.let { YearMonth.from(LocalDate.ofEpochDay(it)) }
    val form = GoalForm(name, icon, month, account)

    val isFilled = listOf(name.isNotEmpty(), icon != null, target != 0.0, month != null)
    val guard = rememberDraftGuard(
        isChanged = isFilled.any { it } || picked != null,
        onLeave = onBack,
        title = stringResource(R.string.k3_goal_discard),
    )

    fun save() {
        when {
            target <= 0 -> {
                missing.ask(Target)
                keypad.isUp = true
                scope.launch { scroll.animateScrollToItem(0) }
            }

            name.isBlank() -> {
                missing.ask(Name)
                keypad.isUp = false
                nameFocus.requestFocus()
            }

            account == null -> onNewAccount()
            else -> onSave(
                SavingsGoalEntity(
                    name = name.trim(),
                    amount = target,
                    deadlineEpochDay = month?.lastEpochDay(),
                    accountId = account.id,
                    icon = icon,
                    id = UUID.fromString(id),
                )
            )
        }
    }

    // Dollars with cents become whole rupiah, the number is not converted
    DropDecimals(entry, currency)
    LaunchedEffect(target, name) {
        val isThere = mapOf(Target to (target > 0), Name to name.isNotBlank())
        if (isThere[missing.field] == true) missing.clear()
    }

    KitPage(
        bar = { FormBar(entry, keypad) { guard.leave() } },
        modifier = lowerOnDrag(keypad),
        scroll = scroll,
        bottom = {
            KeypadPanel(
                entry = entry,
                state = keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = ::save
            )
        }
    ) {
        item(key = "number") { Amount(target, entry, keypad, missing.field == Target) }
        item(key = "name") {
            NameRow(
                value = name,
                onChange = { name = it },
                placeholder = stringResource(R.string.k3_goal_name_hint),
                tile = { NameTile(icon, name) },
                modifier = Modifier.focusRequester(nameFocus),
                max = NameMax,
                isMissing = missing.field == Name,
                onTile = {
                    keypad.isUp = false
                    sheet = NewGoalSheet.Icon
                },
                onFocus = { keypad.isUp = false }
            )
        }
        item(key = "rows") {
            FormRows(
                form = form,
                onDeadline = {
                    keypad.isUp = false
                    sheet = NewGoalSheet.Deadline
                },
                onAccount = {
                    keypad.isUp = false
                    if (account == null) onNewAccount() else sheet = NewGoalSheet.Account
                }
            )
        }
        // The page does not jump when the keys go down
        item(key = "end") { Spacer(Modifier.height(if (keypad.isUp) 0.dp else KeysSpace)) }
    }

    NewGoalSheets(
        sheet = sheet,
        form = form,
        accounts = data?.accounts ?: persistentListOf(),
        onIcon = { icon = it },
        onDeadline = { deadline = it?.lastEpochDay() ?: NoDeadline },
        onAccount = onPick,
        onNewAccount = onNewAccount,
        onClose = { sheet = NewGoalSheet.None }
    )
}

/** An account with fewer decimals drops the others. */
@Composable
private fun DropDecimals(entry: KitEntry, currency: String) {
    LaunchedEffect(currency) {
        val value = entry.value
        if (currency.isNotEmpty() && value != null) {
            val cut = value.toBigDecimal()
                .setScale(currencyDecimals(currency), RoundingMode.DOWN).toDouble()
            if (cut != value) entry.set(cut)
        }
    }
}

@Composable
private fun FormBar(entry: KitEntry, keypad: KeypadState, onBack: () -> Unit) {
    KitBar(title = stringResource(R.string.k3_common_new_goal), onBack = onBack) {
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
    }
}

@Composable
private fun Amount(target: Double, entry: KitEntry, keypad: KeypadState, isMissing: Boolean) {
    Box(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { keypad.isUp = true }
            .semantics(mergeDescendants = true) {}
    ) {
        BigNumber(
            value = target,
            label = stringResource(
                if (isMissing) R.string.k3_goal_need_target else R.string.k3_goal_target
            ),
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.FormTop,
            typed = entry.text,
            hasCursor = keypad.isUp,
            isStrong = isMissing
        )
    }
}

@Composable
private fun NameTile(icon: String?, name: String) {
    if (name.isBlank() && icon == null) {
        PlainTile(R.drawable.kit_edit)
    } else {
        KitTile(rememberGoalTile(icon, name))
    }
}

@Composable
private fun NewGoalSheets(
    sheet: NewGoalSheet,
    form: GoalForm,
    accounts: ImmutableList<AccountUi>,
    onIcon: (String) -> Unit,
    onDeadline: (YearMonth?) -> Unit,
    onAccount: (String) -> Unit,
    onNewAccount: () -> Unit,
    onClose: () -> Unit,
) {
    when (sheet) {
        NewGoalSheet.Icon -> IconSheet(
            selected = form.icon,
            onPick = {
                onIcon(it.id)
                onClose()
            },
            onDismiss = onClose
        )

        NewGoalSheet.Deadline -> DeadlineSheet(
            selected = form.deadline,
            today = kitNow().toLocalDate(),
            onPick = {
                onDeadline(it)
                onClose()
            },
            onDismiss = onClose
        )

        NewGoalSheet.Account -> AccountSheet(
            accounts = accounts,
            choice = KitChoice.One(form.account?.id) {
                if (it != null) onAccount(it.toString())
                onClose()
            },
            onDismiss = onClose,
            onNew = {
                onClose()
                onNewAccount()
            }
        )

        NewGoalSheet.None -> Unit
    }
}

@Composable
private fun FormRows(form: GoalForm, onDeadline: () -> Unit, onAccount: () -> Unit) {
    DetailRow(
        label = stringResource(R.string.k3_goal_deadline),
        value = form.deadline?.let { monthName(it) },
        empty = stringResource(R.string.k3_common_none),
        isOneLine = true,
        onClick = onDeadline
    )
    DetailRow(
        label = stringResource(R.string.k3_common_account),
        value = form.account?.name ?: stringResource(R.string.k3_common_new_account),
        isValueQuiet = false,
        isOneLine = true,
        onClick = onAccount
    )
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
