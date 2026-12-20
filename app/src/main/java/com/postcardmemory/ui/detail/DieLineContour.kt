package com.postcardmemory.ui.detail

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * 167일차 선택 칼선의 윤곽 계산(화면과 무관한 순수 계산).
 *
 * 그림이 칠해진 칸에서 얼마나 떨어졌는지를 한 번만 재 두고([dieLineField]), 선은 크기가 바뀔 때
 * 그 결과에서 다시 뽑기만 한다([DieLineField.contours]). 좌표 단위는 "배율 1일 때의 dp"이고
 * 원점은 객체 중심이다.
 */
internal class DieLineField(
    private val columns: Int,
    private val rows: Int,
    private val cell: Float,
    private val distance: FloatArray
) {
    /** 객체에서 [gap]만큼 떨어진 바깥 윤곽들. 안쪽 구멍과 작은 부스러기는 뺀다. 값은 x, y가 번갈아 온다. */
    fun contours(gap: Float): List<FloatArray> {
        val level = gap / cell
        val count = columns * rows
        // 윤곽은 (왼쪽이 안쪽인) 한 방향으로만 이어지므로, 시작 칸 변 → 다음 칸 변만 적으면 고리가 된다.
        val next = IntArray(count * 2) { -1 }
        fun top(x: Int, y: Int) = (y * columns + x) * 2
        fun left(x: Int, y: Int) = (y * columns + x) * 2 + 1
        fun inside(x: Int, y: Int) = distance[y * columns + x] < level
        for (y in 0 until rows - 1) {
            for (x in 0 until columns - 1) {
                val code =
                    (if (inside(x, y)) 8 else 0) + (if (inside(x + 1, y)) 4 else 0) +
                        (if (inside(x + 1, y + 1)) 2 else 0) + (if (inside(x, y + 1)) 1 else 0)
                if (code == 0 || code == 15) continue
                val t = top(x, y)
                val b = top(x, y + 1)
                val l = left(x, y)
                val r = left(x + 1, y)
                when (code) {
                    1 -> next[l] = b
                    2 -> next[b] = r
                    3 -> next[l] = r
                    4 -> next[r] = t
                    5 -> { next[l] = t; next[r] = b }
                    6 -> next[b] = t
                    7 -> next[l] = t
                    8 -> next[t] = l
                    9 -> next[t] = b
                    10 -> { next[t] = r; next[b] = l }
                    11 -> next[t] = r
                    12 -> next[r] = l
                    13 -> next[r] = b
                    14 -> next[b] = l
                }
            }
        }

        val loops = ArrayList<Pair<FloatArray, Float>>()
        for (start in next.indices) {
            if (next[start] < 0) continue
            var points = FloatArray(256)
            var size = 0
            var edge = start
            while (next[edge] >= 0) {
                val index = edge / 2
                val along = if (edge % 2 == 0) index + 1 else index + columns
                val t = (level - distance[index]) / (distance[along] - distance[index])
                if (size + 2 > points.size) points = points.copyOf(points.size * 2)
                points[size++] = index % columns + if (edge % 2 == 0) t else 0f
                points[size++] = index / columns + if (edge % 2 == 0) 0f else t
                val following = next[edge]
                next[edge] = -1
                edge = following
            }
            if (size >= 6) points.copyOf(size).let { loops += it to signedArea(it) }
        }
        val outer = loops.maxByOrNull { abs(it.second) }?.second ?: return emptyList()
        return loops
            .filter { (_, area) -> area * outer > 0f && abs(area) >= abs(outer) * MIN_ISLAND_RATIO }
            .map { (points, _) -> placed(points) }
    }

    /** 칸 단위 계단을 이웃 평균으로 눕히고 객체 중심 좌표로 옮긴다. */
    private fun placed(points: FloatArray): FloatArray {
        val n = points.size / 2
        val reach = SMOOTH_REACH.coerceAtMost((n - 1) / 2)
        return FloatArray(points.size) { i ->
            var sum = 0f
            for (step in -reach..reach) sum += points[((i / 2 + step + n) % n) * 2 + i % 2]
            val middle = (if (i % 2 == 0) columns else rows) / 2f
            (sum / (reach * 2 + 1) + 0.5f - middle) * cell
        }
    }

    private companion object {
        const val MIN_ISLAND_RATIO = 0.03f
        const val SMOOTH_REACH = 2
    }
}

/**
 * 칠해진 칸([filled])에서 거리장을 만든다. [close]는 글자 사이·문양 사이처럼 떨어진 조각과 잔굴곡을
 * 한 덩어리로 메우는 거리(0이면 메우지 않음)다.
 */
internal fun dieLineField(columns: Int, rows: Int, cell: Float, close: Float, filled: BooleanArray): DieLineField {
    val fromShape = distanceTo(filled, columns, rows)
    val reach = close / cell
    if (reach > 0f) {
        val fromOutside = distanceTo(BooleanArray(filled.size) { fromShape[it] > reach }, columns, rows)
        for (i in fromShape.indices) if (fromShape[i] <= reach) fromShape[i] = reach - fromOutside[i]
    }
    return DieLineField(columns, rows, cell, fromShape)
}

/** 닫힌 윤곽의 둘레. */
internal fun dieLineLength(points: FloatArray): Float {
    val n = points.size / 2
    var length = 0f
    for (i in 0 until n) {
        val j = (i + 1) % n
        length += hypot(points[j * 2] - points[i * 2], points[j * 2 + 1] - points[i * 2 + 1])
    }
    return length
}

private fun signedArea(points: FloatArray): Float {
    val n = points.size / 2
    var area = 0f
    for (i in 0 until n) {
        val j = (i + 1) % n
        area += points[i * 2] * points[j * 2 + 1] - points[j * 2] * points[i * 2 + 1]
    }
    return area / 2f
}

/** 가장 가까운 target 칸까지의 정확한 거리(Felzenszwalb–Huttenlocher, 세로·가로 한 번씩). */
private fun distanceTo(target: BooleanArray, columns: Int, rows: Int): FloatArray {
    val far = (columns + rows).toFloat().let { it * it }
    val squared = FloatArray(target.size) { if (target[it]) 0f else far }
    val longest = maxOf(columns, rows)
    val line = FloatArray(longest)
    val parabola = IntArray(longest)
    val border = FloatArray(longest + 1)
    fun pass(offset: Int, step: Int, n: Int) {
        for (i in 0 until n) line[i] = squared[offset + i * step]
        var k = 0
        parabola[0] = 0
        border[0] = Float.NEGATIVE_INFINITY
        border[1] = Float.POSITIVE_INFINITY
        for (q in 1 until n) {
            var cross: Float
            while (true) {
                val p = parabola[k]
                cross = (line[q] - line[p] + (q * q - p * p)) / (2f * (q - p))
                if (cross > border[k]) break
                k--
            }
            k++
            parabola[k] = q
            border[k] = cross
            border[k + 1] = Float.POSITIVE_INFINITY
        }
        k = 0
        for (q in 0 until n) {
            while (border[k + 1] < q) k++
            val p = parabola[k]
            squared[offset + q * step] = (q - p) * (q - p) + line[p]
        }
    }
    for (x in 0 until columns) pass(x, columns, rows)
    for (y in 0 until rows) pass(y * columns, 1, columns)
    for (i in squared.indices) squared[i] = sqrt(squared[i])
    return squared
}
