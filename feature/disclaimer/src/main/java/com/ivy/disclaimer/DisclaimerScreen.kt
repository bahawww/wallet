package com.ivy.disclaimer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight // kit-ok: w500 and w600 of intro.md
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ivy.navigation.AfterAgree
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.kitDrops

@Composable
fun DisclaimerScreenImpl(screen: DisclaimerScreen) {
    val viewModel: DisclaimerViewModel = screenScopedViewModel()
    val viewState = viewModel.uiState()
    val nav = navigation()
    val activity = LocalActivity.current
    val overlay = LocalKitOverlay.current

    // Back must leave the app: the screen below is only for people who agreed
    val isExisting = screen.next == AfterAgree.Existing
    BackHandler(enabled = isExisting && nav.currentScreen == screen) { activity?.moveTaskToBack(true) }

    val failed = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    LaunchedEffect(viewState.failures) {
        if (viewState.failures > 0) {
            overlay.show(
                KitToast(failed, retry, isError = true) {
                    viewModel.onEvent(DisclaimerViewEvent.OnAgreeClick(screen.next))
                }
            )
        }
    }

    DisclaimerScreenUi(
        viewState = viewState,
        next = screen.next,
        onEvent = viewModel::onEvent,
        onBack = { if (isExisting) activity?.moveTaskToBack(true) else nav.back() },
    )
}

@Composable
fun DisclaimerScreenUi(
    viewState: DisclaimerViewState,
    next: AfterAgree,
    onEvent: (DisclaimerViewEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (next == AfterAgree.ViewOnly) R.string.k3_common_close else R.string.k3_agree_accept
    KitPage(
        modifier = modifier,
        bar = { KitBar(title = stringResource(R.string.k3_agree_title), onBack = onBack) },
        bottom = {
            KitButton(
                text = stringResource(label),
                onClick = { onEvent(DisclaimerViewEvent.OnAgreeClick(next)) },
            )
        },
    ) {
        item { Terms(viewState) }
    }
}

private val PaperRadius = 22.dp

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Terms(viewState: DisclaimerViewState) {
    val colors = Kit.colors
    val type = Kit.type
    val style = type.style(14.5f, type.k, 1.45f, FontWeight.Medium, -.016f).copy( // kit-ok: 14.5 of intro.md
        color = colors.on2,
        // The terms are English in every language
        localeList = LocaleList("en"),
    )
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .kitDrops(Kit.shadow.lift, RoundedCornerShape(PaperRadius))
            .background(colors.paper, RoundedCornerShape(PaperRadius))
            .padding(horizontal = 20.dp, vertical = 4.dp)
    ) {
        viewState.checkboxes.forEachIndexed { index, item ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.ln))
            val start = item.text.indexOf(item.keyPhrase).coerceAtLeast(0)
            BasicText(
                text = buildAnnotatedString {
                    append(item.text.substring(0, start))
                    withStyle(SpanStyle(color = colors.on, fontWeight = FontWeight.SemiBold)) { // kit-ok: w600
                        append(item.keyPhrase)
                    }
                    append(item.text.substring(start + item.keyPhrase.length))
                },
                style = style,
                modifier = Modifier.padding(vertical = 16.dp).semantics(mergeDescendants = true) {},
            )
        }
    }
}
