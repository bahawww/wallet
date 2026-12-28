package com.ivy.importdata.csvimport

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csv.CSVViewModel
import com.ivy.importdata.csv.ImportEvent
import com.ivy.importdata.csv.ImportMessage
import com.ivy.importdata.csv.ImportState
import com.ivy.importdata.csv.ImportStep
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.rootScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.transform

@OptIn(ExperimentalStdlibApi::class)
@Composable
fun BoxWithConstraintsScope.ImportCSVScreen(screen: ImportScreen) {
    val viewModel: CSVViewModel = screenScopedViewModel()
    val onboardingViewModel: OnboardingViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val ivyContext = ivyWalletCtx()
    val root = rootScreen()

    LaunchedEffect(screen) {
        viewModel.start(screen.restoreBackup, screen.launchedFromOnboarding)
    }
    // The back gesture shows its preview only where the screen does not take the back itself
    DisposableEffect(state.step == ImportStep.Source) {
        if (state.step != ImportStep.Source) {
            nav.onBackPressed[screen] = viewModel::back
        }
        onDispose { nav.onBackPressed.remove(screen) }
    }

    val pickFile = {
        ivyContext.openFile { uri -> viewModel.onEvent(ImportEvent.FilePicked(uri)) }
    }
    ImportToast(state.message, onPick = pickFile, onShow = { viewModel.onEvent(ImportEvent.MessageShown) })

    ImportUi(
        state = state,
        scrolls = rememberImportScrolls(),
        onEvent = viewModel::onEvent,
        actions = ImportActions(
            onBack = { nav.onBackPressed() },
            onPickFile = pickFile,
            onOpenUrl = root::openUrlInBrowser,
            onOpenStore = root::openGooglePlayAppPage,
            onSee = {
                if (screen.launchedFromOnboarding) {
                    // Opens the app by itself
                    onboardingViewModel.importFinished(true)
                } else {
                    ivyContext.selectMainTab(MainTab.HOME)
                    nav.resetBackStack()
                    nav.navigateTo(MainScreen)
                }
            },
        ),
    )
}

@Composable
private fun ImportToast(message: ImportMessage?, onPick: () -> Unit, onShow: () -> Unit) {
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    val pick by rememberUpdatedState(onPick)
    val shown by rememberUpdatedState(onShow)
    LaunchedEffect(message) {
        val toast = when (message) {
            ImportMessage.Photo -> KitToast(
                text = context.getString(R.string.k3_import_photo_toast),
                action = context.getString(R.string.k3_common_change),
                isError = true,
            ) { pick() }

            ImportMessage.Undone -> KitToast(context.getString(R.string.k3_common_undone))
            ImportMessage.UndoFailed -> KitToast(context.getString(R.string.k3_common_undo_failed), isError = true)
            null -> null
        }
        if (toast != null) {
            overlay.show(toast)
            shown()
        }
    }
}

/** What leaves the page: everything else is an [ImportEvent]. */
@Immutable
data class ImportActions(
    val onBack: () -> Unit,
    val onPickFile: () -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onOpenStore: (String) -> Unit,
    val onSee: () -> Unit,
)

/** The steps in the order in which they go. Check and its running import are one page. */
internal enum class ImportPageKey { Source, How, Check, Result }

private fun ImportStep.page(): ImportPageKey = when (this) {
    ImportStep.Source -> ImportPageKey.Source
    ImportStep.How -> ImportPageKey.How
    ImportStep.Check, ImportStep.Running -> ImportPageKey.Check
    ImportStep.Result -> ImportPageKey.Result
}

/** Each step remembers how far it was scrolled. */
@Immutable
data class ImportScrolls(
    val source: LazyListState,
    val how: LazyListState,
    val check: LazyListState,
    val result: LazyListState,
)

@Composable
fun rememberImportScrolls(): ImportScrolls = ImportScrolls(
    source = rememberKitScroll(),
    how = rememberKitScroll(),
    check = rememberKitScroll(),
    result = rememberKitScroll(),
)

private fun moveBetween(from: ImportState, to: ImportState): KitMove {
    val start = from.step.page()
    val end = to.step.page()
    val isSuccess = to.result?.let { it.error == null && !it.isRejected } == true
    return when {
        start == ImportPageKey.Check && end == ImportPageKey.Result && isSuccess -> KitMove.Melt
        end > start -> KitMove.Push
        else -> KitMove.Pop
    }
}

@Composable
fun ImportUi(
    state: ImportState,
    scrolls: ImportScrolls,
    actions: ImportActions,
    onEvent: (ImportEvent) -> Unit,
) {
    val calm = Kit.calm
    val shift = with(LocalDensity.current) { TabShift.roundToPx() }
    AnimatedContent(
        targetState = state,
        contentKey = { it.step.page() },
        transitionSpec = {
            val move = if (calm) KitMove.None else moveBetween(initialState, targetState)
            val transform: ContentTransform = move.transform(shift)
            transform
        },
        label = "step",
    ) { shown ->
        when (shown.step.page()) {
            ImportPageKey.Source -> SourcePage(shown, scrolls.source, actions, onEvent)
            ImportPageKey.How -> HowPage(shown, scrolls.how, actions)
            ImportPageKey.Check -> CheckPage(shown, scrolls.check, actions, onEvent)
            ImportPageKey.Result -> ResultPage(shown, scrolls.result, actions, onEvent)
        }
    }
    ImportSheets(state, onEvent)
}

private val TabShift = 20.dp
