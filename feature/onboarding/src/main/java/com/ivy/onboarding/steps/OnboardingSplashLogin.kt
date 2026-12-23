package com.ivy.onboarding.steps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.ivy.design.system.hero
import com.ivy.design.system.onHero
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.setStatusBarDarkTextCompat
import com.ivy.onboarding.OnboardingState
import com.ivy.ui.R

private const val LightSurfaceLuminance = 0.5f
private const val MarkWidthPart = 0.62f
private const val MarkHeightPart = 0.38f
private const val LogoPart = 0.52f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingSplashLogin(
    onboardingState: OnboardingState,
    onSkip: () -> Unit,
) {
    val loginVisible = onboardingState == OnboardingState.LOGIN
    val loginAlpha by animateFloatAsState(
        targetValue = if (loginVisible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "loginAlpha"
    )

    val view = LocalView.current
    val lightTheme = MaterialTheme.colorScheme.surface.luminance() > LightSurfaceLuminance
    DisposableEffect(view, lightTheme) {
        setStatusBarDarkTextCompat(view = view, darkText = false)
        onDispose { setStatusBarDarkTextCompat(view = view, darkText = lightTheme) }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp)
        ) {
            val markSize = min(maxWidth * MarkWidthPart, maxHeight * MarkHeightPart)
            Column(modifier = Modifier.fillMaxSize()) {
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(markSize)
                        .background(
                            color = MaterialTheme.colorScheme.onHero,
                            shape = MaterialShapes.Cookie9Sided.toShape()
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        modifier = Modifier.size(markSize * LogoPart),
                        painter = painterResource(R.drawable.wallet_logo),
                        contentDescription = null
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.displayLargeEmphasized
                )
                Text(
                    text = stringResource(R.string.your_personal_money_manager),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(40.dp))
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .alpha(loginAlpha),
                    onClick = onSkip,
                    enabled = loginVisible,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onHero,
                        contentColor = MaterialTheme.colorScheme.hero
                    )
                ) {
                    Text(
                        text = stringResource(R.string.get_started),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                }
            }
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
