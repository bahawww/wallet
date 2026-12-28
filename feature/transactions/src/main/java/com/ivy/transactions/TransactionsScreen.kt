package com.ivy.transactions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ivy.legacy.ui.kit.rememberTxMenu
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.model.TxUi
import com.ivy.ui.motion.isScreenCurrent

@Composable
fun BoxWithConstraintsScope.TransactionsScreen(screen: TransactionsScreen) {
    val viewModel: TransactionsViewModel = screenScopedViewModel()
    val isCurrent = isScreenCurrent()
    // The viewModel is shared by all screens of this type: each one loads when it comes into view
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) {
            viewModel.start(screen)
        }
    }
    val nav = navigation()

    TransactionsPage(
        state = viewModel.stateOf(screen),
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(it) },
        txMenu = rememberTxMenu(),
    )
}

/**
 * The state of the [screen] even while the viewModel has another one, or nothing yet: the card and
 * the tile that fly here need their place in the first frame.
 */
@Composable
private fun TransactionsViewModel.stateOf(screen: TransactionsScreen): TransactionsState {
    val current = uiState()
    val own = remember(screen) { mutableStateOf(openingState(screen)) }
    if (current.screen == screen) own.value = current
    return own.value
}

/** What the pages report: what they ask the viewModel, and where they go. */
internal class PageActions(
    val onEvent: (TransactionsEvent) -> Unit,
    val onBack: () -> Unit,
    val onOpen: (Screen) -> Unit,
    /** What holding a row offers. */
    val txMenu: (TxUi) -> List<HoldAction>,
)

@Composable
internal fun TransactionsPage(
    state: TransactionsState,
    onEvent: (TransactionsEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    txMenu: (TxUi) -> List<HoldAction> = { emptyList() },
    opened: PageSheet = PageSheet.None,
) {
    // Another account or category starts with its sheets closed
    val sheets = remember(state.screen) { PageSheetState(opened) }
    val toasts = rememberPageToasts()
    val actions = PageActions(onEvent, onBack, onOpen, txMenu)

    if (state.screen.isAccountPage()) {
        AccountPage(state, actions, sheets, toasts)
    } else {
        CategoryPage(state, actions, sheets, toasts)
    }
    PageSheets(state, actions, sheets, toasts)
}

/** Every item of [list] with [modifier], the rows of the kit too. */
internal fun LazyListScope.moved(modifier: Modifier, list: LazyListScope.() -> Unit) {
    MovedList(this, modifier).list()
}

private class MovedList(
    private val list: LazyListScope,
    private val modifier: Modifier,
) : LazyListScope by list {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        list.item(key, contentType) { Box(this@MovedList.modifier, propagateMinConstraints = true) { content() } }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        list.items(count, key, contentType) { index ->
            // The rows of an unfolding group animate as items of the list, a box around them stops that
            if (key?.invoke(index)?.toString()?.startsWith(UnfoldingKey) == true) {
                itemContent(index)
            } else {
                Box(this@MovedList.modifier, propagateMinConstraints = true) { itemContent(index) }
            }
        }
    }
}

/** The key of the rows of "Berikutnya" in `scheduleRows`. */
private const val UnfoldingKey = "next-"

/** The page without its viewModel: for the pictures of a wide window. */
@Composable
fun TransactionsUi(state: TransactionsState, modifier: Modifier = Modifier) {
    Box(modifier) {
        TransactionsPage(state = state, onEvent = {}, onBack = {}, onOpen = {})
    }
}
