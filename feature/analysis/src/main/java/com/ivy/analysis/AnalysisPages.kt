package com.ivy.analysis

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

/** The [turn] makes each choice a page of its own, which comes in above those that are still leaving. */
private data class OpenPage(val page: AnalysisPage, val turn: Int)

/**
 * Every page draws the same title and, as its first row, the choice between the pages. The new page
 * fades in over the old one, so what both have in common stands still.
 */
@Composable
internal fun AnalysisPages(content: @Composable (AnalysisPage, pages: @Composable () -> Unit) -> Unit) {
    var page by rememberSaveable { mutableStateOf(AnalysisPage.Categories) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    val mark = rememberChoiceMark(AnalysisPage.entries, page)
    val glide = remember { ChoiceGlide() }
    val scope = rememberCoroutineScope()
    AnimatedContent(
        targetState = OpenPage(page, turn),
        contentKey = { it.turn },
        transitionSpec = {
            fadeIn(tween(PageFadeMillis)) togetherWith ExitTransition.KeepUntilTransitionsFinished using null
        },
        label = "Analysis page"
    ) { open ->
        content(open.page) {
            val place = remember { ChoicePlace() }
            Box(
                modifier = Modifier.onPlaced {
                    place.y = it.positionInRoot().y
                    if (open.turn == turn) glide.end = place.y
                }
            ) {
                ConnectedChoice(
                    modifier = Modifier.graphicsLayer { translationY = glide.offsetFrom(place) },
                    options = AnalysisPage.entries,
                    selected = page,
                    onSelect = {
                        if (it != page) {
                            val progress = glide.startAt(place)
                            page = it
                            turn++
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

/** Where a page draws its choice, from the top of the display. */
private class ChoicePlace {
    var y = 0f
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

    fun startAt(place: ChoicePlace): Animatable<Float, *> {
        start = place.y + offsetFrom(place)
        return Animatable(0f).also { progress = it }
    }

    fun offsetFrom(place: ChoicePlace): Float = lerp(start, end, progress.value) - place.y
}

private const val PageFadeMillis = 200

// With the mark
private const val GlideMillis = 380
