package com.ivy.planned.edit

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.legacy.ui.kit.notificationsAllowed
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.planned.list.WriteResult
import com.ivy.planned.list.writeToast
import com.ivy.ui.R
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.motion.isScreenCurrent
import kotlinx.coroutines.launch

/** One subscription, or the form of a new one. */
@Composable
fun EditPlannedScreen(screen: EditPlannedScreen) {
    val viewModel: EditPlannedViewModel = screenScopedViewModel()
    val latest = viewModel.uiState()
    // While the screen moves away the view model can already load another one
    val last = remember(screen) { Ref<EditPlannedScreenState>() }
    if (viewModel.isShowing(screen)) last.value = latest
    val onEvent: (EditPlannedScreenEvent) -> Unit = remember(viewModel, screen) {
        { event -> if (viewModel.isShowing(screen)) viewModel.onEvent(event) }
    }

    val nav = navigation()
    val problem = rememberProblemToast()
    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) {
            viewModel.start(screen)
            val picked = nav.takeResult() as? Picked
            if (picked != null) viewModel.onEvent(EditPlannedScreenEvent.OnPicked(picked, problem))
        }
    }

    val state = last.value ?: return
    if (screen.plannedPaymentRuleId == null) {
        NewPlanned(screen, state, onEvent)
    } else {
        Subscription(screen, state, viewModel.isListBelow(), onEvent)
    }
}

/** "Belum ada kurs", or "Belum kesimpan" with "Coba lagi". */
@Composable
private fun rememberProblemToast(): (PlannedProblem) -> Unit {
    val overlay = LocalKitOverlay.current
    val noRate = stringResource(R.string.k3_common_no_rate)
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    return remember(overlay, noRate, notSaved, retry) {
        fun(problem: PlannedProblem) {
            overlay.show(
                when (problem) {
                    PlannedProblem.NoRate -> KitToast(noRate, isError = true)
                    is PlannedProblem.NotSaved -> KitToast(notSaved, retry, isError = true) { problem.retry() }
                }
            )
        }
    }
}

@Composable
internal fun Subscription(
    screen: EditPlannedScreen,
    state: EditPlannedScreenState,
    isListBelow: Boolean,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    /** The sheet that lies open, for a snapshot. */
    initialSheet: SubSheet? = null,
) {
    var sheet by rememberSaveable { mutableStateOf(initialSheet) }
    val nav = navigation()
    val overlay = LocalKitOverlay.current
    val name = state.displayName()

    val recorded = writeToast(stringResource(R.string.k3_common_recorded))
    val skipped = writeToast(stringResource(R.string.k3_common_skipped))
    val stopped = writeToast(stringResource(R.string.k3_sub_stopped, name))
    val resumedText = stringResource(R.string.k3_sub_resumed, name)
    val notResumed = writeToast(resumedText)

    BackHandler(enabled = !isListBelow && nav.currentScreen == screen) {
        onEvent(EditPlannedScreenEvent.Back)
    }

    SubPage(
        state = state,
        flyKey = screen.plannedPaymentRuleId?.let { "sub-$it" },
        onEvent = onEvent,
        onSheet = {
            if (it == SubSheet.Bill) onEvent(EditPlannedScreenEvent.OnOpenBill)
            sheet = it
        },
        onResume = {
            onEvent(
                EditPlannedScreenEvent.OnResume { result ->
                    // There is no "Batalin": "Stop langganan" is right below
                    if (result is WriteResult.Done) {
                        overlay.show(KitToast(resumedText))
                    } else {
                        notResumed(result)
                    }
                }
            )
        }
    )
    SubSheets(
        state = state,
        sheet = sheet,
        dateTitle = if (state.isLate && state.every != null) {
            stringResource(R.string.k3_common_upcoming)
        } else {
            dateLabel(state)
        },
        actions = SubActions(
            onEvent = onEvent,
            show = { sheet = it },
            open = {
                sheet = null
                onEvent(EditPlannedScreenEvent.Open(it))
            },
            onProblem = rememberProblemToast(),
            onSkip = { onEvent(EditPlannedScreenEvent.OnSkip(skipped)) },
            onStop = { onEvent(EditPlannedScreenEvent.OnStop(stopped)) },
            onPay = { onEvent(EditPlannedScreenEvent.OnPay(recorded)) }
        )
    )
}

@Composable
internal fun NewPlanned(
    screen: EditPlannedScreen,
    state: EditPlannedScreenState,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    form: NewPlannedForm = rememberNewPlannedForm(),
    /** The sheet that lies open, for a snapshot. */
    initialSheet: SubSheet? = null,
) {
    var sheet by rememberSaveable { mutableStateOf(initialSheet) }
    val nav = navigation()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val problem = rememberProblemToast()
    val entry = rememberKitEntry(value = state.amount, currency = state.entryCurrency())

    val guard = rememberDraftGuard(
        // A screen that closes must not take the back press of the one below
        isChanged = state.isChanged && nav.currentScreen == screen,
        onLeave = { onEvent(EditPlannedScreenEvent.Back) },
        title = stringResource(R.string.k3_subnew_discard_title)
    )
    val latest by rememberUpdatedState(state)

    fun ask(field: String) {
        form.missing.ask(field)
        form.keypad.isUp = field == MissingAmount
        if (field == MissingName) form.name.requestFocus()
        scope.launch { form.show(field) }
    }

    fun save() {
        // "Pakai" of the calculator comes first
        if (latest.isLoading || entry.isCalculating) return
        val amount = entry.value ?: latest.amount
        when {
            amount == 0.0 -> ask(MissingAmount)
            latest.title.isBlank() -> ask(MissingName)
            latest.account == null -> ask(MissingAccount)
            else -> onEvent(
                EditPlannedScreenEvent.OnSave(
                    amount = amount,
                    canNotify = notificationsAllowed(context, NotificationKind.Bills),
                    onProblem = problem
                )
            )
        }
    }

    val addAccount = {
        onEvent(EditPlannedScreenEvent.Open(EditAccountScreen(accountId = null)))
    }
    NewPlannedPage(
        state = state,
        entry = entry,
        form = form,
        onEvent = onEvent,
        onSheet = { sheet = it },
        onAddAccount = addAccount,
        onBack = guard::leave,
        onSave = ::save
    )
    SubSheets(
        state = state,
        sheet = sheet,
        dateTitle = dateTitle(state),
        actions = SubActions(
            onEvent = onEvent,
            show = { sheet = it },
            open = {
                sheet = null
                onEvent(EditPlannedScreenEvent.Open(it))
            },
            onProblem = problem,
            onSkip = {},
            onStop = {},
            onPay = {}
        )
    )
}

/** Of the keys and the symbol, the currency of the app until the account is known. */
@Composable
private fun EditPlannedScreenState.entryCurrency(): String = currency.ifEmpty { LocalBaseCurrency.current }

@Composable
internal fun rememberNewPlannedForm(
    isKeypadUp: Boolean = true,
    missing: String? = null,
): NewPlannedForm {
    val keypad = rememberKeypadState(isKeypadUp)
    val field = rememberMissingField(missing)
    val list = rememberKitScroll()
    val name = remember { FocusRequester() }
    return remember(keypad, field, list, name) { NewPlannedForm(keypad, field, list, name) }
}
