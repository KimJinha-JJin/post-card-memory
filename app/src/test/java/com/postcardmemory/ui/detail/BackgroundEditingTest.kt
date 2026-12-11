package com.postcardmemory.ui.detail

import com.postcardmemory.ui.components.postcardBackgroundPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 156일차 배경 색 바 계산과 배경 되돌리기 기록의 순수 규칙. */
class BackgroundEditingTest {

    @Test
    fun stopsAreExactlyTheExistingTwelveColorsInS2Order() {
        assertEquals(12, BACKGROUND_GRADIENT_STOPS.size)
        assertEquals(postcardBackgroundPalette.toSet(), BACKGROUND_GRADIENT_STOPS.toSet())
        assertEquals(0xFF2E2638L, BACKGROUND_GRADIENT_STOPS.first())
        assertEquals(0xFFE4E4E4L, BACKGROUND_GRADIENT_STOPS[1])
        assertEquals(0xFFFFE2F2L, BACKGROUND_GRADIENT_STOPS.last())
    }

    @Test
    fun everyStopIsReachableExactlyAndMapsBackToItsPosition() {
        BACKGROUND_GRADIENT_STOPS.forEachIndexed { i, stop ->
            val p = backgroundStopPosition(i)
            assertEquals(stop, backgroundGradientColorAt(p))
            assertEquals(p, backgroundGradientPositionFor(stop)!!, 0f)
        }
        assertEquals(BACKGROUND_GRADIENT_STOPS.first(), backgroundGradientColorAt(0f))
        assertEquals(BACKGROUND_GRADIENT_STOPS.last(), backgroundGradientColorAt(1f))
    }

    @Test
    fun interpolatedColorsAreOnBarButOffBarColorsAreNotCorrected() {
        val mid = backgroundGradientColorAt(0.5f / 11f)
        assertNotNull("보간 색은 바 위 색", backgroundGradientPositionFor(mid))
        assertNull("직접 고른 색은 바 밖(가장 가까운 색으로 바꾸지 않음)", backgroundGradientPositionFor(0xFF123456L))
        assertNull("투명도가 다른 값도 바 밖", backgroundGradientPositionFor(0x80FFFBF7L))
    }

    @Test
    fun magnetSnapsWithinSixDpOnly() {
        val inner = 300f
        val stop = backgroundStopPosition(3)
        assertEquals(stop, snapBackgroundPosition(stop + 5f / inner, inner, 6f), 0f)
        assertEquals(stop, snapBackgroundPosition(stop - 6f / inner, inner, 6f), 1e-6f)
        val free = stop + 8f / inner
        assertEquals(free, snapBackgroundPosition(free, inner, 6f), 0f)
        assertEquals(0f, snapBackgroundPosition(-0.2f, inner, 6f), 0f)
        assertEquals(1f, snapBackgroundPosition(1.3f, inner, 6f), 0f)
    }

    @Test
    fun magnetZonesDoNotOverlapEvenOnNarrowBar() {
        // 360dp 화면 0.92 폭 - 칩 자리 22 - 팔레트 48 - 여백 = 약 255dp, 손잡이 여백 제외 약 229dp.
        val innerDp = 229f
        val gapDp = innerDp / (BACKGROUND_GRADIENT_STOPS.size - 1)
        assertTrue("정지점 간격 ${gapDp}dp > 자석 지름 12dp", gapDp > 2 * BACKGROUND_STOP_SNAP_DP)
    }

    @Test
    fun adjacentStopActions() {
        val s = BACKGROUND_GRADIENT_STOPS
        assertEquals(s[1], adjacentBackgroundStop(s[0], +1))
        assertEquals(s[0], adjacentBackgroundStop(s[0], -1))
        assertEquals(s.last(), adjacentBackgroundStop(s.last(), +1))
        val between = backgroundGradientColorAt(2.5f / 11f)
        assertEquals(s[3], adjacentBackgroundStop(between, +1))
        assertEquals(s[2], adjacentBackgroundStop(between, -1))
        assertEquals(s.first(), adjacentBackgroundStop(0xFF123456L, +1))
        assertEquals(s.last(), adjacentBackgroundStop(0xFF123456L, -1))
    }

    /** 159일차: 테이프 무늬색 바(낙서 9색)도 같은 계산을 쓴다. 기존 테이프 기본색 두 개는 바에 없어 보정하지 않는다. */
    @Test
    fun customStopsUseSameRules() {
        val ink = DOODLE_INK_GRADIENT_STOPS
        ink.forEachIndexed { i, stop ->
            val p = backgroundStopPosition(i, ink)
            assertEquals(stop, backgroundGradientColorAt(p, ink))
            assertEquals(p, backgroundGradientPositionFor(stop, ink)!!, 0f)
            assertEquals(p, snapBackgroundPosition(p + (if (i == ink.lastIndex) -6f else 6f) / 262f, 262f, 6f, ink), 1e-6f)
        }
        assertEquals(ink[1], adjacentBackgroundStop(ink[0], +1, ink))
        assertNull(backgroundGradientPositionFor(MaskingTapeStyle.CUSTOM.baseColorArgb))
        assertNull(backgroundGradientPositionFor(MaskingTapeStyle.CUSTOM.patternColorArgb, ink))
    }

    @Test
    fun historyLimitRedoClearAndCheckpointRestore() {
        val h = BackgroundEditHistory(limit = 3)
        fun st(i: Int) = BackgroundState(i.toLong(), "NONE", 1f)
        (1..5).forEach { h.record(st(it)) }
        assertEquals(3, h.undoSize)
        assertEquals(st(5), h.undo(st(6)))
        assertTrue(h.canRedo)
        val cp = h.checkpoint()
        h.record(st(9))
        assertFalse("새 기록은 다시하기를 비움", h.canRedo)
        h.restore(cp)
        assertTrue(h.canRedo)
        assertEquals(2, h.undoSize)
        assertTrue(h.dropTopIfEquals(st(4)))
        assertFalse(h.dropTopIfEquals(st(4)))
    }
}
