package com.postcardmemory.ui.detail

import com.postcardmemory.utils.DoodlePoint
import com.postcardmemory.utils.DoodleStroke
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 173일차 정비: 기존 KindEditor 복제 모형 12건은 실제 DetailViewModel을 호출하는
 * DecorationUndoRedoViewModelTest(src/testDebug)로 교체했다.
 * 여기에는 실제 제품 상수·불변성·DecorationEditHistory.retainedSnapshots()를 직접 검증하는
 * 3건만 남긴다.
 */
class DecorationKindHistoryBehaviorTest {

    @Test
    fun everyKindKeepsItsHistoryLimitOfFifty() {
        assertEquals(50, SEAL_HISTORY_LIMIT)
        assertEquals(50, STICKER_HISTORY_LIMIT)
        assertEquals(50, MASKING_TAPE_HISTORY_LIMIT)
        assertEquals(50, DOODLE_HISTORY_LIMIT)
    }

    /**
     * 스냅샷 참조를 공유해도 안전한 이유는 5종의 항목이 모두 불변이어서다. 항목에 var가 생기면
     * 편집이 과거 기록까지 바꾸게 되므로 여기서 먼저 실패한다.
     */
    @Test
    fun allFiveItemTypesAreImmutable_soSharingSnapshotReferencesIsSafe() {
        val itemClasses = listOf(
            PostcardSealItem::class.java,
            TextStickerItem::class.java,
            MaskingTapeItem::class.java,
            LabelStickerItem::class.java,
            DoodleStroke::class.java,
            DoodlePoint::class.java
        )

        itemClasses.forEach { itemClass ->
            val setters = itemClass.declaredMethods.filter { it.name.startsWith("set") }
            assertEquals(itemClass.simpleName, emptyList<String>(), setters.map { it.name })
        }
    }

    /** 옛 코드의 undo.flatMap + redo.flatMap과 같은 순서여야 사진 참조 판정의 distinctBy 결과도 같다. */
    @Test
    fun maskingTapeRetainedSnapshots_keepUndoThenRedoOrder() {
        val history = DecorationEditHistory<List<MaskingTapeItem>>(MASKING_TAPE_HISTORY_LIMIT)
        val first = listOf(MaskingTapeItem(id = "tape1", style = MaskingTapeStyle.LAVENDER_DOT))
        val second = listOf(MaskingTapeItem(id = "tape2", style = MaskingTapeStyle.LAVENDER_DOT))
        val current = listOf(MaskingTapeItem(id = "tape3", style = MaskingTapeStyle.LAVENDER_DOT))
        history.record(first)
        history.record(second)
        assertEquals(second, history.undo(current))

        val reachableIds = history.retainedSnapshots().flatten().map { it.id }

        assertEquals(listOf("tape1", "tape3"), reachableIds)
    }
}
