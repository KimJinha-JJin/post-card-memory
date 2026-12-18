package com.postcardmemory.ui.lab

import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSurface
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 165일차 스티커 박리 계산. 기준 자료(resources/sticker_peel_day165)는 승인된 목업 motion.js를
 * Chrome에서 실행해 뽑은 값이다. 실제 터치 감각과 프레임은 확인하지 못한다.
 */
class StickerPeelModelTest {
    private val g = StickerPeelGeometry

    private fun image(name: String): BufferedImage =
        javaClass.getResourceAsStream("/sticker_peel_day165/$name.png")!!.use(ImageIO::read)

    private fun BufferedImage.argb() = getRGB(0, 0, width, height, null, 0, width)

    private val print by lazy { image("print").argb() }

    private fun round(v: Double) = floor(v + .5).toInt()

    // ---------------------------------------------------------------- 곡면

    @Test
    fun profileMatchesMockupNumbers() {
        val rows = javaClass.getResourceAsStream("/sticker_peel_day165/profile.tsv")!!.bufferedReader().readLines()
            .filter { it.isNotBlank() }.map { l -> l.split('\t').map { it.toDouble() } }
        assertTrue(rows.size > 100)
        var landed = 0
        for ((p, lean, across, col, root, x, z, turn) in rows) {
            val r = g.boundary(p, across, lean)
            assertEquals(root, r, 1e-4)
            assertEquals(turn, g.turn(col / 2 - 80 - r, g.radius(across, lean)), 1e-4)
            // 그 자리에 점 하나만 찍힌 인쇄면을 말아서, 목업이 계산한 자리에 놓이는지 본다
            val row = ((across + 80) * 2).toInt()
            val one = IntArray(320 * 320).also { it[row * 320 + col.toInt()] = 0xFF808080.toInt() }
            val surface = StickerPeelSurface(2, one).apply { fold(p, lean) }
            val a = round((x + 80) * 2)
            val b = round((x + cos(turn) / 2 + 80) * 2)
            val expected = (max(0, min(a, b)) until min(320, max(a, b))).toList()
            val actual = (0 until 320).filter { surface.face[row * 320 + it] != 0 }
            assertEquals("p=$p lean=$lean across=$across col=$col", expected, actual)
            landed += actual.size
            if (z <= .04) assertTrue(surface.shade.all { it.toInt() == 0 })
        }
        assertTrue("대조한 화소 $landed", landed > 40)
    }

    private operator fun List<Double>.component6() = this[5]
    private operator fun List<Double>.component7() = this[6]
    private operator fun List<Double>.component8() = this[7]

    private fun assertFaceMatches(progress: Double, lean: Double, name: String) {
        val expected = image(name).argb()
        val surface = StickerPeelSurface(2, print).apply { fold(progress, lean) }
        var painted = 0
        for (i in expected.indices) {
            val e = expected[i]
            val a = surface.face[i]
            assertEquals("알파 @$i", e ushr 24, a ushr 24)
            if (e ushr 24 < 250) continue // 반투명 테두리는 브라우저가 색을 곱했다 되돌려 오차가 크다
            painted++
            for (shift in intArrayOf(0, 8, 16)) {
                assertTrue("색 @$i", abs((e shr shift and 255) - (a shr shift and 255)) <= 2)
            }
        }
        assertTrue(painted > 1000)
    }

    @Test
    fun halfPeeledFaceMatchesMockupPixels() = assertFaceMatches(.5, 5.0, "face_0.5_5")

    @Test
    fun detachedFaceMatchesMockupPixels() = assertFaceMatches(1.0, 0.0, "face_1_0")

    @Test
    fun shadeIsTheMockupShadowBlurred() {
        val raw = image("shade_0.5_5").argb()
        val surface = StickerPeelSurface(2, print).apply { fold(.5, 5.0) }
        val blurred = surface.shade.sumOf { (it.toInt() and 255).toLong() }
        val source = raw.sumOf { (it ushr 24).toLong() }
        assertEquals("흐려도 전체 양은 같다", 1.0, blurred.toDouble() / source, .03)
        // 무게 중심도 같은 자리
        fun center(value: (Int) -> Int, size: Int): Pair<Double, Double> {
            var sum = 0.0; var sx = 0.0; var sy = 0.0
            for (i in 0 until size * size) { val v = value(i); sum += v; sx += v * (i % size); sy += v * (i / size) }
            return sx / sum to sy / sum
        }
        val a = center({ raw[it] ushr 24 }, 320)
        val b = center({ surface.shade[it].toInt() and 255 }, StickerPeelSurface.SHADE_SIZE)
        assertEquals(a.first, b.first - StickerPeelSurface.SHADE_PAD, .2)
        assertEquals(a.second, b.second - StickerPeelSurface.SHADE_PAD, .2)
    }

