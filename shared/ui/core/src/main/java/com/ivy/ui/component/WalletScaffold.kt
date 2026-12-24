package com.ivy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.ui.motion.backdropBlur
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop

/**
 * Frame of every screen that is opened on top of the main tabs. The title is large at the top of
 * the list and collapses into the bar on scroll. Pass the given padding to the list as
 * `contentPadding`, so rows scroll under the system bars.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    content: @Composable (PaddingValues) -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val backdrop = rememberBackdrop()
    val surface = MaterialTheme.colorScheme.surface
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = GlassAlpha)
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                modifier = Modifier
                    // The tint is drawn below, so a scroll does not recompose the bar
                    .backdropBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        background = surface,
                        tint = surface.copy(alpha = 0f),
                        // At the top of the list the bar is opaque
                        visible = { scrollBehavior.state.overlappedFraction > 0f }
                    )
                    .drawBehind {
                        drawRect(lerp(surface, glassTint, scrollBehavior.state.overlappedFraction))
                    },
                title = {
                    Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                subtitle = subtitle?.let {
                    { Text(text = it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                },
                navigationIcon = {
                    BackButton(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        onClick = onBack
                    )
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                scrollBehavior = scrollBehavior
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
                .background(surface)
        ) {
            content(innerPadding)
        }
    }
}

// Text on the glass keeps 4.5:1 over anything that scrolls under it
private const val GlassAlpha = 0.78f
