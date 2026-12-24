package com.postcardmemory.ui.detail

import com.postcardmemory.testsupport.readStructureTestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 낙서 9개 잉크톤(검·흰·빨·주·노·초·파·남·보)의 값·순서와, 견본집에서 고른 색을 한 번만
 * 확정하는 연결(구조)을 확인한다. 옛 잉크 바의 위치↔색 계산은 바와 함께 171일차에 지웠다.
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

    // 160일차: 낙서 잉크 선택은 잉크 바 대신 공통 색 견본집(팬덱)이다.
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
