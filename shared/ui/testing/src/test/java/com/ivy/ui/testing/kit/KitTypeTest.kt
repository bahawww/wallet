package com.ivy.ui.testing.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.ivy.ui.kit.Kit
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.Test

/** The sizes of 01-dasar.md, in dp. Another size means that the font or the line height is not the one of the design. */
class KitTypeTest : KitShot() {
    @Test
    fun sizes() {
        val found = mutableMapOf<String, Pair<Double, Double>>()
        shot("uji-huruf", KitFrame.L) {
            val measurer = rememberTextMeasurer()
            val type = Kit.type
            fun measure(text: String, style: TextStyle): Pair<Double, Double> {
                val layout = measurer.measure(text, style)
                val density = layout.layoutInput.density.density
                // Android leaves out the space after the last letter, the design has it
                val lastSpace = style.letterSpacing.value * style.fontSize.value
                val width = (layout.getLineRight(0) - layout.getLineLeft(0)) / density + lastSpace
                return width.toDouble() to (layout.size.height / density).toDouble()
            }
            val hero = measure("12.450.000", type.hero)
            val row = measure("Warung Bu Sri", type.row)
            val thin = measure("Warung Bu Sri", type.row.copy(fontWeight = FontWeight(MediumWeight)))
            SideEffect {
                found["hero"] = hero
                found["row"] = row
                found["thin"] = thin
            }
            Box(Modifier.fillMaxSize())
        }
        found.getValue("hero").first shouldBe (261.0 plusOrMinus 1.0)
        found.getValue("hero").second shouldBe (53.0 plusOrMinus 1.0)
        found.getValue("row").first shouldBe (105.5 plusOrMinus 1.0)
        found.getValue("row").second shouldBe (20.0 plusOrMinus 1.0)
        found.getValue("row").first shouldBeGreaterThan found.getValue("thin").first
    }
}

private const val MediumWeight = 500
