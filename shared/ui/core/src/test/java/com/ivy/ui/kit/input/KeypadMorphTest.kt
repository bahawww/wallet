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

    @Test
    fun `at rest only keys of the active pad are placed and no cells overlap`() {
        val configs = listOf(false, true).flatMap { isRtl ->
            listOf(false, true).flatMap { isCalcOrder ->
                listOf(false, true).flatMap { hasDecimals ->
                    listOf(320f, 372f, 440f).flatMap { width ->
                        listOf(34f to 36f, 40f to 36f, 48f to 44f, 54f to 44f, 68f to 54.4f).flatMap { (dH, cH) ->
                            listOf(false, true).map { isCalc ->
                                morphKeyFrames(
                                    totalWidth = width,
                                    gap = 8f,
                                    digitsKeyHeight = dH,
                                    calcKeyHeight = cH,
                                    isCalculatorOrder = isCalcOrder,
                                    hasDecimals = hasDecimals,
                                    isCalculating = isCalc,
                                    progress = if (isCalc) 1f else 0f,
                                    isRtl = isRtl,
                                ) to isCalc
                            }
                        }
                    }
                }
            }
        }
        configs.forEach { (cells, isCalc) ->
            cells.size shouldBe if (isCalc) 20 else 12
            cells.all { it.enabled } shouldBe true
            assertExclusiveHitTargets(cells)
        }
    }

    @Test
    fun `during morph leaving keys are disabled and never win hit tests over active keys`() {
        for (isCalc in listOf(false, true)) {
            val mid = morphKeyFrames(
                totalWidth = 372f,
                gap = 8f,
                digitsKeyHeight = 54f,
                calcKeyHeight = 44f,
                isCalculatorOrder = false,
                hasDecimals = false,
                isCalculating = isCalc,
                progress = 0.35f,
            )
            val active = mid.filter { it.enabled }
            val leaving = mid.filter { !it.enabled }
            (active.isNotEmpty() && leaving.isNotEmpty()) shouldBe true
            if (!isCalc) {
                leaving.all { it.kind == KeyKind.CalcOnly } shouldBe true
                active.any { it.key == "000" } shouldBe true
                active.any { it.key == "bksp" } shouldBe true
            } else {
                leaving.all { it.kind == KeyKind.DigitsOnly } shouldBe true
                active.any { it.key == "mark-calc" } shouldBe true
                active.any { it.key == "eq" } shouldBe true
            }
            // No leaving key may be enabled or intercept any active key's touch targets
            active.none { it.kind == if (!isCalc) KeyKind.CalcOnly else KeyKind.DigitsOnly } shouldBe true
            leaving.none { it.enabled } shouldBe true
            // Every active key's center is strictly inside its own frame and never covered by any leaving key
            active.forEach { cell ->
                val f = cell.frame
                val cx = f.x + f.width / 2f
                val cy = f.y + f.height / 2f
                (cx in f.x..(f.x + f.width) && cy in f.y..(f.y + f.height)) shouldBe true
                // Leaving keys have zero pointer input even when their visual bounds cross active cells
                leaving.filter { other ->
                    val o = other.frame
                    cx >= o.x && cx <= o.x + o.width && cy >= o.y && cy <= o.y + o.height
                }.all { !it.enabled } shouldBe true
            }
        }
    }

    private fun assertExclusiveHitTargets(cells: List<MorphKeyCell>) {
        val inset = 1f
        cells.forEach { cell ->
            val f = cell.frame
            val points = listOf(
                f.x + f.width / 2f to f.y + f.height / 2f,
                f.x + inset to f.y + inset,
                f.x + f.width - inset to f.y + inset,
                f.x + inset to f.y + f.height - inset,
                f.x + f.width - inset to f.y + f.height - inset,
            )
            points.forEach { (px, py) ->
                val hits = cells.filter { other ->
                    val o = other.frame
                    px >= o.x && px <= o.x + o.width &&
                        py >= o.y && py <= o.y + o.height
                }
                hits.map { it.key } shouldBe listOf(cell.key)
            }
        }
    }

    @Test
    fun `lowered panel disables all keys`() {
        val cells = morphKeyFrames(
            totalWidth = 372f,
            gap = 8f,
            digitsKeyHeight = 54f,
            calcKeyHeight = 44f,
            isCalculatorOrder = false,
            hasDecimals = false,
            isCalculating = false,
            progress = 0f,
            isInteractive = false,
        )
        cells.none { it.enabled } shouldBe true
    }
}
