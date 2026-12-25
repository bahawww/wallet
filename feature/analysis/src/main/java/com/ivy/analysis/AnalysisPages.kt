package com.ivy.analysis

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.lerp
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.rememberChoiceMark
import com.ivy.ui.motion.movement
import kotlinx.coroutines.launch

internal enum class AnalysisPage(@param:StringRes val label: Int) {
    Categories(R.string.categories),
    Trends(R.string.trends),
    Report(R.string.reports),
}

/** A page that is on the display. Each choice opens a new one, also of a page that is still leaving. */
@Stable
private class OpenPage(val page: AnalysisPage, opacity: Float) {
    val opacity = Animatable(opacity)

    /** Where it draws the choice, from the top of the display. */
    var choiceY = 0f
}

/**
 * Every page draws the same title and, as its first row, the choice between the pages. The new page
 * fades in over the old ones, so what they have in common stands still. An AnimatedContent would drop
 * the page below one that is still see-through when a third is chosen.
 */
@Composable
internal fun AnalysisPages(content: @Composable (AnalysisPage, pages: @Composable () -> Unit) -> Unit) {
    var page by rememberSaveable { mutableStateOf(AnalysisPage.Categories) }
    val open = remember { mutableStateListOf(OpenPage(page, opacity = 1f)) }
    val mark = rememberChoiceMark(AnalysisPage.entries, page)
    val glide = remember { ChoiceGlide() }
    val scope = rememberCoroutineScope()
    Box {
        open.forEach { shown ->
            key(shown) {
                LaunchedEffect(shown) {
                    shown.opacity.animateTo(1f, tween(PageFadeMillis))
                    val covered = open.indexOf(shown)
                    if (covered > 0) open.removeRange(0, covered)
                }
                Box(Modifier.graphicsLayer { alpha = shown.opacity.value }) {
                    content(shown.page) {
                        Box(
                            modifier = Modifier.onPlaced {
                                shown.choiceY = it.positionInRoot().y
                                if (shown === open.last()) glide.end = shown.choiceY
                            }
                        ) {
                            ConnectedChoice(
                                modifier = Modifier.graphicsLayer { translationY = glide.offsetFrom(shown) },
                                options = AnalysisPage.entries,
                                selected = page,
                                onSelect = {
                                    if (it != page) {
                                        val progress = glide.startAt(shown)
                                        page = it
                                        open += OpenPage(it, opacity = 0f)
                                        scope.launch { progress.animateTo(1f, movement(GlideMillis)) }
                                    }
                                },
                                label = { stringResource(it.label) },
                                mark = mark
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A page can be scrolled a little when another one is chosen, and the new one starts at its top. The
 * choice then moves to its place on both pages together, instead of being at two places at once.
 */
@Stable
private class ChoiceGlide {
    private var progress by mutableStateOf(Animatable(1f))
    private var start = 0f

    /** The place on the page that was chosen last. */
    var end = 0f

    fun startAt(from: OpenPage): Animatable<Float, *> {
        start = from.choiceY + offsetFrom(from)
        return Animatable(0f).also { progress = it }
    }

    fun offsetFrom(open: OpenPage): Float = lerp(start, end, progress.value) - open.choiceY
}

private const val PageFadeMillis = 200

// With the mark
private const val GlideMillis = 380
