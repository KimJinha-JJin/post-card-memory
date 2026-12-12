package com.postcardmemory.ui.fandeck

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 나만의 견본지: 정확한 값 담기, 중복 없음, 담은 순서, 7칸·3장·21색 한도, 고른 색만 빼기. */
class MySwatchBookTest {

    @After
    fun tearDown() = MySwatchBook.clearForTest()

    @Test
    fun addKeepsExactValueAndOrderWithoutDuplicates() {
        val off = 0xFF123457L // 견본 밖 색도 근사하지 않고 그대로
        assertEquals(MySwatchAddResult.ADDED, MySwatchBook.add(off))
        assertEquals(MySwatchAddResult.ADDED, MySwatchBook.add(0xFFFFFFFFL))
        assertEquals(MySwatchAddResult.DUPLICATE, MySwatchBook.add(off))
        assertEquals(listOf(off, 0xFFFFFFFFL), MySwatchBook.colors)
    }

    @Test
    fun capacityIs21AndStripsAre7Each() {
        repeat(21) { assertEquals(MySwatchAddResult.ADDED, MySwatchBook.add(0xFF000100L + it)) }
        assertEquals(MySwatchAddResult.FULL, MySwatchBook.add(0xFFABCDEFL))
        assertEquals(21, MySwatchBook.colors.size)
        val strips = MySwatchRules.strips(MySwatchBook.colors)
        assertEquals(3, strips.size)
        assertTrue(strips.all { it.size == 7 })
    }

    @Test
    fun emptyAddSlotStripAppearsOnlyWhenRoomLeft() {
        assertEquals(listOf(emptyList<Long>()), MySwatchRules.strips(emptyList()))
        val seven = List(7) { 0xFF000000L + it }
        assertEquals(2, MySwatchRules.strips(seven).size)
        val deck = buildFanDeckStrips(seven)
        val mine = deck.filter { it.kind == FanDeckStripKind.MINE }
        assertEquals(2, mine.size)
        assertFalse(mine[0].hasAddSlot)
        assertTrue(mine[1].hasAddSlot)
    }

    @Test
    fun removeDeletesOnlyThatColorAndLeavesPaletteAlone() {
        val before = COMMON_FAN_DECK_SWATCHES.toList()
        MySwatchBook.add(0xFF111111L)
        MySwatchBook.add(0xFF222222L)
        MySwatchBook.add(0xFF333333L)
        MySwatchBook.remove(0xFF222222L)
        assertEquals(listOf(0xFF111111L, 0xFF333333L), MySwatchBook.colors)
        assertEquals(before, COMMON_FAN_DECK_SWATCHES)
    }
}
