package com.ivy.onboarding.steps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.hero
import com.ivy.legacy.IvyWalletPreview
import com.ivy.onboarding.OnboardingState
import com.ivy.onboarding.R as OnboardingR
import com.ivy.ui.R
import com.ivy.ui.component.OnBluePaper
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.bluePaper
import com.ivy.ui.motion.movement

private val MarkWidth = 132.dp

/** The first screen: the brand on its blue paper and the one way on. */
@Composable
fun OnboardingSplashLogin(
    onboardingState: OnboardingState,
    onSkip: () -> Unit,
) {
    val loginVisible = onboardingState == OnboardingState.LOGIN
    val loginAlpha by animateFloatAsState(
        targetValue = if (loginVisible) 1f else 0f,
        animationSpec = movement(),
        label = "loginAlpha"
    )

    // The paper rounds its lower corners, which have to stay blue here
    val paper = Modifier
        .background(MaterialTheme.colorScheme.hero)
        .bluePaper()
    OnBluePaper {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(paper)
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Image(
                modifier = Modifier.width(MarkWidth),
                painter = painterResource(OnboardingR.drawable.ic_wallet_mark),
                contentDescription = null
            )
            Spacer(Modifier.height(32.dp))
            Text(
                modifier = Modifier.semantics { heading() },
                text = "Wallet",
                style = MaterialTheme.typography.displayLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.your_personal_money_manager),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = loginAlpha },
                text = stringResource(R.string.get_started),
                enabled = loginVisible,
                onClick = onSkip
            )
        }
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        OnboardingSplashLogin(
            onboardingState = OnboardingState.LOGIN,
            onSkip = {}
        )
    }
}
