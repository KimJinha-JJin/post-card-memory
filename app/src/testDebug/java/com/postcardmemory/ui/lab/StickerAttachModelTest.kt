package com.postcardmemory.ui.lab

import com.postcardmemory.ui.detail.stickerpaper.StickerAttachBend
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSurface
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 166일차 스티커 부착 계산. 실제 손맛과 프레임은 확인하지 못한다. */
class StickerAttachModelTest {
    private val g = StickerAttachGeometry
    private val print by lazy {
        javaClass.getResourceAsStream("/sticker_peel_day165/print.png")!!.use(ImageIO::read)
            .let { it.getRGB(0, 0, it.width, it.height, null, 0, it.width) }
    }

    private fun folded(contact: Double, hover: Double = 0.0) =
        StickerPeelSurface(2, print).apply { fold(StickerAttachBend(contact, hover)) }

    private fun StickerPeelSurface.shadeSum() = shade.sumOf { (it.toInt() and 255).toLong() }

    // ---------------------------------------------------------------- 모양

    @Test
    fun attachedAreaOnlyGrowsAtEveryWidth() {
        for (v in -80..80) {
            val path = (0..200).map { g.root(it / 200.0, v.toDouble()) }
            assertTrue("v=$v", path.zipWithNext().all { (a, b) -> b > a })
            assertEquals(g.FROM, path.first(), 1e-9)
            assertEquals(g.TO, path.last(), 1e-9)
        }
    }

    @Test
    fun paperLeavesTheCardFlatAndAlwaysShowsThePrintedSide() {
        for (c in 0..100) {
            val tilt = g.tilt(g.root(c / 100.0, 0.0))
            assertEquals("접촉선에서 꺾이지 않는다", 0.0, g.turn(0.0, tilt), 0.0)
            for (s in 0..130) assertTrue(g.turn(s.toDouble(), tilt) in 0.0..g.TILT)
        }
    }

    @Test
    fun floatingShadowShrinksWithContactAndEndsAtZero() {
        val sums = (2..20).map { folded(it / 20.0).shadeSum() }
        // 막 닿은 직후에는 종이가 가장 높이 들려 있어 그림자 양이 거의 평평하다(2% 안). 그 뒤로는 줄기만 한다
        assertTrue("$sums", sums.take(3).all { it <= sums.first() * 1.02 })
        assertTrue("$sums", sums.drop(1).zipWithNext().all { (a, b) -> b <= a })
        assertTrue(sums.first() > 0)
        assertEquals(0L, sums.last())
        assertTrue("다 붙으면 들린 종이도 없다", folded(1.0).face.all { it == 0 })
    }

    @Test
    fun liftedPaperNeverCoversTheAttachedSide() {
        for (c in listOf(.12, .4, .7, .9)) {
            val surface = folded(c)
            for (row in 0 until 320) {
                val edge = ((g.root(c, row / 2.0 - 80) + 80) * 2).toInt()
                for (col in 0 until edge.coerceIn(0, 320)) assertEquals(0, surface.face[row * 320 + col])
            }
        }
    }

    @Test
    fun liftedPrintHasNoHoles() {
        for (c in listOf(.0, .12, .4, .7)) {
            val surface = folded(c)
            for (row in 0 until 320) {
                val source = (0 until 320).filter { print0(row, it) && it / 2.0 - 80 > g.root(c, row / 2.0 - 80) + 1 }
                if (source.isEmpty() || source.last() - source.first() + 1 != source.size) continue // 윤곽이 끊긴 줄
                val painted = (0 until 320).filter { surface.face[row * 320 + it] ushr 24 > 127 }
                if (painted.size > 2) assertTrue("c=$c row=$row", painted.last() - painted.first() + 1 == painted.size)
            }
        }
    }

    /** 기준 자료 print.png는 이미 떼는 방향으로 돌려 둔 인쇄면이다. */
    private fun print0(row: Int, col: Int) = print[row * 320 + col] ushr 24 > 127

    @Test
    fun foldSharedWithPeelLeavesNothingBehind() {
        val reused = StickerPeelSurface(2, print)
        for (c in listOf(0.0, .7, .3)) reused.fold(StickerAttachBend(c, 0.0))
        reused.fold(.5, 5.0)
        assertArrayEquals(StickerPeelSurface(2, print).apply { fold(.5, 5.0) }.face, reused.face)
        reused.fold(StickerAttachBend(.4, 0.0))
        assertArrayEquals(folded(.4).face, reused.face)
        assertArrayEquals(folded(.4).shade, reused.shade)
    }

    // ---------------------------------------------------------------- 조작

    private fun StickerAttachSession.sweep(d: Double, id: Long = 1) =
        drag(id, -20 + d * StickerPeelGeometry.COS, -35 + d * StickerPeelGeometry.SIN)

    private fun StickerAttachSession.settle() {
        var frames = 0
        while (advance(16.0)) check(++frames < 500)
    }

    private fun pressed() = StickerAttachSession().apply { assertTrue(press(1, -20.0, -35.0, true)) }

