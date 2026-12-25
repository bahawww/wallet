package com.ivy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.system.growsLess
import com.ivy.design.system.rowDetail
import com.ivy.design.system.screenTitle
import com.ivy.design.system.tabTitle
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop

/**
 * Frame of every screen that is opened on top of the main tabs. Pass the given padding to the list as
 * `contentPadding`, so rows scroll under the system bars. A list that can open at a place further down
 * must tell whether it [isScrolled], because the frame only sees it move.
 */
@Composable
fun WalletScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    isScrolled: (() -> Boolean)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    val typography = MaterialTheme.typography
    ScreenFrame(
        modifier = modifier,
        bar = {
            BackButton(onClick = onBack)
            if (subtitle == null) {
                TopBarTitle(text = title, style = typography.screenTitle)
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        modifier = Modifier.semantics { heading() },
                        text = title,
                        style = typography.screenTitle.growsLess(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = typography.rowDetail.growsLess(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            actions()
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        isScrolled = isScrolled,
        content = content
    )
}

/**
 * Frame of a tab. The dock floats over it, so lists end with [TabBottomSpace]. The title has the same
 * place on every tab. [isScrolled] is like the one of [WalletScaffold].
 */
@Composable
fun TabScaffold(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    isScrolled: (() -> Boolean)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    ScreenFrame(
        modifier = modifier,
        bar = {
            Spacer(Modifier.width(TabTitleInset))
            TopBarTitle(text = title, style = MaterialTheme.typography.tabTitle)
            actions()
        },
        isScrolled = isScrolled,
        content = content
    )
}

@Composable
private fun ScreenFrame(
    bar: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    isScrolled: (() -> Boolean)? = null,
    backdrop: Backdrop = rememberBackdrop(),
    content: @Composable (PaddingValues) -> Unit
) {
    val scrolled = rememberScrolledDistance()
    Scaffold(
        modifier = modifier.nestedScroll(scrolled),
        topBar = {
            TopBar(
                backdrop = backdrop,
                isScrolled = isScrolled ?: scrolled.isPast(),
                content = bar
            )
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            content(BelowBar(innerPadding))
        }
    }
}

/** The padding of the frame and the gap that every screen has below its bar. */
private data class BelowBar(private val frame: PaddingValues) : PaddingValues {
    override fun calculateTopPadding(): Dp = frame.calculateTopPadding() + TopBarGap
    override fun calculateBottomPadding(): Dp = frame.calculateBottomPadding()
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
        frame.calculateLeftPadding(layoutDirection)

    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
        frame.calculateRightPadding(layoutDirection)
}

/** Below the last row of a tab, so that the dock does not cover it. Without the navigation bar. */
val TabBottomSpace: Dp = 112.dp

private val TabTitleInset = 12.dp
