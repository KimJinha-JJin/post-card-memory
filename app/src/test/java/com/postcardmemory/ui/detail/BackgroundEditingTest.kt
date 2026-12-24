package com.postcardmemory.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 배경 기본 12색과 배경 되돌리기 기록의 순수 규칙. */
class BackgroundEditingTest {

    @Test
    fun stopsAreExactlyTheExistingTwelveColorsInS2Order() {
        assertEquals(12, BACKGROUND_GRADIENT_STOPS.size)
        // 처음부터 쓰던 12색. 기존 엽서에 저장된 값이라 하나도 바뀌면 안 된다.
        assertEquals(
            setOf(
                0xFFFFFBF7L, 0xFFFFE8E8L, 0xFFFFE8D6L, 0xFFFFF1C7L, 0xFFE9F4D8L, 0xFFDDF5EEL,
                0xFFDDEFFFL, 0xFFE8E4FFL, 0xFFF3E1FFL, 0xFFFFE2F2L, 0xFFE4E4E4L, 0xFF2E2638L
            ),
            BACKGROUND_GRADIENT_STOPS.toSet()
        )
        assertEquals(0xFF2E2638L, BACKGROUND_GRADIENT_STOPS.first())
        assertEquals(0xFFE4E4E4L, BACKGROUND_GRADIENT_STOPS[1])
        assertEquals(0xFFFFE2F2L, BACKGROUND_GRADIENT_STOPS.last())
    }

    @Test
    fun historyLimitRedoClearAndCheckpointRestore() {
        val h = BackgroundEditHistory(limit = 3)
        fun st(i: Int) = BackgroundState(i.toLong(), "NONE", 1f)
        (1..5).forEach { h.record(st(it)) }
        assertEquals(3, h.undoSize)
        assertEquals(st(5), h.undo(st(6)))
        assertTrue(h.canRedo)
        val cp = h.checkpoint()
        h.record(st(9))
        assertFalse("새 기록은 다시하기를 비움", h.canRedo)
        h.restore(cp)
        assertTrue(h.canRedo)
        assertEquals(2, h.undoSize)
        assertTrue(h.dropTopIfEquals(st(4)))
        assertFalse(h.dropTopIfEquals(st(4)))
    }
}
