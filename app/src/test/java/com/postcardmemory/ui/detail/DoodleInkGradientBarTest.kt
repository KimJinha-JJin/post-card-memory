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

    // 160일차: 낙서 잉크 선택은 잉크 바 대신 공통 색 견본집(팬덱)이다. 바 계산 함수(위 테스트)는 남아 있지만
    // 패널은 견본집 하나로 고르고, 견본을 누를 때 한 번만 기존 경로(onColorSelected)로 확정한다.
    @Test
    fun panel_picksInkFromFanDeckAndCommitsOnce() {
        val panel = readStructureTestSource(
            listOf(
                "src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt",
                "app/src/main/java/com/postcardmemory/ui/detail/DoodleDetailScreen.kt"
            )
        )
        assertFalse("잉크 바는 패널에서 빠짐", panel.contains("DoodleInkGradientBar("))
        assertFalse("동그라미 견본 제거", panel.contains("sealInkColors"))
        val deck = panel.substringAfter("ColorFanDeckButton(").substringBefore("\n            )")
        assertTrue("고른 색은 기존 확정 경로로", deck.contains("onColorSelected = onColorSelected"))
        assertTrue("연필(흑연 고정)일 때는 잠김", deck.contains("colorSelectionEnabled"))
        assertTrue("굵기 견본은 지금 잉크를 따라감", panel.contains("selectedColorArgb = shownInkArgb"))
    }
}
