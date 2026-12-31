package com.ivy.ui.kit.input

import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.floats.shouldBeWithinPercentageOf
import io.kotest.matchers.shouldBe
import org.junit.Test

class KeypadMorphTest {

    @Test
    fun `panel key area height moves monotonically between digits and calculator without jumping to max`() {
        val digitsKeyH = 48f
        val calcKeyH = 44f
        val digitsGap = 8f
        val calcGap = 4f
        val startH = 4 * digitsKeyH + digitsGap // 200
        val endH = 5 * calcKeyH + calcGap // 224

        morphAreaHeight(digitsKeyH, calcKeyH, digitsGap, calcGap, 0f) shouldBe startH
        morphAreaHeight(digitsKeyH, calcKeyH, digitsGap, calcGap, 1f) shouldBe endH

        var prev = startH
        for (step in 1..20) {
            val p = step / 20f
            val h = morphAreaHeight(digitsKeyH, calcKeyH, digitsGap, calcGap, p)
            (h >= prev) shouldBe true
            h shouldBeLessThanOrEqual endH
            prev = h
        }
        morphAreaHeight(digitsKeyH, calcKeyH, digitsGap, calcGap, .5f).shouldBeWithinPercentageOf(212f, 0.01)
    }

    @Test
    fun `default phone heights stay locked while button gap transitions`() {
        val start = morphAreaHeight(54f, 44f, 8f, 4f, 0f)
        val mid = morphAreaHeight(54f, 44f, 8f, 4f, .5f)
        val end = morphAreaHeight(54f, 44f, 8f, 4f, 1f)
        start shouldBe 224f
        mid shouldBe 224f
        end shouldBe 224f
    }

    @Test
    fun `shared keys stay fully opaque and move smoothly from 3x4 to 4x5`() {
        val dFrame = morphSharedKey(372f, 8f, 54f, 44f, digitsRow = 0, digitsCol = 0, calcRow = 1, calcCol = 0, 0f)
        val mFrame = morphSharedKey(372f, 8f, 54f, 44f, digitsRow = 0, digitsCol = 0, calcRow = 1, calcCol = 0, .5f)
        val cFrame = morphSharedKey(372f, 8f, 54f, 44f, digitsRow = 0, digitsCol = 0, calcRow = 1, calcCol = 0, 1f)

        dFrame.alpha shouldBe 1f
        mFrame.alpha shouldBe 1f
        cFrame.alpha shouldBe 1f
        (dFrame.width > mFrame.width && mFrame.width > cFrame.width) shouldBe true
        (dFrame.y < mFrame.y && mFrame.y < cFrame.y) shouldBe true
        (dFrame.height > mFrame.height && mFrame.height > cFrame.height) shouldBe true
    }

    @Test
    fun `digits-only fades out and calc-only fades and grows in`() {
        val outStart = morphDigitsOnlyKey(372f, 8f, 54f, 44f, digitsRow = 3, digitsCol = 0, 0f)
        val outEnd = morphDigitsOnlyKey(372f, 8f, 54f, 44f, digitsRow = 3, digitsCol = 0, 1f)
        outStart.alpha shouldBe 1f
        outEnd.alpha shouldBe 0f
        outStart.scale shouldBe 1f
        (outEnd.scale < 1f) shouldBe true

        val inStart = morphCalcOnlyKey(372f, 8f, 54f, 44f, calcRow = 0, calcCol = 0, 0f)
        val inMid = morphCalcOnlyKey(372f, 8f, 54f, 44f, calcRow = 0, calcCol = 0, .6f)
        val inEnd = morphCalcOnlyKey(372f, 8f, 54f, 44f, calcRow = 0, calcCol = 0, 1f)
        inStart.alpha shouldBe 0f
        inMid.alpha shouldBeGreaterThan 0f
        inEnd.alpha shouldBe 1f
        (inStart.scale < inMid.scale && inMid.scale < inEnd.scale) shouldBe true
    }

    @Test
    fun `raising keypad always triggers focus clear and keyboard hide, lowering does not`() {
        var raised = 0
        val state = KeypadState(isUp = false)
        state.onRaise = { raised++ }

        state.isUp = false
        raised shouldBe 0

        state.isUp = true
        raised shouldBe 1

        // Re-tapping amount while keypad state is already true still clears text focus
        state.isUp = true
        raised shouldBe 2

        state.isUp = false
        raised shouldBe 2
    }

    @Test
    fun `bottom padding trades keyboard space for keypad space without double stacking`() {
        val nav = 24
        keypadPanelBottomPadding(navigationPx = nav, imePx = 0, keysPx = 0) shouldBe 24
        keypadPanelBottomPadding(navigationPx = nav, imePx = 300, keysPx = 0) shouldBe 300
        keypadPanelBottomPadding(navigationPx = nav, imePx = 150, keysPx = 100) shouldBe 50
        keypadPanelBottomPadding(navigationPx = nav, imePx = 150, keysPx = 224) shouldBe 24
        keypadPanelBottomPadding(navigationPx = nav, imePx = 0, keysPx = 224) shouldBe 24
    }

    @Test
    fun `ime focus tracker clears focus when keyboard closes after being visible`() {
        val tracker = ImeFocusTracker()
        // Before keyboard opens, focus stays
        tracker.onImeChanged(isImeVisible = false, isFocused = true) shouldBe false
        // Keyboard opens
        tracker.onImeChanged(isImeVisible = true, isFocused = true) shouldBe false
        // Back gesture dismisses keyboard while field is still focused -> clear focus
        tracker.onImeChanged(isImeVisible = false, isFocused = true) shouldBe true
        // Subsequent idle frames stay false
        tracker.onImeChanged(isImeVisible = false, isFocused = false) shouldBe false
    }

    @Test
    fun `ime focus tracker is not armed by dialog or sheet keyboard while unfocused`() {
        val tracker = ImeFocusTracker()
        // Keyboard opens for a sheet/dialog while underlying field is unfocused
        tracker.onImeChanged(isImeVisible = true, isFocused = false) shouldBe false
        // User focuses underlying field right as sheet closes and IME hides -> must not clear focus
        tracker.onImeChanged(isImeVisible = false, isFocused = true) shouldBe false
        // Hardware / floating keyboard never insets bottom -> never clears focus
        repeat(5) {
            tracker.onImeChanged(isImeVisible = false, isFocused = true) shouldBe false
        }
    }

    @Test
    fun `two-column keypad keeps action button height locked between digits and calculator`() {
        val keyH = 56f
        val calcH = keyH * .8f
        val gap = 16f
        val start = morphAreaHeight(keyH, calcH, gap, gap, 0f)
        val mid = morphAreaHeight(keyH, calcH, gap, gap, .5f)
        val end = morphAreaHeight(keyH, calcH, gap, gap, 1f)
        start shouldBe mid
        mid shouldBe end
    }
}
