package com.postcardmemory.ui.detail

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 156일차 배경 리뉴얼의 순수 계산과 기록 규칙. 화면·저장은 DetailViewModel과 DetailScreen이 맡는다.
 *
 * 배경 탭 한 화면에서 색·무늬·세기를 함께 고르고, 그 세 값을 하나의 되돌리기 기록으로 묶는다.
 */

/** 배경 탭이 되돌리고 다시 적용하는 세 값. 저장값 그대로(ARGB·무늬 이름·세기)를 담고 근사하지 않는다. */
internal data class BackgroundState(
    val colorArgb: Long,
    // 기본 무늬 이름 또는 157일차 I 손그림 참조 HAND:<해시>. 파일 내용은 따로 두고 참조만 기록한다.
    val pattern: String,
    val density: Float
)

/**
 * 손을 떼기 전까지 화면에만 보여 주는 임시 값. 엽서 상태(postcard)와 따로 둬서 Room 저장·JPG
 * 내보내기·공유에는 섞이지 않는다. null 필드는 확정값을 그대로 보여 준다.
 */
internal data class BackgroundPreview(
    val colorArgb: Long? = null,
    val density: Float? = null
)

internal const val BACKGROUND_HISTORY_LIMIT = 50

/**
 * 157일차 I: 손그림 무늬 저장·보관 결과 안내. [retryStash]가 있으면 "다시 보관"을 보여 준다
 * (엽서 적용은 성공했지만 보관 등록만 실패한 경우).
 */
internal data class HandDrawnPatternNotice(
    val message: String,
    val retryStash: com.postcardmemory.utils.HandDrawnPatternMotif? = null
)

/**
 * 색 바 정지점(S2): 어두운 색을 왼쪽에 두는 낙서 바와 같은 방향. 값은 기존 12색
 * `postcardBackgroundPalette`의 정확한 ARGB이고 순서만 다르다(추가·제거·보정 없음 — 테스트로 고정).
 */
internal val BACKGROUND_GRADIENT_STOPS: List<Long> =
    listOf(
        0xFF2E2638L,
        0xFFE4E4E4L,
        0xFFFFFBF7L,
        0xFFFFE8E8L,
        0xFFFFE8D6L,
        0xFFFFF1C7L,
        0xFFE9F4D8L,
        0xFFDDF5EEL,
        0xFFDDEFFFL,
        0xFFE8E4FFL,
        0xFFF3E1FFL,
        0xFFFFE2F2L
    )

/** 정지점 자석 반경(dp). 정지점에서 이 거리 안이면 기존 12색 정확값을 고른다. */
internal const val BACKGROUND_STOP_SNAP_DP = 6f

/**
 * 바 위치(0~1) → 색. 낙서 바([doodleInkColorAt])와 같은 sRGB 직선 보간. 정지점 위치에서는 정지점 값 그대로다.
 * 159일차: 테이프 디자인 창도 같은 계산을 쓰도록 [stops]를 열었다. 기본값은 배경 12색 그대로다.
 */
internal fun backgroundGradientColorAt(position: Float, stops: List<Long> = BACKGROUND_GRADIENT_STOPS): Long {
    val p = (if (position.isNaN()) 0f else position).coerceIn(0f, 1f) * (stops.size - 1)
    val i = p.toInt().coerceAtMost(stops.size - 2)
    val t = p - i
    if (t == 0f) return stops[i]
    if (t == 1f) return stops[i + 1]
    fun ch(c: Long, shift: Int) = (c shr shift and 0xFF).toFloat()
    fun mix(shift: Int) = (ch(stops[i], shift) + (ch(stops[i + 1], shift) - ch(stops[i], shift)) * t).roundToInt().toLong()
    return 0xFF000000L or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
}

/** 정지점 k의 바 위치. */
internal fun backgroundStopPosition(index: Int, stops: List<Long> = BACKGROUND_GRADIENT_STOPS): Float =
    index.toFloat() / (stops.size - 1)

/**
 * 색 → 바 위치. 바 위에 **정확히** 있는 색일 때만 위치를 돌려주고, 아니면 null(막대 밖 색)이다.
 * 읽기 전용 판정이라 색을 가장 가까운 바 색으로 바꾸지 않는다.
 */
