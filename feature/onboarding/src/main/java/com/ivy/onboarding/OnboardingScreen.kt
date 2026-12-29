package com.ivy.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

@Composable
fun OnboardingScreen(screen: OnboardingScreen) {
    val viewModel: OnboardingViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val overlay = LocalKitOverlay.current

    val failed = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)

    LaunchedEffect(Unit) {
        viewModel.start(screen)
        viewModel.returned(nav.takeResult())
    }
    LaunchedEffect(state.failures) {
        if (state.failures > 0) {
            overlay.show(KitToast(failed, retry, isError = true) { viewModel.retry() })
        }
    }

    // Back on the first page leaves the app, or returns to Settings
    BackHandler(enabled = state.step != OnboardingState.First && nav.currentScreen == screen) {
        viewModel.onEvent(OnboardingEvent.Back)
    }

    IntroPage(state = state, onEvent = viewModel::onEvent)
}
