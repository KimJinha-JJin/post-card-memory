package com.postcardmemory.utils

import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 152일차 연필·색연필 종이 결 타일 생성기(순수 계산 부분). Android 비트맵 없이 검증한다.
 * 실제 Canvas 픽셀 결과는 DoodleGrainRenderTest가 본다.
 */
class DoodleGrainTextureTest {

    private val n = DoodleGrainTexture.TILE_SIZE

    private fun ByteArray.at(x: Int, y: Int): Int = this[y * n + x].toInt() and 0xFF

    @Test
    fun generateAlpha_isDeterministicAndTileSized() {
        DoodleGrainTexture.Kind.entries.forEach { kind ->
            val a = DoodleGrainTexture.generateAlpha(kind)
            val b = DoodleGrainTexture.generateAlpha(kind)
            assertEquals(n * n, a.size)
            assertArrayEquals("$kind 같은 입력 → 같은 바이트", a, b)
        }
    }

    @Test
    fun tile_wrapsSeamlesslyAtEveryEdge() {
        // 타일 경계(마지막 열 → 첫 열)의 변화가 내부 이웃 칸의 평소 변화와 같은 수준이어야
        // 반복 경계가 선처럼 드러나지 않는다.
        DoodleGrainTexture.Kind.entries.forEach { kind ->
            val t = DoodleGrainTexture.generateAlpha(kind)
            var interiorX = 0.0
            var seamX = 0.0
            var interiorY = 0.0
            var seamY = 0.0
            for (i in 0 until n) {
                interiorX += abs(t.at(n / 2, i) - t.at(n / 2 - 1, i))
                seamX += abs(t.at(0, i) - t.at(n - 1, i))
                interiorY += abs(t.at(i, n / 2) - t.at(i, n / 2 - 1))
                seamY += abs(t.at(i, 0) - t.at(i, n - 1))
            }
            assertTrue("$kind 가로 경계 $seamX / 내부 $interiorX", seamX <= interiorX * 1.5 + n)
            assertTrue("$kind 세로 경계 $seamY / 내부 $interiorY", seamY <= interiorY * 1.5 + n)
        }
    }

    @Test
    fun tile_hasPaperValleysAndDepositsInBothTools() {
        DoodleGrainTexture.Kind.entries.forEach { kind ->
            val t = DoodleGrainTexture.generateAlpha(kind)
            val empty = t.count { (it.toInt() and 0xFF) < 16 }.toDouble() / t.size
            val solid = t.count { (it.toInt() and 0xFF) > 160 }.toDouble() / t.size
            assertTrue("$kind 비어 있는 골 비율 $empty", empty in 0.05..0.6)
            assertTrue("$kind 묻어난 결 비율 $solid", solid in 0.2..0.9)
        }
    }

    @Test
    fun coloredPencil_respondsToLargerGrainThanPencil() {
        // 같은 종이라도 연필은 잔결, 색연필은 큰 결에 반응한다: 4칸 떨어진 곳끼리의
        // 비슷함(자기상관)이 색연필 쪽이 더 커야 한다 — 색만 바꾼 같은 브러시가 아니라는 근거.
        fun lagCorrelation(t: ByteArray, lag: Int): Double {
            val mean = t.sumOf { it.toInt() and 0xFF }.toDouble() / t.size
            var num = 0.0
            var den = 0.0
            for (y in 0 until n) for (x in 0 until n) {
                val a = t.at(x, y) - mean
                val b = t.at((x + lag) % n, y) - mean
                num += a * b
                den += a * a
            }
            return num / den
        }
        val pencil = lagCorrelation(DoodleGrainTexture.generateAlpha(DoodleGrainTexture.Kind.PENCIL), 4)
        val colored = lagCorrelation(DoodleGrainTexture.generateAlpha(DoodleGrainTexture.Kind.COLORED_PENCIL), 4)
        assertTrue("연필 $pencil < 색연필 $colored", colored > pencil + 0.1)
    }

    @Test
    fun secondaryOffset_isStablePerIdAndInsideTile() {
        val a = DoodleGrainTexture.secondaryOffset("stroke-a")
        assertEquals(a, DoodleGrainTexture.secondaryOffset("stroke-a"))
        assertNotEquals(a, DoodleGrainTexture.secondaryOffset("stroke-b"))
        listOf("x", "stroke-a", "8f0c2d6e-0000-4000-8000-000000000000").forEach { id ->
            val (ox, oy) = DoodleGrainTexture.secondaryOffset(id)
            assertTrue(ox in 0f..n.toFloat() && oy in 0f..n.toFloat())
        }
    }

    @Test
    fun kindFor_mapsOnlyGrainTools() {
        assertEquals(DoodleGrainTexture.Kind.PENCIL, DoodleGrainTexture.kindFor(DoodleTool.PENCIL))
        assertEquals(DoodleGrainTexture.Kind.COLORED_PENCIL, DoodleGrainTexture.kindFor(DoodleTool.COLORED_PENCIL))
        listOf(DoodleTool.PEN, DoodleTool.HIGHLIGHTER, DoodleTool.DOTTED, DoodleTool.ERASER).forEach {
            assertEquals(null, DoodleGrainTexture.kindFor(it))
        }
    }
}