    private fun swept(d: Double) = .12 + d / g.TRAVEL

    @Test
    fun nothingSticksBeforeThePaperTouches() {
        val s = pressed()
        s.sweep(60.0)
        var landedAt = 0
        while (s.hover > 0) {
            assertEquals(0.0, s.contact, 0.0)
            s.advance(16.0)
            landedAt++
        }
        assertTrue(landedAt > 3)
        s.settle()
        assertEquals(swept(60.0), s.contact, 1e-9)
    }

    @Test
    fun contactNeverGoesBackWhateverTheHandDoes() {
        val s = pressed()
        var most = 0.0
        for (d in listOf(10.0, 60.0, 5.0, -50.0, 40.0, 70.0, 0.0)) {
            s.sweep(d)
            repeat(12) {
                s.advance(16.0)
                assertTrue(s.contact >= most)
                most = s.contact
            }
        }
        s.lift(1)
        s.settle()
        assertEquals(swept(70.0), s.contact, 1e-9)
        assertFalse(s.complete)
    }

    @Test
    fun partialAttachStaysAndResumesFromAnyGrip() {
        val s = pressed()
        s.sweep(40.0); s.settle(); s.lift(1); s.settle()
        val stuck = s.contact
        assertEquals(0.0, s.hover, 0.0)
        assertTrue(s.press(2, 10.0, 10.0, true))
        s.settle()
        assertEquals("다시 누르기만 해서는 변하지 않는다", stuck, s.contact, 0.0)
        s.drag(2, 10 + 20 * StickerPeelGeometry.COS, 10 + 20 * StickerPeelGeometry.SIN)
        s.settle()
        assertEquals(stuck + 20 / g.TRAVEL, s.contact, 1e-9)
    }

    @Test
    fun sweepingPastTheEndCompletesOnceEvenAfterQuickLift() {
        val s = pressed()
        s.sweep(400.0); s.lift(1)
        var frames = 0
        var biggest = 0.0
        while (true) {
            val before = s.contact
            val more = s.advance(16.0)
            biggest = maxOf(biggest, s.contact - before)
            frames++
            if (!more) break
        }
        assertTrue(s.complete)
        assertEquals(1, s.completions)
        assertTrue("한 프레임에 확 붙지 않는다 $biggest", biggest < .05)
        assertTrue("휙 쓸어도 종이가 내려오는 과정이 보인다 $frames", frames in 25..70)
        assertFalse(s.press(2, 0.0, 0.0, true))
        s.cancel()
        repeat(5) { s.advance(16.0) }
        assertEquals(1, s.completions)
    }

    @Test
    fun letGoBeforeTouchingFloatsBackAndCanBePressedAgainAtOnce() {
        val s = pressed()
        s.advance(16.0)
        s.lift(1)
        s.settle()
        assertEquals(1.0, s.hover, 0.0)
        assertEquals(0.0, s.contact, 0.0)
        // 막 닿은 순간 취소하고 바로 다시 눌러도 멈춰 있지 않는다
        s.press(1, -20.0, -35.0, true)
        while (s.hover > 0) s.advance(16.0)
        s.reset()
        s.press(2, -20.0, -35.0, true)
        assertTrue(s.moving)
        s.settle()
        assertEquals(.12, s.contact, 1e-9)
    }

    @Test
    fun cancelStopsWhereThePaperAlreadyIs() {
        val s = pressed()
        s.sweep(400.0)
        repeat(20) { s.advance(16.0) }
        s.cancel()
        val stuck = s.contact
        assertTrue(stuck > 0 && stuck < 1)
        assertFalse(s.moving)
        assertEquals(stuck, s.contact, 0.0)
    }

    @Test
    fun otherFingersAndBlankCardAreIgnored() {
        val s = StickerAttachSession()
        assertFalse(s.press(1, -20.0, -35.0, onSticker = false))
        assertTrue(s.press(1, -20.0, -35.0, true))
        assertFalse(s.press(2, 0.0, 0.0, true))
        s.sweep(100.0, id = 2)
        s.lift(2)
        s.settle()
        assertTrue(s.held)
        assertEquals(.12, s.contact, 1e-9)
    }

    @Test
    fun resetAlwaysGivesTheSameFreshState() {
        val s = StickerAttachSession()
        repeat(50) { n ->
            s.press(1, -20.0, -35.0, true)
            s.sweep(if (n % 2 == 0) 400.0 else 40.0)
            repeat(n) { s.advance(16.0) }
            s.reset()
            assertEquals(1.0, s.hover, 0.0)
            assertEquals(0.0, s.contact, 0.0)
            assertFalse(s.held || s.complete || s.moving)
            s.sweep(80.0) // 초기화 뒤 남은 손가락 움직임
            s.lift(1)
            assertFalse(s.moving)
        }
    }

    @Test
    fun reducedMotionFollowsTheFingerDirectly() {
        val s = pressed()
        s.sweep(60.0)
        s.advance(16.0, reducedMotion = true)
        assertEquals(0.0, s.hover, 0.0)
        assertEquals(swept(60.0), s.contact, 1e-9)
    }
}
