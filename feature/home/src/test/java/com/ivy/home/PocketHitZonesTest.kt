package com.ivy.home

import androidx.compose.ui.unit.IntSize
import com.ivy.ui.kit.benda.computePocketHitZones
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class PocketHitZonesTest {

    @Test
    fun `normal phone pocket gives front card the notch and upper empty area while keeping middle inert`() {
        val zones = computePocketHitZones(
            pocketWidthPx = 372,
            pocketHeightPx = 118,
            edgePadPx = 24,
            floorPx = 20,
            marginXPx = 12,
            marginYPx = 6,
            minHeightPx = 48,
            leftContent = IntSize(width = 96, height = 42),
            rightContent = IntSize(width = 90, height = 42),
        )

        val left = zones.leftRect.shouldNotBeNull()
        val right = zones.rightRect.shouldNotBeNull()

        // Notch (0..20) and empty leather above labels (20..50) belong to the front card
        zones.frontBottomPx shouldBe 50
        left.top shouldBe 50
        right.top shouldBe 50
        left.bottom shouldBe 104
        right.bottom shouldBe 104
        left.height shouldBeGreaterThanOrEqualTo 48
        right.height shouldBeGreaterThanOrEqualTo 48

        // Each label gets its own width + 12 px margin on both sides
        left.left shouldBe 12
        left.right shouldBe 132
        right.left shouldBe 246
        right.right shouldBe 360

        // Middle between the two buttons stays inert
        (left.right < right.left) shouldBe true

        // Visual text placement stays identical to edgePad / floor
        (left.left + zones.leftTextOffset.x) shouldBe 24
        (left.top + zones.leftTextOffset.y) shouldBe 56
        (right.left + zones.rightTextOffset.x) shouldBe 258
        (right.top + zones.rightTextOffset.y) shouldBe 56
    }

    @Test
    fun `short window pocket still gives front card the notch`() {
        val zones = computePocketHitZones(
            pocketWidthPx = 320,
            pocketHeightPx = 90,
            edgePadPx = 24,
            floorPx = 15,
            marginXPx = 12,
            marginYPx = 6,
            minHeightPx = 48,
            leftContent = IntSize(width = 90, height = 39),
            rightContent = IntSize(width = 84, height = 39),
        )

        zones.frontBottomPx shouldBe 30
        zones.leftRect.shouldNotBeNull().height shouldBeGreaterThanOrEqualTo 48
        zones.rightRect.shouldNotBeNull().height shouldBeGreaterThanOrEqualTo 48
    }

    @Test
    fun `small label height expands touch target up to 48 without shifting visual text`() {
        val zones = computePocketHitZones(
            pocketWidthPx = 372,
            pocketHeightPx = 118,
            edgePadPx = 24,
            floorPx = 20,
            marginXPx = 12,
            marginYPx = 6,
            minHeightPx = 48,
            leftContent = IntSize(width = 80, height = 28),
            rightContent = null,
        )

        val left = zones.leftRect.shouldNotBeNull()
        left.height shouldBe 48
        left.bottom shouldBe 104
        left.top shouldBe 56
        zones.frontBottomPx shouldBe 56
        (left.left + zones.leftTextOffset.x) shouldBe 24
        (left.top + zones.leftTextOffset.y) shouldBe 70
    }

    @Test
    fun `large font never lets left and right hit rects overlap or exceed pocket bounds`() {
        val zones = computePocketHitZones(
            pocketWidthPx = 320,
            pocketHeightPx = 118,
            edgePadPx = 24,
            floorPx = 20,
            marginXPx = 12,
            marginYPx = 6,
            minHeightPx = 48,
            leftContent = IntSize(width = 135, height = 74),
            rightContent = IntSize(width = 135, height = 74),
        )

        val left = zones.leftRect.shouldNotBeNull()
        val right = zones.rightRect.shouldNotBeNull()
        (left.right <= right.left) shouldBe true
        (left.left >= 0) shouldBe true
        (right.right <= 320) shouldBe true
        (zones.frontBottomPx >= 0) shouldBe true
    }

    @Test
    fun `tablet pane lower floor adjusts hit rect without moving front card onto text`() {
        val zones = computePocketHitZones(
            pocketWidthPx = 420,
            pocketHeightPx = 118,
            edgePadPx = 24,
            floorPx = 17, // 20 - 3 dp pane drop
            marginXPx = 12,
            marginYPx = 6,
            minHeightPx = 48,
            leftContent = IntSize(width = 96, height = 42),
            rightContent = IntSize(width = 96, height = 42),
        )

        val left = zones.leftRect.shouldNotBeNull()
        zones.frontBottomPx shouldBe 53
        (left.top + zones.leftTextOffset.y) shouldBe 59
        left.bottom shouldBe 107
    }
}
