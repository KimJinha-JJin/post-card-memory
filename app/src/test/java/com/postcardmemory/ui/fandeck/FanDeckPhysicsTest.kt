package com.postcardmemory.ui.fandeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 팬덱 움직임·누름 판정(확정 수치: 75°, 28ms, ζ 0.72, 0.75배, 고정 회전축). */
class FanDeckPhysicsTest {

    private val strips = buildFanDeckStrips(emptyList())
    private fun layout(length: Float = 360f) = FanDeckLayout(
        stripWidth = 45f,
        stripLength = length,
        count = strips.size,
        closedScaleX = 15f / 45f,
        closedScaleY = 40f / length
    )

    private fun settle(m: FanDeckMotion, maxMs: Int = 8000): Int {
        var t = 0
        while (t < maxMs) {
            val moving = m.step(16f)
            t += 16
            if (!moving && m.isSettled()) return t
        }
        error("정착하지 않음")
    }

    @Test
    fun confirmedNumbersAreKept() {
        assertEquals(75f, FAN_DECK_SPREAD_DEG)
        assertEquals(28f, FAN_DECK_STAGGER_MS)
        assertEquals(0.72f, FAN_DECK_DAMPING)
        assertEquals(0.75f, FAN_DECK_ROLL_RATIO)
        assertEquals(7, FAN_DECK_SLOTS)
    }

    @Test
    fun openStartsFromBottomStripAndKeepsStackOrder() {
        val m = FanDeckMotion(layout())
        m.toggle(true, focusStrip = 0)
        m.step(16f)
        val first = m.angles.copyOf()
        // 28ms 간격이라 16ms 뒤에는 맨 아래 장만 움직이기 시작했다.
        assertNotEquals(layout().closedAngle(0), first[0])
        assertEquals(layout().closedAngle(strips.lastIndex), first[strips.lastIndex], 1e-4f)
        settle(m)
        assertTrue(m.isOpen)
        assertEquals(1f, m.sizeProgress, 1e-6f)
        // 정착하면 장 각도가 아래 장부터 순서대로(겹친 순서 유지).
        for (i in 1 until m.layout.count) assertTrue(m.angles[i] >= m.angles[i - 1])
    }

    @Test
    fun openCentersStripWithCurrentColor() {
        val l = layout()
        val m = FanDeckMotion(l)
        m.toggle(true, focusStrip = 20)
        settle(m)
        val mid = (l.lo + l.hi) / 2
        assertTrue("장 20 각도 ${m.angles[20]}", abs(m.angles[20] - mid) < l.delta + 0.5f || m.phi == l.phiMax || m.phi == 0f)
    }

    @Test
    fun closeFoldsInReverseAndReturnsToIconSize() {
        val m = FanDeckMotion(layout())
        m.toggle(true, 0)
        settle(m)
        val openAngles = m.angles.copyOf()
        m.toggle(false)
        m.step(16f)
        val last = strips.lastIndex
        // 접을 때는 맨 위 장부터 출발하고, 맨 아래 장은 아직 그대로다.
        assertNotEquals(openAngles[last], m.angles[last])
        assertEquals(openAngles[0], m.angles[0], 1e-4f)
        assertEquals(1f, m.sizeProgress, 1e-3f) // 다 포개지기 전엔 줄어들지 않는다
        settle(m)
        assertFalse(m.isOpen)
        assertEquals(0f, m.sizeProgress, 1e-6f)
        for (i in 0 until m.layout.count) assertEquals(m.layout.closedAngle(i), m.angles[i], 1e-3f)
    }

    @Test
    fun reopenDuringCloseAndRepeatedTogglesAreSafe() {
        val m = FanDeckMotion(layout())
        m.toggle(true, 0)
        repeat(5) { m.step(16f) }
        m.toggle(false)
        repeat(3) { m.step(16f) }
        m.toggle(true)
        m.toggle(true) // 반복 누름은 무시
        settle(m)
        assertTrue(m.isOpen)
        assertEquals(1f, m.sizeProgress, 1e-6f)
    }

    @Test
    fun reducedMotionSnapsWithoutAnimation() {
        val m = FanDeckMotion(layout())
        m.reduceMotion = true
        m.toggle(true, 0)
        assertEquals(1f, m.sizeProgress)
        for (i in 0 until m.layout.count) assertEquals(m.target(i), m.angles[i], 1e-5f)
        m.beginDrag(3)
        m.dragBy(-30f)
        m.endDrag(1f)
        assertEquals(0f, m.phiVelocity)
    }

    @Test
    fun dragRollsBothWaysWithHeavyRatioAndEndResistance() {
        val l = layout()
        assertTrue("굴려야 다 보인다", l.phiMax > 0f)
        val m = FanDeckMotion(l)
        m.toggle(true, 0)
        settle(m)
        m.beginDrag(5)
        m.dragBy(-40f) // 시계 반대 → 뒤쪽 장이 나온다
        assertEquals(30f, m.phi, 1e-3f)
        m.dragBy(20f)
        assertEquals(15f, m.phi, 1e-3f)
        m.dragBy(100f) // 처음 너머: 고무줄 저항
        assertTrue(m.phi < 0f && m.phi > -60f * 0.75f)
        m.endDrag(0f)
        settle(m)
        assertEquals(0f, m.phi, 0.02f)
    }

