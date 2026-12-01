package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import com.postcardmemory.ui.detail.LabelTapePalette
import com.postcardmemory.ui.detail.LabelTapeStyle
import com.postcardmemory.ui.detail.labelTapePalette
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.ceil

/**
 * 149일차 C4 라벨 렌더러를 실제 Android Canvas(Robolectric NATIVE 그래픽)로 그려 확인한다.
 * 화면(LabelStickerContent)과 저장(PostcardImageExporter → draw)이 같은 renderBitmap을 쓰는지,
 * 직각 외곽·크기·밝은/어두운 테이프 글자 규칙·결정성을 본다. 실기기 화질은 별도 QA다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class LabelStickerRendererC4Test {

    private val fontPx = 40f // 높이 1.85em = 74px(정수)

    /** 목업 비교에 쓴 8색: 프리셋 6 + 기타색(밝은 하늘·어두운 자두). */
    private val palettes: List<Pair<String, LabelTapePalette>> =
        listOf(
            LabelTapeStyle.BLACK, LabelTapeStyle.RED, LabelTapeStyle.BLUE,
            LabelTapeStyle.GREEN, LabelTapeStyle.YELLOW, LabelTapeStyle.WHITE
        ).map { it.name to labelTapePalette(it, null) } +
            listOf(
                "C_SKY" to labelTapePalette(LabelTapeStyle.CUSTOM, 0xFF8FB8D8L),
                "C_PLUM" to labelTapePalette(LabelTapeStyle.CUSTOM, 0xFF6A3A5AL)
            )

    private val texts = listOf("SUMMER 2026", "제주 바다 2026 여름!", "2026.12.01 #14", "A")

    private fun pixels(b: Bitmap): IntArray =
        IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    private fun lum(v: Int): Double =
        (0.299 * ((v ushr 16) and 0xFF) + 0.587 * ((v ushr 8) and 0xFF) + 0.114 * (v and 0xFF)) / 255.0

    @Test
    fun bitmapSize_matchesExistingLabelSizeFunctions() {
        for (t in texts) {
            val b = LabelStickerRenderer.renderBitmap(t, palettes[0].second, fontPx)!!
            assertEquals(t, ceil(LabelStickerRenderer.labelWidthPx(t, fontPx)).toInt(), b.width)
            assertEquals(t, ceil(LabelStickerRenderer.labelHeightPx(fontPx)).toInt(), b.height)
            b.recycle()
        }
    }

    @Test
    fun labelSizeFunctions_unchangedFromBeforeC4() {
        // 높이·최소 폭은 em 비율 그대로(1.85em, 2.4em) — C4는 크기 계산을 바꾸지 않는다.
        assertEquals(74f, LabelStickerRenderer.labelHeightPx(fontPx), 0.001f)
        assertEquals(96f, LabelStickerRenderer.labelWidthPx("A", fontPx), 0.001f)
    }

    @Test
    fun fourCorners_areSquare_radiusZero() {
        for ((name, pal) in palettes) {
            val b = LabelStickerRenderer.renderBitmap("A", pal, fontPx)!!
            val lastX = LabelStickerRenderer.labelWidthPx("A", fontPx).toInt() - 1 // 96 → 95
            for ((x, y) in listOf(0 to 0, lastX to 0, 0 to b.height - 1, lastX to b.height - 1)) {
                assertEquals("$name 모서리($x,$y) 불투명", 255, b.getPixel(x, y) ushr 24)
            }
            b.recycle()
        }
    }

    @Test
    fun eightColors_keepLetterContrastRule() {
        for ((name, pal) in palettes) {
            val darkLetters = lum(pal.textColorArgb.toInt()) <= 0.5
            for (t in texts) {
                val b = LabelStickerRenderer.renderBitmap(t, pal, fontPx)!!
                val px = pixels(b).filter { it ushr 24 == 255 }.map { lum(it) }
                if (darkLetters) {
                    assertTrue("$name '$t' 어두운 글자 유지(최소 밝기 ${px.min()})", px.min() < 0.3)
                } else {
                    assertTrue("$name '$t' 밝은 백화 글자(최대 밝기 ${px.max()})", px.max() > 0.75)
                }
                b.recycle()
            }
        }
    }

    @Test
    fun sameInput_rendersIdenticalPixels() {
        for (t in texts) {
            val a = LabelStickerRenderer.renderBitmap(t, palettes[1].second, fontPx)!!
            val b = LabelStickerRenderer.renderBitmap(t, palettes[1].second, fontPx)!!
            assertTrue(t, a.sameAs(b))
            a.recycle(); b.recycle()
        }
    }

    @Test
    fun exportDrawPath_usesSameRenderBitmapResult() {
        val pal = palettes[0].second
        val t = "제주 바다 2026 여름!"
        val ref = LabelStickerRenderer.renderBitmap(t, pal, fontPx)!!
        val out = Bitmap.createBitmap(ref.width, ref.height, Bitmap.Config.ARGB_8888)
        LabelStickerRenderer.draw(Canvas(out), t, pal, fontPx, 0f, 0f)
        val a = pixels(ref)
        val b = pixels(out)
        var maxDiff = 0
        for (i in a.indices) for (s in intArrayOf(24, 16, 8, 0)) {
            maxDiff = maxOf(maxDiff, kotlin.math.abs(((a[i] ushr s) and 0xFF) - ((b[i] ushr s) and 0xFF)))
        }
        assertTrue("저장 경로와 화면 비트맵 차이 $maxDiff", maxDiff <= 1)
        ref.recycle(); out.recycle()
    }

    @Test
    fun maxLength14_andHighResolutionExport_render() {
        val t = "가나다라마바사아자차카타파하"
        assertEquals(14, t.length)
        for (f in listOf(fontPx, 96f)) {
            val b = LabelStickerRenderer.renderBitmap(t, palettes[4].second, f)!!
            assertEquals(ceil(LabelStickerRenderer.labelWidthPx(t, f)).toInt(), b.width)
            b.recycle()
        }
    }

    @Test
    fun invalidFontSize_rendersNothing() {
        assertNull(LabelStickerRenderer.renderBitmap("A", palettes[0].second, 0f))
        assertNull(LabelStickerRenderer.renderBitmap("A", palettes[0].second, Float.NaN))
    }

    @Test
    fun cancelledRender_propagatesCancellation() {
        var calls = 0
        try {
            LabelStickerRenderer.renderBitmap("SUMMER 2026", palettes[0].second, fontPx) {
                calls++
                if (calls == 2) throw CancellationException("취소")
            }
            fail("취소가 전달되지 않음")
        } catch (_: CancellationException) {
        }
        assertEquals(2, calls)
    }
}
