package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.sheet
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.Navigation
import com.ivy.navigation.navigation
import com.ivy.ui.motion.isScreenCurrent
import java.util.UUID

const val DURATION_MODAL_ANIM = 200

val SheetShape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * A Material 3 modal bottom sheet with one main action, which is always at the bottom.
 * The sheet handles back, scrim taps, swipes and the keyboard itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UnusedReceiverParameter", "ParameterNaming")
@Composable
fun BoxScope.IvyModal(
    visible: Boolean,
    dismiss: () -> Unit,
    PrimaryAction: @Composable () -> Unit,
    SecondaryActions: (@Composable () -> Unit)? = null,
    scrollState: ScrollState? = rememberScrollState(),
    Content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inComposition by remember { mutableStateOf(visible) }
    // The sheet has its own window, so it would stay above the next screen until this one is gone
    val shown = visible && isScreenCurrent()
    LaunchedEffect(shown) {
        when {
            !shown && inComposition -> {
                sheetState.hide()
                inComposition = false
            }

            shown && !inComposition -> inComposition = true
            // Reopened while the hide animation was still running
            shown && sheetState.targetValue == SheetValue.Hidden -> sheetState.show()
        }
    }

    if (inComposition) {
        ModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = dismiss,
            sheetState = sheetState,
            shape = SheetShape,
            containerColor = MaterialTheme.colorScheme.sheet,
            dragHandle = { SheetGrabber() },
            contentWindowInsets = {
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
            }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (scrollState != null) {
                            Modifier.verticalScroll(scrollState)
                        } else {
                            Modifier
                        }
                    ),
                content = Content
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecondaryActions?.invoke()
                Box(
                    modifier = Modifier.weight(1f),
                    propagateMinConstraints = true
                ) {
                    PrimaryAction()
                }
            }
        }
    }
}

/** Every sheet has the same one. */
@Composable
fun SheetGrabber(modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .padding(top = 12.dp, bottom = 12.dp)
            .size(width = 36.dp, height = 4.dp)
            .background(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                shape = CircleShape
            )
    )
}

@Composable
fun AddModalBackHandling(
    modalId: UUID?,
    visible: Boolean,
    action: () -> Unit
) {
    val latestAction by rememberUpdatedState(action)
    val nav = navigation()
    // The modal of a screen on its way out must not take the back press of the next one
    val active = visible && modalId != null && isScreenCurrent()
    DisposableEffect(active) {
        val handler = modalId?.takeIf { active }?.let { id ->
            Navigation.ModalBackHandler(
                id = id,
                onBackPressed = {
                    latestAction()
                    true
                }
            )
        }
        handler?.let(nav.modalBackHandling::add)
        onDispose { handler?.let(nav.modalBackHandling::remove) }
    }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Preview
@Composable
private fun PreviewIvyModal_minimal() {
    IvyWalletPreview {
        IvyModal(
            visible = true,
            PrimaryAction = {
                ModalSave {
                }
            },
            dismiss = {}
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                modifier = Modifier.padding(horizontal = 20.dp),
                text = "My first Ivy Modal"
            )
        }
    }
}
