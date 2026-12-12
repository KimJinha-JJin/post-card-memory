package com.postcardmemory.ui.fandeck

import androidx.compose.ui.graphics.toArgb
import com.postcardmemory.ui.theme.sealInkColors
import com.postcardmemory.ui.theme.textStickerOutlineColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 160일차 공통 200색 견본집이 사용자가 확정한 목업과 한 칸도 다르지 않은지 확인한다.
 * 기준 파일 fandeck_palette_day160.tsv는 확정 목업(docs/ai/mockups/day160-color-fandeck/index.html)의
 * 실제 견본 데이터를 그대로 뽑아 둔 것이다(S 장 이름 / C #HEX 색 이름).
 */
class FanDeckPaletteTest {

    private data class Fixture(val name: String, val colors: List<Pair<String, String>>)

    private fun fixture(): List<Fixture> {
        val text = requireNotNull(javaClass.classLoader?.getResource("fandeck_palette_day160.tsv")) {
            "fixture 없음"
        }.readText(Charsets.UTF_8)
        val out = mutableListOf<Fixture>()
        val colors = mutableListOf<Pair<String, String>>()
        var name: String? = null
        for (line in text.lines().filter { it.isNotBlank() }) {
            val p = line.split('\t')
            when (p[0]) {
                "S" -> {
                    name?.let { out += Fixture(it, colors.toList()) }
                    name = p[1]
                    colors.clear()
                }
                "C" -> colors += p[1] to p[2]
                else -> error("알 수 없는 줄: $line")
            }
        }
        name?.let { out += Fixture(it, colors.toList()) }
        return out
    }

    @Test
    fun paletteMatchesConfirmedMockupExactly() {
        val expected = fixture()
        assertEquals(expected.size, COMMON_FAN_DECK_STRIPS.size)
        expected.zip(COMMON_FAN_DECK_STRIPS).forEachIndexed { i, (e, a) ->
            assertEquals("장 $i 이름", e.name, a.name)
            assertEquals("장 ${e.name} 칸 수", e.colors.size, a.swatches.size)
            e.colors.zip(a.swatches).forEachIndexed { k, (ec, sw) ->
                assertEquals("${e.name} $k HEX", ec.first.uppercase(), argbToHexText(sw.argb))
                assertEquals("${e.name} $k 이름", ec.second, sw.name)
                assertEquals("${e.name} $k 불투명", 0xFF000000L, sw.argb and 0xFF000000L)
            }
        }
    }

    @Test
    fun paletteShapeIs200ColorsIn35StripsOfAtMost7() {
        assertEquals(35, COMMON_FAN_DECK_STRIPS.size)
        assertEquals(200, COMMON_FAN_DECK_SWATCHES.size)
        assertTrue(COMMON_FAN_DECK_STRIPS.all { it.swatches.size in 1..FAN_DECK_SLOTS })
        assertEquals("HEX 중복 없음", 200, COMMON_FAN_DECK_SWATCHES.map { it.argb }.toSet().size)
    }

    @Test
    fun confirmedFamilyDistributionIsKept() {
        fun count(prefix: String) = COMMON_FAN_DECK_STRIPS.filter { it.name.startsWith(prefix) }.sumOf { it.swatches.size }
        assertEquals(27, count("보라"))
        assertEquals(32, count("자주·분홍"))
    }

    @Test
    fun existingSealAndTextOutlineColorsAreInThePalette() {
        val all = COMMON_FAN_DECK_SWATCHES.map { it.argb }.toSet()
        (sealInkColors + textStickerOutlineColors).forEach { c ->
            val argb = c.toArgb().toLong() and 0xFFFFFFFFL
            assertTrue("${argbToHexText(argb)} 견본집에 있음", argb in all)
        }
    }

    @Test
    fun deckOrderIsCommonThenMineThenCover() {
        val strips = buildFanDeckStrips(listOf(0xFF123456L))
        assertEquals(37, strips.size)
        assertTrue(strips.take(35).all { it.kind == FanDeckStripKind.COMMON })
        assertEquals(FanDeckStripKind.MINE, strips[35].kind)
        assertEquals(FanDeckStripKind.COVER, strips.last().kind)
        // 나만의 견본지는 공통 견본을 바꾸지 않는다.
        assertEquals(COMMON_FAN_DECK_STRIPS.map { it.swatches.map { s -> s.argb } }, strips.take(35).map { it.colors })
    }

    @Test
    fun focusStripFindsCurrentColorStripOrCover() {
        val mine = listOf(0xFF123456L)
        val strips = buildFanDeckStrips(mine)
        val sample = COMMON_FAN_DECK_STRIPS[20].swatches[3].argb
        assertEquals(20, focusStripFor(strips, sample))
        assertEquals(35, focusStripFor(strips, 0xFF123456L))
        assertEquals(strips.lastIndex, focusStripFor(strips, 0xFF010203L))
    }
}
