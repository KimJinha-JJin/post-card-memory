package com.postcardmemory.ui.detail

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 172일차: 문구에 섞인 탭·캐리지 리턴 때문에 글자·라벨 스티커가 저장 뒤 통째로 사라지지 않는지 본다. */
class StickerTextSeparatorTest {
    private fun text(value: String) =
        TextStickerItem("t", value, Offset(12f, -3f), 1.4f, 20f, 0xFF112233L, 0xFFABCDEFL)

    private fun label(value: String) =
        LabelStickerItem("l", value, LabelTapeStyle.CUSTOM, Offset(5f, 6f), 0.8f, -10f, 0xFF445566L)

    /** 확정 파일은 readLines, 임시 저장은 split("\n")으로 읽는다. 두 길 모두 같은 결과여야 한다. */
    private fun <T : Any> reopen(items: List<T>, write: (T) -> String, read: (String) -> T?): List<T> {
        val file = items.joinToString("\n", transform = write)
        val confirmed = file.reader().readLines().mapNotNull(read)
        assertEquals("확정 저장과 임시 저장이 같다", file.split("\n").mapNotNull(read), confirmed)
        return confirmed
    }

    @Test
    fun separatorsInText_keepEveryStickerAndEveryOtherValue() {
        val values = listOf("오늘\t산책", "\t앞뒤\t", "가\r나", "끝\r", "섞인\t\r문구 🌿")
        val texts = values.mapIndexed { i, v -> text(v).copy(id = "t$i") }
        assertEquals(
            texts.map { it.copy(text = it.text.replace('\t', ' ').replace('\r', ' ')) },
            reopen(texts, TextStickerItem::serialize, ::deserializeTextStickerItem)
        )
        val labels = values.mapIndexed { i, v -> label(v).copy(id = "l$i") }
        assertEquals(
            labels.map { it.copy(text = it.text.replace('\t', ' ').replace('\r', ' ')) },
            reopen(labels, LabelStickerItem::serialize, ::deserializeLabelStickerItem)
        )
    }

    @Test
    fun ordinaryText_isWrittenByteForByteAsBefore() {
        for (value in listOf("오늘 최고!", "  SUMMER!  ", "a\u00A0b", "👨‍👩‍👧 가족", "( ˶ˆᗜˆ˵ )")) {
            assertEquals("t\t$value\t12.0\t-3.0\t1.4\t20.0\t4279312947\t4289449455", text(value).serialize())
            assertEquals("l\t$value\tCUSTOM\t5.0\t6.0\t0.8\t-10.0\t4282668390", label(value).serialize())
        }
    }

    @Test
    fun oldFiles_openUnchanged() {
        assertEquals(TextStickerItem("t", "옛 글자", null, 1f, 0f, 1L), deserializeTextStickerItem("t\t옛 글자\t~\t~\t1.0\t0.0\t1"))
        assertEquals(LabelStickerItem("l", "OLD", LabelTapeStyle.BLACK), deserializeLabelStickerItem("l\tOLD\tBLACK\t~\t~\t1.0\t0.0"))
        // 임시 저장에만 남아 있던 캐리지 리턴은 열 때 바꾸지 않고, 다시 저장할 때 한 줄에 담기게 된다.
        val kept = deserializeTextStickerItem("t\t가\r나\t~\t~\t1.0\t0.0\t1")!!
        assertEquals("가\r나", kept.text)
        assertEquals("가 나", deserializeTextStickerItem(kept.serialize())!!.text)
    }

    @Test
    fun input_turnsTabsIntoSpaces_andStillRefusesLineBreaks() {
        assertEquals("오늘 산책", acceptStickerText("오늘\t산책", 10))
        assertEquals("한글 abc 🌿", acceptStickerText("한글 abc 🌿", 20))
        assertEquals("", acceptStickerText("", 5))
        for (broken in listOf("가\n나", "가\r\n나", "가\r나", "\r")) assertNull(acceptStickerText(broken, 20))
        assertEquals("12345", acceptStickerText("12345", 5))
        assertNull(acceptStickerText("123456", 5))
    }
}
