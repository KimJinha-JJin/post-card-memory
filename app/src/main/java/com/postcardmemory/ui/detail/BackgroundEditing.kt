package com.postcardmemory.ui.detail


import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_STYLE
import com.postcardmemory.utils.DEFAULT_BORDER_TONE

/**
 * 156일차 배경 리뉴얼 및 178일차 보더 통합의 순수 계산과 기록 규칙. 화면·저장은 DetailViewModel과 DetailScreen이 맡는다.
 *
 * 배경 탭 한 화면에서 색·무늬·세기·보더 종류·보더 배색·보더 강도를 함께 고르고,
 * 그 여섯 값을 하나의 되돌리기 기록과 하나의 원자적 저장으로 묶는다.
 */

/** 배경 탭이 되돌리고 다시 적용하는 여섯 값. 저장값 그대로를 담고 근사하지 않는다. */
internal data class BackgroundState(
    val colorArgb: Long,
    // 기본 무늬 이름 또는 157일차 I 손그림 참조 HAND:<해시>. 파일 내용은 따로 두고 참조만 기록한다.
    val pattern: String,
    val density: Float,
    val borderStyle: String = DEFAULT_BORDER_STYLE,
    val borderTone: String = DEFAULT_BORDER_TONE,
    val borderIntensity: String = DEFAULT_BORDER_INTENSITY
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
 * 배경 기본 12색. 156일차에 어두운 색부터 다시 늘어놓았을 뿐 값은 처음부터 쓰던 12색의 정확한
 * ARGB다(추가·제거·보정 없음 — 테스트로 고정).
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