    @Test
    fun boundaryRunsFromEdgeToBeyondTheSticker() {
        for (v in -80..80) {
            assertEquals(58.0, g.boundary(0.0, v.toDouble(), 0.0), 1e-9)
            assertEquals(-63.0, g.boundary(1.0, v.toDouble(), 5.0), 1e-9)
        }
        // 떼는 만큼 고정 영역이 줄기만 하고, 되돌리면 같은 자리로 돌아온다
        for (lean in listOf(-5.0, 0.0, 5.0)) for (v in -60..60 step 10) {
            val path = (0..100).map { g.boundary(it / 100.0, v.toDouble(), lean) }
            assertTrue(path.zipWithNext().all { (a, b) -> b < a })
        }
    }

    @Test
    fun nothingLiftedIsPaintedOnTheFixedSide() {
        val surface = StickerPeelSurface(2, print)
        // 이 구간에서는 말린 종이가 박리선을 넘어 되돌아오지 않는다 — 고정 영역은 원래 인쇄면 그대로다
        for (p in listOf(.055, .1, .2)) {
            surface.fold(p, 0.0)
            for (row in 0 until 320) {
                val edge = floor((g.boundary(p, row / 2.0 - 80, 0.0) + 80) * 2).toInt()
                for (col in 0 until min(320, edge)) assertEquals(0, surface.face[row * 320 + col])
            }
        }
    }

    @Test
    fun foldLeavesNothingFromThePreviousFrame() {
        val reused = StickerPeelSurface(2, print)
        for (p in listOf(1.0, .7, .3, .9)) reused.fold(p, 5.0)
        reused.fold(.4, -2.0)
        val fresh = StickerPeelSurface(2, print).apply { fold(.4, -2.0) }
        assertArrayEquals(fresh.face, reused.face)
        assertArrayEquals(fresh.shade, reused.shade)
    }

    @Test
    fun cutOutlineDecidesWhatCanBeTouched() {
        val surface = StickerPeelSurface(2, print)
        assertTrue(surface.contains(0.0, 0.0))
        assertTrue(surface.contains(25.0, 35.0)) // 붉은 끝
        assertFalse(surface.contains(45.0, 45.0)) // 반칼 밖 여백
        assertFalse(surface.contains(-75.0, -75.0))
        assertFalse(surface.contains(500.0, 0.0))
    }

    // ---------------------------------------------------------------- 조작

    private val gx = 25.0
    private val gy = 35.0

    /** 떼는 방향(왼쪽 위)으로 [d]만큼 당긴 자리. */
    private fun StickerPeelSession.pull(d: Double, side: Double = 0.0, id: Long = 1) =
        drag(id, gx - d * g.COS - side * g.SIN, gy - d * g.SIN + side * g.COS)

    private fun StickerPeelSession.settle(): Int {
        var frames = 0
        while (advance(16.0)) check(++frames < 500)
        return frames
    }

    private fun grabbed() = StickerPeelSession().apply { assertTrue(press(1, gx, gy, true)) }

    @Test
    fun onlyTheRedTipOnTheStickerCanBeGrabbed() {
        val s = StickerPeelSession()
        assertFalse(s.press(1, gx, gy, onSticker = false))
        assertFalse("잎 쪽", s.press(1, 0.0, -40.0, true))
        assertFalse(s.held)
        assertEquals(0.0, s.target, 0.0)
        assertTrue(s.press(1, gx, gy, true))
        assertEquals(.055, s.target, 0.0)
    }

    @Test
    fun peelFollowsTheHandBothWaysAndRestsWhenItStops() {
        val s = grabbed()
        s.pull(59.0)
        s.settle()
        assertEquals(.555, s.progress, 1e-9)
        assertFalse("멈추면 안정", s.moving)
        assertFalse(s.advance(16.0))
        assertEquals(.555, s.progress, 1e-9)
        s.pull(20.0)
        s.settle()
        assertEquals(.055 + 20 / 118.0, s.progress, 1e-9)
        s.pull(-40.0)
        s.settle()
        assertEquals("밀어 넣어도 0 아래로 가지 않는다", 0.0, s.progress, 0.0)
        assertTrue(s.held)
    }

