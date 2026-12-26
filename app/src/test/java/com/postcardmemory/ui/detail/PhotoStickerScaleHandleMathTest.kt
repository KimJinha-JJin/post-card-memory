package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 173일차 작업 D: [beginPhotoStickerScaleHandleGesture]와 [computePhotoStickerScaleHandleDrag]의
 * 좌표계 기준점(startOffset 포함), 특이점 방어, 연속 조절 무드리프트, 0 크기 가드를 검증한다.
 */
class PhotoStickerScaleHandleMathTest {

    @Test
    fun centeredSticker_outwardDragEnlargesAndKeepsCenter() {
        // 864x864 캔버스, base=360px, scale=1.0 -> startOffset=(252,252), center=(432,432)
        // handleTopLeft=(228,228), 보이는 핸들 중심 startTouchInHandle=(96,96) -> 캔버스 (576,576)
        val anchor = beginPhotoStickerScaleHandleGesture(
            stickerOffset = null,
            stickerScale = 1f,
            baseStickerPx = 360f,
            postcardSize = IntSize(864, 864),
            handleTouchPx = 132f,
            startTouchInHandle = Offset(96f, 96f)
        )
        assertNotNull(anchor)
        anchor!!
        assertEquals(Offset(432f, 432f), anchor.startCenter)
        assertEquals(Offset(576f, 576f), anchor.startTouch)

        val (newScale, newOffset) = computePhotoStickerScaleHandleDrag(
            anchor = anchor,
            accumulatedDrag = Offset(50f, 50f),
            baseStickerPx = 360f
        )
        assertEquals(1.3472f, newScale, 0.01f)
        val newSide = 360f * newScale
        val newCenter = newOffset + Offset(newSide / 2f, newSide / 2f)
        assertEquals(432f, newCenter.x, 0.01f)
        assertEquals(432f, newCenter.y, 0.01f)
    }

    @Test
    fun singularityOffset_smallDragDoesNotExplodeScale() {
        // 과거 startOffset 누락 시 startOffset=(144,144)에서 startTouch=(324,324) == center -> distance=1f 폭발
        val anchor = beginPhotoStickerScaleHandleGesture(
            stickerOffset = Offset(144f, 144f),
            stickerScale = 1f,
            baseStickerPx = 360f,
            postcardSize = IntSize(864, 864),
            handleTouchPx = 132f,
            startTouchInHandle = Offset(96f, 96f)
        )!!
        val (newScale, _) = computePhotoStickerScaleHandleDrag(
            anchor = anchor,
            accumulatedDrag = Offset(2f, 2f),
            baseStickerPx = 360f
        )
        assertEquals(1.0139f, newScale, 0.005f)
    }

    @Test
    fun scaleBoundsAndConsecutiveDrags_preserveCenterWithoutDrift() {
        val anchor1 = beginPhotoStickerScaleHandleGesture(
            stickerOffset = Offset(200f, 180f),
            stickerScale = 1f,
            baseStickerPx = 360f,
            postcardSize = IntSize(864, 864),
            handleTouchPx = 132f,
            startTouchInHandle = Offset(96f, 96f)
        )!!
        val (scale1, offset1) = computePhotoStickerScaleHandleDrag(
            anchor = anchor1,
            accumulatedDrag = Offset(72f, 72f),
            baseStickerPx = 360f
        )
        assertEquals(1.5f, scale1, 0.005f)

        // 2차 조절: 직전 결과에서 원래 크기로 되돌리기
        val anchor2 = beginPhotoStickerScaleHandleGesture(
            stickerOffset = offset1,
            stickerScale = scale1,
            baseStickerPx = 360f,
            postcardSize = IntSize(864, 864),
            handleTouchPx = 132f,
            startTouchInHandle = Offset(96f, 96f)
        )!!
        val (scale2, offset2) = computePhotoStickerScaleHandleDrag(
            anchor = anchor2,
            accumulatedDrag = Offset(-72f, -72f),
            baseStickerPx = 360f
        )
        assertTrue("2차 축소 후 1배 근처 복귀: $scale2", abs(scale2 - 1f) < 0.08f)
        val center2 = offset2 + Offset(360f * scale2 / 2f, 360f * scale2 / 2f)
        assertEquals(anchor1.startCenter.x, center2.x, 0.05f)
        assertEquals(anchor1.startCenter.y, center2.y, 0.05f)

        // 상한(2.5)·하한(0.5) 클램프 확인
        val (clampedMax, _) = computePhotoStickerScaleHandleDrag(anchor1, Offset(1000f, 1000f), 360f)
        val (clampedMin, _) = computePhotoStickerScaleHandleDrag(anchor1, Offset(-144f, -144f), 360f)
        assertEquals(2.5f, clampedMax, 0.0001f)
        assertEquals(0.5f, clampedMin, 0.0001f)
    }

    @Test
    fun zeroPostcardSizeOrNonPositiveBaseSize_returnsNull() {
        assertNull(
            beginPhotoStickerScaleHandleGesture(
                stickerOffset = Offset(100f, 100f),
                stickerScale = 1f,
                baseStickerPx = 360f,
                postcardSize = IntSize.Zero,
                handleTouchPx = 132f,
                startTouchInHandle = Offset(96f, 96f)
            )
        )
        assertNull(
            beginPhotoStickerScaleHandleGesture(
                stickerOffset = Offset(100f, 100f),
                stickerScale = 1f,
                baseStickerPx = 0f,
                postcardSize = IntSize(864, 864),
                handleTouchPx = 132f,
                startTouchInHandle = Offset(96f, 96f)
            )
        )
    }
}
