package com.ivy.onboarding

import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class IntroMotionTest {
    @Test
    fun `icon and title never overlap across the entire rise`() {
        data class Case(val splash: Float, val iconTop: Float, val textTop: Float)

        val cases = listOf(
            // 412x892 phone, font scale 1.0
            Case(splash = 276.5f, iconTop = 106.7f, textTop = 192.7f),
            // 360x780 narrow phone, font scale 1.3
            Case(splash = 241.8f, iconTop = 80.0f, textTop = 166.0f),
            // Large font scale 2.0 on small 600dp height
            Case(splash = 186.0f, iconTop = 6.0f, textTop = 92.0f),
            // Small font scale 0.85 where actual line is taller than sp.toDp()
            Case(splash = 276.5f, iconTop = 109.0f, textTop = 191.5f),
            // Tall display where splash starts close to iconTop
            Case(splash = 140.0f, iconTop = 106.7f, textTop = 192.7f),
            // Very tall display where splash starts above iconTop
            Case(splash = 90.0f, iconTop = 106.7f, textTop = 192.7f),
        )
        val iconSize = 72f
        val titleDrop = 28f

        cases.forEach { case ->
            val clearAt = titleClearAt(case.splash, case.iconTop, iconSize, case.textTop, titleDrop)
            titleRiseProgress(0f, clearAt) shouldBeLessThanOrEqual 1f
            titleRiseProgress(1f, clearAt) shouldBe 1f

            for (step in 0..1_000) {
                val rise = step / 1_000f
                val progress = titleRiseProgress(rise, clearAt)
                val iconBottom = case.splash + (case.iconTop - case.splash) * rise + iconSize
                val titleTextTop = case.textTop + titleDrop * (1f - progress)
                if (progress > 0f) {
                    titleTextTop shouldBeGreaterThanOrEqual iconBottom
                }
            }
        }
    }

    @Test
    fun `title gets smooth fade room instead of popping in at the very end`() {
        val clearAt = titleClearAt(
            splash = 276.5f,
            iconTop = 106.7f,
            iconSize = 72f,
            textTop = 192.7f,
            titleDrop = 28f,
        )
        clearAt shouldBeLessThanOrEqual 0.8f
    }

    @Test
    fun `title starts hidden below its final place when icon starts below it`() {
        val clearAt = titleClearAt(
            splash = 276.5f,
            iconTop = 106.7f,
            iconSize = 72f,
            textTop = 192.7f,
            titleDrop = 28f,
        )
        titleRiseProgress(0f, clearAt) shouldBe 0f
        titleRiseProgress(clearAt, clearAt) shouldBe 0f
        titleRiseProgress(1f, clearAt) shouldBe 1f
    }
}
