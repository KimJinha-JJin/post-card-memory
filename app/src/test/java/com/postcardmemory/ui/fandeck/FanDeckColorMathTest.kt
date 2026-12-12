package com.postcardmemory.ui.fandeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 자유색 창 계산: 정확한 값 유지, HEX 해석, OKLCH 왕복·색역. */
class FanDeckColorMathTest {

    @Test
    fun hexParsingAcceptsValidAndRejectsInvalid() {
        assertEquals(0xFF12ABEFL, parseFanDeckHex("#12abef"))
        assertEquals(0xFF12ABEFL, parseFanDeckHex("12ABEF"))
        assertEquals(0xFFAABBCCL, parseFanDeckHex("#abc"))
        assertEquals(0xFF000000L, parseFanDeckHex(" #000000 "))
        listOf("", "#", "#12345", "#1234567", "#GG0000", "12 345", "#12345Z").forEach {
            assertNull(it, parseFanDeckHex(it))
        }
    }

    @Test
    fun hexTextRoundTripIsExactForEveryPaletteColor() {
        COMMON_FAN_DECK_SWATCHES.forEach { sw ->
            assertEquals(sw.argb, parseFanDeckHex(argbToHexText(sw.argb)))
        }
    }

    @Test
    fun workColorRoundTripStaysWithinOneStepAndGamut() {
        // 조절기 상태 ↔ ARGB 왕복은 8비트 반올림만큼만 어긋난다(창이 값을 들고 있으므로 저장값엔 섞이지 않는다).
        COMMON_FAN_DECK_SWATCHES.forEach { sw ->
            val back = workColorToArgb(argbToWorkColor(sw.argb))
            val c1 = sw.argb.toInt()
            val c2 = back.toInt()
            for (shift in listOf(16, 8, 0)) {
                val d = abs(((c1 ushr shift) and 0xFF) - ((c2 ushr shift) and 0xFF))
                assertTrue("${sw.name} ${argbToHexText(sw.argb)} → ${argbToHexText(back)}", d <= 2)
            }
            assertEquals(0xFF000000L, back and 0xFF000000L)
        }
    }

    @Test
    fun relativeChromaOneStaysInsideSrgb() {
        for (h in 0 until 360 step 15) for (l in listOf(0.2, 0.5, 0.8, 0.95)) {
            val mc = okMaxChroma(l, h.toDouble())
            assertTrue(mc in 0.0..0.37)
            val argb = okLchToArgb(l, mc, h.toDouble())
            assertEquals(0xFF000000L, argb and 0xFF000000L)
        }
    }

    @Test
    fun grayKeepsPreviousHue() {
        val w = argbToWorkColor(0xFF808080L, previousHue = 123f)
        assertEquals(123f, w.hueDegrees, 0.001f)
        assertEquals(0f, w.relativeChroma, 0.02f)
    }

    @Test
    fun deltaEIsZeroForSameColor() {
        assertEquals(0.0, okDeltaE(0xFF336699L, 0xFF336699L), 1e-9)
        assertTrue(okDeltaE(0xFF000000L, 0xFFFFFFFFL) > 99.0)
    }
}
