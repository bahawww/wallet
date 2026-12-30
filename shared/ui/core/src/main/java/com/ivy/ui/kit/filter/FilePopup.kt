package com.ivy.ui.kit.filter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the size made with Kit.type.style
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSheetColors
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.PopupLayerRoom
import com.ivy.ui.kit.benda.MiniPrinter
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.component.KitButtonPair
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.frame.LocalKitLayer
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.FileJob

private val PopupSide = 24.dp

// How much of the paper is still in the slot: 1 = nothing out
private const val AllIn = 1f
private const val PrintingStill = .34f
private const val SlowStill = .08f
private const val FailedStill = .72f
private const val Out = 0f
private const val RestMillis = 300

/** Export and backup. [onCancel] = the left button, back and a tap beside it, in every state. */
@Composable
fun FilePopup(job: FileJob, onCancel: () -> Unit, onShare: () -> Unit, onRetry: () -> Unit) {
    val title = jobTitle(job)
    KitLayer(KitLayerKind.Popup, onCancel) {
        Card(title) {
            Printer(job, Modifier.padding(bottom = 20.dp))
            BasicText(
                text = title,
                modifier = Modifier.fillMaxWidth().semantics {
                    liveRegion = if (job is FileJob.Failed) LiveRegionMode.Assertive else LiveRegionMode.Polite
                },
                style = Kit.type.popup.copy(
                    color = Kit.colors.on,
                    textAlign = TextAlign.Center,
                    lineBreak = LineBreak.Heading,
                ),
            )
            Words(job)
            KitButtonPair(
                left = stringResource(
                    if (job is FileJob.Done) R.string.k3_common_close else R.string.k3_common_cancel
                ),
                onLeft = onCancel,
                right = stringResource(
                    if (job is FileJob.Failed) R.string.k3_common_retry else R.string.k3_common_share
                ),
                onRight = if (job is FileJob.Failed) onRetry else onShare,
                modifier = Modifier.padding(top = 24.dp),
                enabled = job !is FileJob.Running,
            )
        }
    }
}

@Composable
private fun jobTitle(job: FileJob): String = stringResource(
    when (job) {
        is FileJob.Running -> R.string.k3_export_running
        is FileJob.Done -> R.string.k3_export_ready
        is FileJob.Failed -> if (job.isBackup) R.string.k3_common_backup_failed else R.string.k3_export_failed
    }
)

/** The card of ConfirmPopup: in the middle, at most 330 wide, from .94 in and to .97 out. */
@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    val motion = LocalKitLayer.current
    val colors = Kit.colors
    KitSheetColors {
        Box(Modifier.fillMaxSize().padding(horizontal = PopupSide), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .padding(vertical = PopupSide)
                    .widthIn(max = KitSize.MaxPopup)
                    .fillMaxWidth()
                    .kitShadowLayer(PopupLayerRoom) {
                        val there = motion.progress.value
                        val scale = if (motion.isLeaving) .97f + .03f * there else .94f + .06f * there
                        scaleX = scale
                        scaleY = scale
                        // The fade out is over before the size is
                        alpha = if (motion.isLeaving) {
                            (1f - (1f - there) * KitTime.PopupOut / KitTime.PopupFade).coerceAtLeast(0f)
                        } else {
                            there
                        }
                    }
                    .kitDrops(Kit.shadow.popup, KitRadius.Popup)
                    .background(colors.dockS, KitRadius.Popup)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { paneTitle = title }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, top = 28.dp, end = 18.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { content() }
        }
    }
}

/**
 * The paper comes out in 1.5 s and waits just before its end while the file is not there yet. A failure stops it where
 * it is. Without motion it is just out.
 */
@Composable
private fun Printer(job: FileJob, modifier: Modifier = Modifier) {
    val isStill = LocalInspectionMode.current
    val calm = Kit.calm
    val still = when (job) {
        is FileJob.Running -> PrintingStill
        is FileJob.Done -> Out
        is FileJob.Failed -> FailedStill
    }
    val hidden = remember { Animatable(if (isStill || job !is FileJob.Running) still else AllIn) }
    LaunchedEffect(job::class) {
        when {
            isStill -> hidden.snapTo(still)
            calm -> hidden.snapTo(if (job is FileJob.Failed) FailedStill else Out)
            job is FileJob.Running -> {
                hidden.snapTo(AllIn)
                // Only the end is left out, so the paper waits there while the file is not ready
                val print = tween<Float>(PrintMillis.toInt(), easing = KitCurve.Run) // kit-ok: 1500 ms of 9.3
                hidden.animateTo(SlowStill, print)
            }

            job is FileJob.Done -> hidden.animateTo(Out, kitTween(RestMillis))
            hidden.value > FailedStill -> hidden.snapTo(FailedStill)
        }
    }
    MiniPrinter(
        ink = PaperInk.of(Kit.colors.isDark),
        modifier = modifier.clearAndSetSemantics { },
        hidden = { hidden.value },
    )
}

/** The file name or what went wrong, always as high as the longest of them. */
@Composable
private fun Words(job: FileJob) {
    val full = stringResource(R.string.k3_export_full)
    val other = stringResource(R.string.k3_export_other_folder)
    var name by remember { mutableStateOf("") }
    val text = when (job) {
        is FileJob.Running -> job.name.also { name = it }
        is FileJob.Done -> job.name.also { name = it }
        is FileJob.Failed -> if (job.isFull) full else other
    }
    val type = Kit.type
    val style = type.style(15, type.k, 1.4f, FontWeight.Medium, -.016f, cap = .047f) // kit-ok: 15 of 9.3
        .copy(color = Kit.colors.on2, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading)
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        listOf(full, other, name).forEach {
            BasicText(it, Modifier.fillMaxWidth().alpha(0f).clearAndSetSemantics { }, style)
        }
        BasicText(text, Modifier.fillMaxWidth(), style)
    }
}
