package com.ivy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.design.system.rowTitle
import com.ivy.ui.R
import kotlinx.coroutines.delay

private const val SpinnerDelayMillis = 250L
private const val EntranceScale = 0.6f
private const val EntranceDegrees = -30f

/** Empty states that had their entrance, so that it does not play again on a later visit. */
private val enteredStates = mutableSetOf<Pair<Int, String>>()

/** What a list shows when it has nothing to show, and the way out of it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {}
) {
    val settled = LocalInspectionMode.current
    val entrance = remember {
        Animatable(if (settled || icon to title in enteredStates) 1f else 0f)
    }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        enteredStates.add(icon to title)
        entrance.animateTo(1f, spec)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconCircle(
            modifier = Modifier.graphicsLayer {
                val scale = EntranceScale + (1f - EntranceScale) * entrance.value
                scaleX = scale
                scaleY = scale
                rotationZ = EntranceDegrees * (1f - entrance.value)
            },
            icon = icon,
            size = 96.dp
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        action()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    // A short load shows no spinner at all
    val settled = LocalInspectionMode.current
    var visible by remember { mutableStateOf(settled) }
    LaunchedEffect(Unit) {
        delay(SpinnerDelayMillis)
        visible = true
    }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())
        ) {
            ContainedLoadingIndicator()
        }
    }
}

/** The only row of a screen while there is no transaction at all. */
@Composable
fun FirstTransactionRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GroupedListItem(
        modifier = modifier,
        index = 0,
        count = 1,
        onClick = onClick,
        leading = { IconCircle(icon = R.drawable.ic_add) }
    ) {
        Text(
            text = stringResource(R.string.record_first_transaction),
            style = MaterialTheme.typography.rowTitle
        )
    }
}
