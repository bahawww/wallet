package com.ivy.onboarding.steps

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import com.ivy.design.system.hero
import com.ivy.design.system.onHero
import com.ivy.legacy.IvyWalletPreview
import com.ivy.onboarding.OnboardingState
import com.ivy.ui.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MarkWidthPart = 0.62f
private const val MarkHeightPart = 0.38f
private const val LogoPart = 0.52f
private const val LogoStartScale = 0.4f
private const val LogoStartDegrees = -120f
private const val TitleDelayMillis = 120L
private val RiseDistance = 24.dp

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

    // Only on the splash, so a way back to this screen does not replay the entrance
    val preview = LocalInspectionMode.current
    val enters = remember { !preview && onboardingState == OnboardingState.SPLASH }
    val logo = remember { Animatable(if (enters) 0f else 1f) }
    val title = remember { Animatable(if (enters) 0f else 1f) }
    val logoSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val titleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        launch { logo.animateTo(1f, logoSpec) }
        delay(TitleDelayMillis)
        title.animateTo(1f, titleSpec)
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
                        .align(Alignment.CenterHorizontally)
                        .size(markSize)
                        .graphicsLayer {
                            alpha = logo.value.coerceIn(0f, 1f)
                            scaleX = lerp(LogoStartScale, 1f, logo.value)
                            scaleY = scaleX
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = (1f - logo.value) * LogoStartDegrees }
                            .background(
                                color = MaterialTheme.colorScheme.onHero,
                                shape = MaterialShapes.Cookie9Sided.toShape()
                            )
                    )
                    Image(
                        modifier = Modifier.size(markSize * LogoPart),
                        painter = painterResource(R.drawable.wallet_logo),
                        contentDescription = null
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .riseIn { title.value },
                    text = "Wallet",
                    style = MaterialTheme.typography.displayLargeEmphasized,
                    textAlign = TextAlign.Center
                )
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .riseIn { title.value },
                    text = stringResource(R.string.your_personal_money_manager),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(40.dp))
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .riseIn { loginAlpha },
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

private fun Modifier.riseIn(progress: () -> Float): Modifier = graphicsLayer {
    val value = progress()
    alpha = value.coerceIn(0f, 1f)
    translationY = (1f - value) * RiseDistance.toPx()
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
