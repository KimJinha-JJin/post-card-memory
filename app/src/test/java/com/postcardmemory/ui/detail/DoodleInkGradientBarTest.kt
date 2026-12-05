package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 153일차 잉크 그라데이션 바: 9개 잉크톤 정지점(검·흰·빨·주·노·초·파·남·보), 위치↔색 계산,
 * 끄는 동안이 아니라 손을 뗄 때만 색을 확정하는 연결(구조)을 확인한다.
 */
class DoodleInkGradientBarTest {

    @Test
    fun stops_areNineInkTones_inStationeryOrder() {
        assertEquals(9, DOODLE_INK_GRADIENT_STOPS.size)
        assertEquals(0xFF252525L, DOODLE_INK_GRADIENT_STOPS.first())
        assertEquals(0xFFFFFFFFL, DOODLE_INK_GRADIENT_STOPS[1])
        assertEquals("빨강은 기존 잉크 빨강", 0xFFB33A32L, DOODLE_INK_GRADIENT_STOPS[2])
        assertEquals("남색은 기존 잉크 남색", 0xFF30415FL, DOODLE_INK_GRADIENT_STOPS[7])
    }

    @Test
    fun colorAt_hitsStopsExactly_andIsOpaque_andClamps() {
        DOODLE_INK_GRADIENT_STOPS.forEachIndexed { i, stop ->
            assertEquals(stop, doodleInkColorAt(i / 8f))
        }
        assertEquals(DOODLE_INK_GRADIENT_STOPS.first(), doodleInkColorAt(-1f))
        assertEquals(DOODLE_INK_GRADIENT_STOPS.last(), doodleInkColorAt(2f))
        assertEquals(DOODLE_INK_GRADIENT_STOPS.first(), doodleInkColorAt(Float.NaN))
        (0..100).forEach { assertEquals(0xFFL, doodleInkColorAt(it / 100f) shr 24) }
    }

    @Test
    fun colorAt_blendsBetweenNeighbours() {
        val mid = doodleInkColorAt(0.5f / 8f) // 검정과 흰색 사이 = 회색
        val r = mid shr 16 and 0xFF
        val g = mid shr 8 and 0xFF
        val b = mid and 0xFF
        assertTrue(r in 0x80L..0x98L && r == g && g == b)
    }

    @Test
    fun positionFor_roundTripsColorsOnTheBar() {
        listOf(0f, 0.125f, 0.3f, 0.5f, 0.77f, 1f).forEach { p ->
            val back = doodleInkPositionFor(doodleInkColorAt(p))
            assertEquals(doodleInkColorAt(p), doodleInkColorAt(back))
        }
        assertTrue("기본 검정은 맨 왼쪽", abs(doodleInkPositionFor(0xFF252525L)) < 0.01f)
    }

    @Test
    fun panel_commitsInkOnlyWhenReleased() {
        val panel = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt"
            )
        )
        assertTrue(panel.contains("DoodleInkGradientBar("))
        assertFalse("동그라미 견본 제거", panel.contains("sealInkColors"))
        val change = panel.substringAfter("onPositionChange = { p ->").substringBefore("}")
        assertFalse("끄는 동안은 확정하지 않음", change.contains("onColorSelected"))
        val commit = panel.substringAfter("onPositionCommitted = { p ->").substringBefore("}")
        assertTrue("손을 뗄 때 확정", commit.contains("onColorSelected(doodleInkColorAt(p))"))
        assertTrue("굵기 견본은 끄는 중 색을 따라감", panel.contains("selectedColorArgb = shownInkArgb"))
    }
}