    @Test
    fun sidewaysPullLeansWithinLimit() {
        val s = grabbed()
        s.pull(40.0, side = 10.0)
        s.settle()
        assertEquals(1.9, s.lean, 1e-9)
        s.pull(40.0, side = -300.0)
        s.settle()
        assertEquals(-5.0, s.lean, 0.0)
    }

    @Test
    fun releaseBeforeTheEndReturnsToStart() {
        val s = grabbed()
        s.pull(111.0) // 0.996 — 끝 직전
        s.settle()
        assertTrue(s.progress < 1)
        s.lift(1)
        assertFalse("돌아가는 중에는 다시 잡히지 않는다", s.press(2, gx, gy, true))
        s.settle()
        assertEquals(0.0, s.progress, 0.0)
        assertEquals(0.0, s.lean, 0.0)
        assertEquals(0, s.completions)
        assertTrue(s.press(2, gx, gy, true))
    }

    @Test
    fun fullPeelCompletesExactlyOnce() {
        val s = grabbed()
        s.pull(400.0) // 화면 밖까지
        s.settle()
        assertTrue(s.complete)
        s.pull(0.0)
        s.lift(1)
        repeat(20) { s.advance(16.0) }
        assertFalse(s.press(2, gx, gy, true))
        s.cancel()
        assertEquals(1.0, s.progress, 0.0)
        assertEquals(1, s.completions)
    }

    @Test
    fun quickFlickPastTheEndStillCompletesAfterLift() {
        val s = grabbed()
        s.pull(200.0)
        s.lift(1)
        s.settle()
        assertTrue(s.complete)
        assertEquals(1, s.completions)
    }

    @Test
    fun cancelReturnsUnlessAlreadyDetached() {
        val midway = grabbed().apply { pull(70.0); settle(); cancel(); settle() }
        assertEquals(0.0, midway.progress, 0.0)
        assertFalse(midway.held)
        // 끝을 지났어도 아직 떨어지기 전이면 취소가 이긴다
        val almost = grabbed().apply { pull(200.0); advance(16.0); cancel(); settle() }
        assertEquals(0.0, almost.progress, 0.0)
        assertEquals(0, almost.completions)
        // 다 떼고 손이 아직 닿아 있을 때의 취소는 뗀 스티커를 되붙이지 않는다
        val done = grabbed().apply { pull(200.0); settle(); cancel(); settle() }
        assertTrue(done.complete)
        assertEquals(1.0, done.progress, 0.0)
    }

    @Test
    fun otherFingersAreIgnored() {
        val s = grabbed()
        s.pull(50.0)
        assertFalse(s.press(2, gx, gy, true))
        s.pull(118.0, id = 2)
        s.lift(2)
        s.settle()
        assertTrue(s.held)
        assertEquals(.055 + 50 / 118.0, s.progress, 1e-9)
    }

    @Test
    fun resetAlwaysGivesTheSameFreshState() {
        val s = StickerPeelSession()
        repeat(50) { n ->
            s.press(1, gx, gy, true)
            s.pull(if (n % 2 == 0) 200.0 else 40.0, side = 20.0)
            repeat(n % 7) { s.advance(16.0) }
            s.reset()
            assertEquals(0.0, s.progress, 0.0)
            assertEquals(0.0, s.lean, 0.0)
            assertFalse(s.held || s.complete || s.moving)
            s.pull(80.0) // 초기화 뒤 남은 손가락 움직임
            s.lift(1)
            assertFalse(s.moving)
        }
    }

    @Test
    fun settlingDoesNotDependOnFrameRate() {
        val slow = grabbed().apply { pull(70.0) }
        val fast = grabbed().apply { pull(70.0) }
        repeat(3) { slow.advance(16.0) }
        repeat(6) { fast.advance(8.0) }
        assertEquals(slow.progress, fast.progress, 1e-9)
        val still = grabbed().apply { pull(70.0); advance(16.0, reducedMotion = true) }
        assertEquals(still.target, still.progress, 0.0)
    }
}
