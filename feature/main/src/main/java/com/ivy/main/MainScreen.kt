package com.ivy.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.accounts.AccountsTab
import com.ivy.accounts.PreloadAccounts
import com.ivy.base.model.TransactionType
import com.ivy.home.HomeTab
import com.ivy.home.MoreTab
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.onScreenStart
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.navigation
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.fadingBlur
import com.ivy.ui.motion.rememberBackdrop
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import kotlinx.coroutines.delay

@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.MainScreen(screen: MainScreen) {
    val viewModel: MainViewModel = viewModel()

    val currency by viewModel.currency.observeAsState("")
    val hasTemplates by viewModel.hasTemplates.observeAsState(false)

    onScreenStart {
        viewModel.start(screen)
    }

    // What the next taps need is made ready after the first screen is done and before they come
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(IdleDelayMillis)
        idle = true
    }
    if (idle) PreloadAccounts()

    val ivyContext = ivyWalletCtx()
    UI(
        tab = ivyContext.mainTab,
        baseCurrency = currency,
        hasTemplates = hasTemplates,
        menuPrepared = idle,
        selectTab = viewModel::selectTab,
        onCreateAccount = viewModel::createAccount
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
private fun BoxWithConstraintsScope.UI(
    tab: MainTab,

    baseCurrency: String,
    hasTemplates: Boolean,
    menuPrepared: Boolean,

    selectTab: (MainTab) -> Unit,
    onCreateAccount: (CreateAccountData) -> Unit,
) {
    val backdrop = rememberBackdrop()
    var menuExpanded by remember { mutableStateOf(false) }
    val menuProgress = animateFloatAsState(
        targetValue = if (menuExpanded) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "add menu backdrop"
    )
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    AnimatedContent(
        modifier = Modifier
            .fillMaxSize()
            .backdropSource(backdrop)
            .behindMenu(menuProgress),
        targetState = tab,
        transitionSpec = {
            val towards = if (targetState > initialState) {
                SlideDirection.Start
            } else {
                SlideDirection.End
            }
            ContentTransform(
                targetContentEnter = slideIntoContainer(towards, slide) { it / TabSlidePart } +
                    fadeIn(tween(TabFadeInMillis, delayMillis = TabFadeInDelayMillis)),
                initialContentExit = slideOutOfContainer(towards, slide) { it / TabSlidePart } +
                    fadeOut(tween(TabFadeOutMillis)),
                sizeTransform = null
            )
        },
        label = "tab"
    ) { shownTab ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (shownTab) {
                MainTab.HOME -> this@UI.HomeTab()
                MainTab.ACCOUNTS -> this@UI.AccountsTab()
                MainTab.MORE -> this@UI.MoreTab()
            }
        }
    }

    var accountModalData: AccountModalData? by remember { mutableStateOf(null) }

    BottomBar(
        tab = tab,
        backdrop = backdrop,
        menuExpanded = menuExpanded,
        menuPrepared = menuPrepared,
        setMenuExpanded = { menuExpanded = it },
        selectTab = selectTab,
        addActions = rememberAddActions(hasTemplates),
        showAddAccountModal = {
            accountModalData = AccountModalData(
                account = null,
                balance = 0.0,
                baseCurrency = baseCurrency
            )
        }
    )

    AccountModal(
        modal = accountModalData,
        onCreateAccount = onCreateAccount,
        onEditAccount = { _, _ -> },
        dismiss = {
            accountModalData = null
        }
    )
}

@Composable
private fun rememberAddActions(hasTemplates: Boolean): AddActions {
    val nav = navigation()
    return remember(nav, hasTemplates) {
        fun add(type: TransactionType) = {
            nav.navigateTo(EditTransactionScreen(initialTransactionId = null, type = type))
        }
        AddActions(
            expense = add(TransactionType.EXPENSE),
            income = add(TransactionType.INCOME),
            transfer = add(TransactionType.TRANSFER),
            plannedPayment = {
                nav.navigateTo(
                    EditPlannedScreen(
                        type = TransactionType.EXPENSE,
                        plannedPaymentRuleId = null
                    )
                )
            },
            fromTemplate = if (hasTemplates) {
                { nav.navigateTo(TemplatesScreen) }
            } else {
                null
            }
        )
    }
}

/** Dims and, from Android 12, blurs the content while the add menu is open. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.behindMenu(progress: State<Float>): Modifier {
    val colors = MaterialTheme.colorScheme
    return this
        .drawWithContent {
            drawContent()
            drawRect(colors.scrim, alpha = ScrimAlpha * progress.value.coerceIn(0f, 1f))
        }
        .fadingBlur({ progress.value }, background = colors.surface, radius = MenuBlur)
}

private const val IdleDelayMillis = 800L
private const val ScrimAlpha = 0.32f
private const val TabSlidePart = 8

// Almost one after the other, so that the titles of two tabs do not overlap
private const val TabFadeOutMillis = 80
private const val TabFadeInDelayMillis = 40
private const val TabFadeInMillis = 180
private val MenuBlur = 16.dp

@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Preview
@Composable
private fun PreviewMainScreen() {
    IvyWalletPreview {
        UI(
            tab = MainTab.HOME,
            baseCurrency = "BGN",
            hasTemplates = false,
            menuPrepared = false,
            selectTab = {},
            onCreateAccount = { }
        )
    }
}
