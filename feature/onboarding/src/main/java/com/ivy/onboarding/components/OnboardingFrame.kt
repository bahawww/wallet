package com.ivy.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.design.system.track
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.ui.component.PrimaryButton

const val ONBOARDING_STEPS = 4

/** [step] is the place of the screen in the first run, from 1 to [ONBOARDING_STEPS]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingFrame(
    title: String?,
    text: String? = null,
    step: Int? = null,
    onBack: () -> Unit,
    onSkip: (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackButton(
                    modifier = Modifier.testTag("toolbar_back"),
                    onClick = onBack
                )
                if (step != null) {
                    StepBar(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp, end = 12.dp),
                        step = step
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (onSkip != null) {
                    TextButton(
                        onClick = onSkip,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(text = stringResource(R.string.skip))
                    }
                }
            }
        },
        bottomBar = {
            if (bottomAction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(16.dp)
                ) {
                    bottomAction()
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (title != null) {
                OnboardingHeader(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    title = title,
                    text = text
                )
            }

            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OnboardingHeader(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    Column(
        modifier = modifier.padding(top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            style = MaterialTheme.typography.headlineLargeEmphasized
        )
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StepBar(step: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(
                current = step.toFloat(),
                range = 0f..ONBOARDING_STEPS.toFloat(),
                steps = ONBOARDING_STEPS - 1
            )
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(ONBOARDING_STEPS) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .background(
                        color = if (index < step) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.track
                        },
                        shape = CircleShape
                    )
            )
        }
    }
}

/** The main action of a step. [count] is how many items the action adds. */
@Composable
internal fun OnboardingButton(
    text: String,
    onClick: () -> Unit,
    count: Int? = null,
) {
    PrimaryButton(
        modifier = Modifier.fillMaxWidth(),
        text = if (count != null) "$text ($count)" else text,
        onClick = onClick
    )
}
