package com.ivy.piechart

import io.kotest.matchers.collections.shouldBeSortedDescending
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class DonutGeometryTest {

    @Test
    fun `sweeps are proportional when every slice is large enough`() {
        sliceSweeps(listOf(50.0, 25.0, 25.0), minSweep = 4.0) shouldBe listOf(180.0, 90.0, 90.0)
    }

    @Test
    fun `a tiny slice gets the minimum and the ring stays full`() {
        val sweeps = sliceSweeps(listOf(1_000_000.0, 5_000.0, 0.01), minSweep = 4.0)

        sweeps[1] shouldBe 4.0
        sweeps[2] shouldBe 4.0
        sweeps.sum() shouldBe (360.0 plusOrMinus 0.001)
    }

    @Test
    fun `more slices than the minimum allows still fit in the ring`() {
        val sweeps = sliceSweeps(List(200) { 200.0 - it }, minSweep = 4.0)

        sweeps.sum() shouldBe (360.0 plusOrMinus 0.001)
        sweeps.last() shouldBeGreaterThanOrEqual 1.8
        sweeps.shouldBeSortedDescending()
    }

    @Test
    fun `an angle maps to the slice that covers it`() {
        val sweeps = listOf(180.0, 90.0, 90.0)

        sliceAt(0.0, sweeps) shouldBe 0
        sliceAt(180.0, sweeps) shouldBe 1
        sliceAt(359.9, sweeps) shouldBe 2
        sliceAt(10.0, emptyList()) shouldBe null
    }
}
