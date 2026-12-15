package com.postcardmemory.ui.detail.inkpad

import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 163일차 확정 B안: 크기·누르는 칸·잘림·들어 올린 뒤 옮기는 경로·그림자 방향. */
class MiniStampBenchLayoutTest {
    private val pad = MINI_BENCH_PAD_POS
    private val widths = listOf(232f, 280f, 312f, 480f)

    @Test
    fun confirmedSizeAt312dpAndNothingIsCutWhileMoving() {
        assertEquals(2.14f, fitMiniBenchStage(312f, 1f).pxPerMm, 0.01f)
        for (density in listOf(1f, 2.8125f)) for (w in widths) {
            val stage = fitMiniBenchStage(w * density, density)
            val b = miniBenchBounds(stage)
            assertTrue("$w: $b", b.left >= 0f && b.top >= 0f && b.right <= stage.width && b.bottom <= stage.height)
            for (p in MINI_BENCH_POSITIONS) for (k in 0..40) {
                val m = stampImageBounds(stage, inkpadTravelPos(p, pad, k / 40f))
                assertTrue("옮기는 동안 옆·아래로 넘지 않음 $w: $m", m.left >= 0f && m.right <= stage.width && m.bottom <= stage.height)
                assertTrue("위로는 그리기 여유 안에서만 $w: $m", m.top >= -BENCH_LIFT_OVERFLOW_DP * density)
            }
            assertEquals("가운데 정렬", stage.width / 2f, b.center.x, 0.5f)
            assertEquals(stage.height / 2f, b.center.y, 0.5f)
        }
    }

    @Test
    fun touchCellsNeverOverlapAndStayLargeEnough() {
        for (density in listOf(1f, 2.8125f)) for (w in widths) {
            val stage = fitMiniBenchStage(w * density, density)
            val cells = List(4) { miniStampTouchRect(stage, it) }
            cells.zipWithNext { a, b -> assertEquals("이웃 칸은 맞닿기만 한다", a.right, b.left) }
            cells.forEachIndexed { i, c ->
                assertTrue("$w 칸 $c", c.width >= 48 * density && c.height >= 48 * density)
                assertTrue(c.left >= 0 && c.right <= stage.width)
                val p = MINI_BENCH_POSITIONS[i]
                val label = stage.project(p[0], InkpadGeo.F_HEIGHT_MM, p[1])
                assertTrue("문양이 자기 칸 안에 있다", label.x.toInt() in c.left until c.right && label.y.toInt() in c.top until c.bottom)
            }
        }
    }

    @Test
    fun stampRisesStraightUpBeforeMovingAndNeverCutsThroughNeighbours() {
        for ((i, p) in MINI_BENCH_POSITIONS.withIndex()) {
            assertArrayEquals(floatArrayOf(p[0], 0f, p[1]), inkpadTravelPos(p, pad, 0f), 0.001f)
            assertArrayEquals("누르기 시작 자리와 이어진다", inkpadPressPos(pad, PressTimeline(PressMotion.CONFIRMED).poseAt(0f)), inkpadTravelPos(p, pad, 1f), 0.001f)
            var previous = 0f
            for (k in 0..1000) {
                val w = inkpadTravelPos(p, pad, k / 1000f)
                assertTrue("내려갔다 올라가지 않는다", w[1] >= previous - 0.02f)
                previous = w[1]
                if (abs(w[0] - p[0]) > 0.5f || abs(w[2] - p[1]) > 0.5f) assertTrue("먼저 들어 올린다: $w", w[1] > TRAVEL_LIFT_MM * 0.85f)
                MINI_BENCH_POSITIONS.forEachIndexed { j, o ->
                    val inside = abs(w[0] - o[0]) < 24.9f && abs(w[2] - o[1]) < 24.9f && w[1] < InkpadGeo.F_HEIGHT_MM
                    assertTrue("$i 번이 $j 번을 뚫고 지나감 (${k / 10f}%)", j == i || !inside)
                }
            }
        }
    }

    @Test
    fun heldStampKeepsBenchSizeAndGrowsOnlyWhenTheMarkIsWider() {
        val density = 2.8125f
        val default = com.postcardmemory.ui.detail.heldMiniStampPxPerMm(90f * 0.55f * density, density)
        assertEquals("기본 크기는 작업대와 같다", MAX_DP_PER_MM * density, default, 0.001f)
        val large = com.postcardmemory.ui.detail.heldMiniStampPxPerMm(90f * 2f * density, density)
        assertEquals("도장 면이 문양과 같은 폭", 180f * density, large * 25f, 0.01f)
    }

    @Test
    fun shadowsFollowTheBakedLightAndFadeInOnlyWhereTheyFall() {
        val stage = fitMiniBenchStage(312f, 1f)
        val p = MINI_BENCH_POSITIONS[0]
        val onFloor = shadowOnLevel(stage, floatArrayOf(p[0], 0f, p[1]), 0f)
        val foot = stage.project(p[0], 0f, p[1])
        assertTrue("빛이 왼쪽에서 오니 그림자는 오른쪽으로 길다", onFloor.maxOf { it.x } - foot.x > foot.x - onFloor.minOf { it.x } + 10f)
        // 옆 도장 앞면: 빛 쪽(왼쪽) 도장만 오른쪽 도장에 그림자를 드리운다
        val right = MINI_BENCH_POSITIONS[1]
        assertTrue(shadowOnFront(stage, floatArrayOf(p[0], 0f, p[1]), right[1] + InkpadGeo.F_HALF_MM).size >= 3)
        // 인주 속으로 다 들어간 부분은 인주 위에 그림자를 만들지 않는다
        assertTrue(shadowOnLevel(stage, floatArrayOf(0f, -30f, 0f), 0f).isEmpty())
    }
}
