package com.postcardmemory.ui.detail

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 167일차 선택 칼선: 객체 밖으로 일정하게 떨어지고, 구멍·부스러기는 감싸지 않는지 확인한다. */
class DieLineContourTest {
    private val size = 160
    private val cell = 0.75f

    private fun field(close: Float = 0f, filled: (x: Float, y: Float) -> Boolean) =
        dieLineField(size, size, cell, close, BooleanArray(size * size) {
            filled((it % size + .5f - size / 2f) * cell, (it / size + .5f - size / 2f) * cell)
        })

    private fun FloatArray.forEachPoint(block: (Float, Float) -> Unit) {
        for (i in indices step 2) block(this[i], this[i + 1])
    }

    @Test
    fun circle_isFollowedAtTheRequestedGap() {
        val field = field { x, y -> hypot(x, y) <= 30f }
        for (gap in listOf(2f, 5f, 10f)) {
            val line = field.contours(gap).single()
            line.forEachPoint { x, y -> assertEquals(30f + gap, hypot(x, y), 0.8f) }
            assertEquals(2 * PI.toFloat() * (30f + gap), dieLineLength(line), 3f)
        }
    }

    @Test
    fun hole_isNotOutlined() {
        val lines = field { x, y -> hypot(x, y) in 18f..30f }.contours(5f)
        assertEquals(1, lines.size)
        lines.single().forEachPoint { x, y -> assertTrue(hypot(x, y) > 30f) }
    }

    @Test
    fun crumb_isIgnored_butLargeSeparatePieceIsKept() {
        val crumb = field { x, y -> hypot(x + 15f, y) <= 30f || (abs(x - 45f) < .5f && abs(y - 45f) < .5f) }
        assertEquals(1, crumb.contours(1f).size)
        val two = field { x, y -> hypot(x + 25f, y) <= 14f || hypot(x - 25f, y) <= 14f }
        assertEquals(2, two.contours(5f).size)
    }

    @Test
    fun close_joinsLettersIntoOneLine_withoutMovingTheOuterSides() {
        val letters = { x: Float, y: Float -> abs(y) <= 12f && (x in -30f..-8f || x in 8f..30f) }
        assertEquals(2, field(filled = letters).contours(5f).size)
        val line = field(close = 12f, filled = letters).contours(5f).single()
        assertEquals(35f, line.filterIndexed { i, _ -> i % 2 == 0 }.max(), 0.8f)
        assertEquals(17f, line.filterIndexed { i, _ -> i % 2 == 1 }.max(), 0.8f)
    }

    @Test
    fun emptyShape_hasNoLine() {
        assertTrue(field { _, _ -> false }.contours(5f).isEmpty())
    }
}
