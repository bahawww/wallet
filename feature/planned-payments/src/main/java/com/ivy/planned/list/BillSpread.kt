package com.ivy.planned.list

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.roundToInt

private const val FlightTime = 420
private const val FlightDelay = 35

/** The side of a tile in the calendar, as a part of one in a row. */
private const val MarkScale = 33f / 42f

/** Where the tiles of a picked date start: the middle of the mark in the window, and how it is turned. */
internal class SpreadStart(val center: Offset, val tilt: Float)

/** The tiles of a picked date fly from its mark to their rows. */
@Stable
internal class BillSpread {
    /** Null = nothing is flying. */
    var start: SpreadStart? by mutableStateOf(null)
        private set

    /** Where the tile of each row is, top left in the window. */
    val places = mutableStateMapOf<UUID, Offset>()

    /** Top left of the layer of the flying tiles in the window. */
    var origin: Offset by mutableStateOf(Offset.Zero)

    fun fly(from: SpreadStart) {
        places.clear()
        start = from
    }

    fun land() {
        start = null
    }
}

@Composable
internal fun SpreadTiles(spread: BillSpread, bills: ImmutableList<BillUi>) {
    val start = spread.start ?: return
    val half = with(LocalDensity.current) { KitSize.Tile.toPx() / 2 }
    // Also when a row is outside the screen and its tile does not fly
    LaunchedEffect(start) {
        delay((FlightTime + FlightDelay * bills.size).toLong())
        spread.land()
    }
    bills.forEachIndexed { index, bill ->
        val place = spread.places[bill.id] ?: return@forEachIndexed
        key(start, bill.id) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) { progress.animateTo(1f, kitTween(FlightTime, FlightDelay * index)) }
            val from = start.center - Offset(half, half)
            KitTile(
                billTile(bill),
                Modifier
                    .offset {
                        val at = from + (place - from) * progress.value - spread.origin
                        IntOffset(at.x.roundToInt(), at.y.roundToInt())
                    }
                    .graphicsLayer {
                        val scale = MarkScale + (1 - MarkScale) * progress.value
                        scaleX = scale
                        scaleY = scale
                        rotationZ = start.tilt * (1 - progress.value)
                    },
            )
        }
    }
}