internal fun backgroundGradientPositionFor(colorArgb: Long, stops: List<Long> = BACKGROUND_GRADIENT_STOPS): Float? {
    val exact = stops.indexOf(colorArgb)
    if (exact >= 0) return backgroundStopPosition(exact, stops)
    if (colorArgb ushr 24 != 0xFFL) return null
    fun ch(c: Long, shift: Int) = (c shr shift and 0xFF).toInt()
    for (i in 0 until stops.size - 1) {
        val a = stops[i]
        val b = stops[i + 1]
        // 변화 폭이 가장 큰 채널로 t를 역산하고, 주변 몇 칸을 실제 보간 결과와 정확히 대조한다.
        val shift = listOf(16, 8, 0).maxBy { abs(ch(b, it) - ch(a, it)) }
        val span = ch(b, shift) - ch(a, shift)
        if (span == 0) continue
        val t = (ch(colorArgb, shift) - ch(a, shift)).toFloat() / span
        if (t < -0.01f || t > 1.01f) continue
        val steps = abs(span)
        for (k in -2..2) {
            val tt = (t + k.toFloat() / (steps * 4)).coerceIn(0f, 1f)
            val position = (i + tt) / (stops.size - 1)
            if (backgroundGradientColorAt(position, stops) == colorArgb) return position
        }
    }
    return null
}

/**
 * 손가락 위치(0~1)에 자석을 적용한다. 정지점까지의 거리가 [snapPx] 이하이면 정지점 위치로 붙는다.
 * [innerWidthPx]는 손잡이가 움직이는 실제 길이다.
 */
internal fun snapBackgroundPosition(
    position: Float,
    innerWidthPx: Float,
    snapPx: Float,
    stops: List<Long> = BACKGROUND_GRADIENT_STOPS
): Float {
    val p = (if (position.isNaN()) 0f else position).coerceIn(0f, 1f)
    if (innerWidthPx <= 0f) return p
    val n = stops.size - 1
    val k = (p * n).roundToInt().coerceIn(0, n)
    val stop = backgroundStopPosition(k, stops)
    // 경계(정확히 snapPx)도 포함한다. 위치 계산의 float 오차로 6.00001px가 되어 빠지지 않게 아주 작은 여유를 둔다.
    return if (abs(p - stop) * innerWidthPx <= snapPx + 1e-3f) stop else p
}

/** 다음(+1)·이전(-1) 기본색. 막대 밖 색이면 다음은 첫 색, 이전은 마지막 색에서 시작한다. */
internal fun adjacentBackgroundStop(
    colorArgb: Long,
    direction: Int,
    stops: List<Long> = BACKGROUND_GRADIENT_STOPS
): Long {
    val n = stops.size - 1
    val position = backgroundGradientPositionFor(colorArgb, stops)
        ?: return if (direction > 0) stops.first() else stops.last()
    val f = position * n
    val index = if (direction > 0) {
        (kotlin.math.floor(f + 1e-4f).toInt() + 1).coerceAtMost(n)
    } else {
        (kotlin.math.ceil(f - 1e-4f).toInt() - 1).coerceAtLeast(0)
    }
    return stops[index]
}

/**
 * 배경 탭의 되돌리기·다시하기 기록. [DecorationEditHistory]와 같은 규칙(상한, 새 기록이 다시하기를
 * 비움)에, 저장 실패 때 작업 전 기록으로 돌아가는 [checkpoint]/[restore]를 더했다. 메인 스레드 전용.
 */
internal class BackgroundEditHistory(private val limit: Int = BACKGROUND_HISTORY_LIMIT) {
    private val undoStack = ArrayDeque<BackgroundState>()
    private val redoStack = ArrayDeque<BackgroundState>()

    class Checkpoint internal constructor(
        internal val undo: List<BackgroundState>,
        internal val redo: List<BackgroundState>
    )

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size

    fun record(before: BackgroundState) {
        undoStack.addLast(before)
        if (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: BackgroundState): BackgroundState? {
        val previous = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        return previous
    }

    fun redo(current: BackgroundState): BackgroundState? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        return next
    }

    /** 맨 위 되돌리기 기록이 [current]와 같으면(눌러도 바뀌는 게 없는 빈 기록) 버린다. */
    fun dropTopIfEquals(current: BackgroundState): Boolean {
        if (undoStack.lastOrNull() != current) return false
        undoStack.removeLast()
        return true
    }

    fun checkpoint(): Checkpoint = Checkpoint(undoStack.toList(), redoStack.toList())

    fun restore(checkpoint: Checkpoint) {
        undoStack.clear(); undoStack.addAll(checkpoint.undo)
        redoStack.clear(); redoStack.addAll(checkpoint.redo)
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