    @Test
    fun inertiaDecaysAndStaysInRange() {
        val l = layout()
        val m = FanDeckMotion(l)
        m.toggle(true, 0)
        settle(m)
        m.beginDrag(0)
        m.endDrag(2f) // 아주 세게 튕겨도
        settle(m, 20000)
        assertTrue(m.phi in 0f..l.phiMax)
        assertEquals(0f, m.phiVelocity)
    }

    @Test
    fun angleWrapHasNoJumpAtBoundary() {
        // 손가락이 회전축 바로 아래를 지나가도(±180° 경계) 작은 변화로 이어진다.
        val d = wrapAngleDelta(fingerAngleDeg(-0.1f, 1f) - fingerAngleDeg(0.1f, 1f))
        assertTrue(abs(d) < 15f)
        assertEquals(2f, wrapAngleDelta(-179f - 179f), 1e-4f)
        assertEquals(-2f, wrapAngleDelta(179f - -179f), 1e-4f)
        assertEquals(0f, fingerAngleDeg(0f, -1f), 1e-4f)
        assertEquals(90f, fingerAngleDeg(1f, 0f), 1e-4f)
    }

    @Test
    fun hitTestPicksTopStripAndNeverAnOccludedChip() {
        val l = layout()
        val m = FanDeckMotion(l)
        m.toggle(true, 0)
        settle(m)
        // 맨 위에 보이는 장의 칸 가운데를 누르면 그 장 그 칸.
        for (i in 0 until m.layout.count) for (slot in 0 until FAN_DECK_SLOTS) {
            val vis = fanDeckSlotVisibility(m, i, slot)
            val (dx, dy) = fromStripLocal(0f, l.slotTop(slot) + l.chipHeight / 2, m.angles[i], 1f, 1f)
            val hit = fanDeckHitAt(m, strips, dx, dy, editMode = false)
            if (topStripAt(m, dx, dy) == i) {
                if (hit is FanDeckHit.Swatch) assertEquals(i, hit.strip)
            } else {
                // 가운데가 가려진 칸은 그 장으로 잡히지 않는다.
                if (hit is FanDeckHit.Swatch) assertNotEquals(i, hit.strip)
                assertTrue(vis < 1f)
            }
        }
        // 견본집 밖은 아무것도 아님(빈 곳 = 접기).
        assertNull(fanDeckHitAt(m, strips, -500f, 200f, false))
    }

    @Test
    fun coverHasInitialFreeAndCurrentSlots() {
        val l = layout()
        val m = FanDeckMotion(l)
        m.toggle(true, strips.lastIndex)
        settle(m)
        val cover = strips.lastIndex
        fun at(slot: Int): FanDeckHit? {
            val (dx, dy) = fromStripLocal(0f, l.slotTop(slot) + l.chipHeight / 2, m.angles[cover], 1f, 1f)
            return fanDeckHitAt(m, strips, dx, dy, false)
        }
        assertEquals(FanDeckHit.Free, at(FanDeckCoverSlots.FREE))
        assertEquals(FanDeckHit.Initial, at(FanDeckCoverSlots.INITIAL))
        assertEquals(FanDeckHit.Current, at(FanDeckCoverSlots.CURRENT_FIRST))
    }

    @Test
    fun addSlotAndEditModeOnMyStrip() {
        val mine = listOf(0xFF102030L)
        val deck = buildFanDeckStrips(mine)
        val l = FanDeckLayout(45f, 360f, deck.size, 1f / 3f, 40f / 360f)
        val m = FanDeckMotion(l)
        val mineIndex = deck.indexOfFirst { it.kind == FanDeckStripKind.MINE }
        m.toggle(true, mineIndex)
        settle(m)
        fun at(slot: Int, edit: Boolean): FanDeckHit? {
            val (dx, dy) = fromStripLocal(0f, l.slotTop(slot) + l.chipHeight / 2, m.angles[mineIndex], 1f, 1f)
            return fanDeckHitAt(m, deck, dx, dy, edit)
        }
        assertEquals(FanDeckHit.Swatch(mineIndex, 0, 0xFF102030L, mine = true), at(0, false))
        assertEquals(FanDeckHit.Add, at(1, false))
        // 빼기 모드에서는 담기 칸이 눌리지 않는다.
        assertTrue(at(1, true) is FanDeckHit.Paper)
    }

    @Test
    fun layoutChangeKeepsStateInRange() {
        val m = FanDeckMotion(layout())
        m.toggle(true, 30)
        settle(m)
        val bigger = FanDeckLayout(45f, 360f, strips.size + 1, 1f / 3f, 40f / 360f)
        m.updateLayout(bigger)
        assertEquals(strips.size + 1, m.angles.size)
        assertTrue(m.phi in 0f..bigger.phiMax)
        settle(m)
    }
}
