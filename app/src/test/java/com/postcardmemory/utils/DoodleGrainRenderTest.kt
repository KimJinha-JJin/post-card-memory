package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 152일차 연필·색연필을 화면·저장 공용 렌더러(PostcardRenderSpec.drawDoodleStrokes)로
 * 실제 Android Canvas(Robolectric NATIVE)에 그려 확인한다. 소프트웨어 Canvas 기준이라
 * 기기 하드웨어 화면의 필터링·성능은 실기기 QA 항목으로 남는다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class DoodleGrainRenderTest {

    private val ivory = 0xFFFBF8EE.toInt()
    private val dark = 0xFF2E3236.toInt()

    private fun stroke(
        id: String,
        tool: DoodleTool,
        color: Long,
        points: List<DoodlePoint> = horizontal(0.5f),
        width: DoodleStrokeWidth = DoodleStrokeWidth.THICK
    ) = DoodleStroke(id = id, points = points, colorArgb = color, width = width, tool = tool)

    private fun horizontal(y: Float, from: Float = 0.2f, to: Float = 0.8f): List<DoodlePoint> =
        (0..60).map { DoodlePoint(from + (to - from) * it / 60f, y) }

    private fun render(strokes: List<DoodleStroke>, size: Int = 1024, background: Int = ivory): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        out.eraseColor(background)
        PostcardRenderSpec.drawDoodleStrokes(Canvas(out), strokes, size.toFloat())
        return out
    }

    private fun luma(c: Int) = 0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)

    /** 가로 획 중심선 근처 띠(화면 비율 좌표)의 픽셀들. */
    private fun band(bmp: Bitmap, y: Float, from: Float = 0.3f, to: Float = 0.7f, halfRows: Int = 4): List<Int> {
        val cy = (y * bmp.height).toInt()
        val out = ArrayList<Int>()
        for (yy in cy - halfRows..cy + halfRows) for (xx in (from * bmp.width).toInt() until (to * bmp.width).toInt()) out += bmp.getPixel(xx, yy)
        return out
    }

    private fun meanDarkening(pixels: List<Int>, background: Int) = pixels.map { luma(background) - luma(it) }.average()

    @Test
    fun coloredPencil_usesStoredInkColor_withPaperValleys() {
        val red = 0xFFB33A32L
        val px = band(render(listOf(stroke("r", DoodleTool.COLORED_PENCIL, red))), 0.5f)
        val tinted = px.count { Color.red(it) - Color.green(it) > 40 }
        val untouched = px.count { abs(luma(it) - luma(ivory)) < 4 }
        val wrongHue = px.count { Color.green(it) - Color.red(it) > 6 || Color.blue(it) - Color.red(it) > 6 }
        assertTrue("빨강이 묻은 칸 $tinted", tinted > px.size / 4)
        assertTrue("종이 골이 비어 있는 칸 $untouched", untouched > px.size / 50)
        assertEquals("빨강 획에 다른 색조가 섞이지 않음", 0, wrongHue)
    }

    @Test
    fun whiteColoredPencil_showsOnDarkPaper_andStaysFaintOnIvory() {
        val white = stroke("w", DoodleTool.COLORED_PENCIL, 0xFFFFFFFFL)
        val onDark = -meanDarkening(band(render(listOf(white), background = dark), 0.5f), dark)
        val onIvory = -meanDarkening(band(render(listOf(white), background = ivory), 0.5f), ivory)
        assertTrue("어두운 종이 위 흰색 밝기 증가 $onDark", onDark > 60)
        assertTrue("아이보리 위 흰색은 옅게 $onIvory", onIvory in 0.0..8.0)
        val greyed = band(render(listOf(white), background = dark), 0.5f).count { luma(it) < luma(dark) - 1 }
        assertEquals("흰색이 바탕보다 어둡게 만들지 않음", 0, greyed)
    }

    @Test
    fun pencil_isGraphiteAndNotOverlyDarkInOneStroke() {
        val g = PENCIL_GRAPHITE_ARGB.toInt()
        val px = band(render(listOf(stroke("p", DoodleTool.PENCIL, PENCIL_GRAPHITE_ARGB))), 0.5f)
        val full = luma(ivory) - luma(g)
        val ratio = meanDarkening(px, ivory) / full
        assertTrue("한 획 평균 농도(완전 흑연 대비) $ratio", ratio in 0.25..0.75)
        val maxDark = px.maxOf { luma(ivory) - luma(it) } / full
        assertTrue("두 패스 합이 완전 흑연을 넘지 않음 $maxDark", maxDark <= 1.0)
    }

    @Test
    fun oneStroke_overlappingItself_doesNotDarken() {
        // 같은 직선을 갔다가 되돌아오는 한 획은 한 번 그은 획과 같은 색이어야 한다.
        val there = horizontal(0.5f)
        val thereAndBack = there + there.reversed().drop(1)
        listOf(DoodleTool.PENCIL to PENCIL_GRAPHITE_ARGB, DoodleTool.COLORED_PENCIL to 0xFF30415FL).forEach { (tool, color) ->
            val once = meanDarkening(band(render(listOf(stroke("s", tool, color, there))), 0.5f), ivory)
            val twice = meanDarkening(band(render(listOf(stroke("s", tool, color, thereAndBack))), 0.5f), ivory)
            assertTrue("$tool 자기 겹침 $once → $twice", abs(once - twice) < 1.0)
        }
    }

    @Test
    fun separateStrokes_buildUpGradually() {
        listOf(DoodleTool.PENCIL to PENCIL_GRAPHITE_ARGB, DoodleTool.COLORED_PENCIL to 0xFF30415FL).forEach { (tool, color) ->
            val d = (1..4).map { count ->
                meanDarkening(band(render((1..count).map { stroke("layer-$it", tool, color) }), 0.5f), ivory)
            }
            assertTrue("$tool 덧그을수록 진해짐 $d", d[0] < d[1] && d[1] < d[2] && d[2] < d[3])
            assertTrue("$tool 두 번째 획이 한 번에 두 배 이상 진해지지 않음 $d", d[1] < d[0] * 2.0)
        }
    }

    @Test
    fun sameStroke_rendersIdentically_andIgnoresOtherStrokes() {
        val target = stroke("keep", DoodleTool.PENCIL, PENCIL_GRAPHITE_ARGB, horizontal(0.3f))
        val far = stroke("far", DoodleTool.COLORED_PENCIL, 0xFFB33A32L, horizontal(0.8f))
        val a = render(listOf(target))
        val b = render(listOf(target))
        val c = render(listOf(far, target))
        assertTrue("다시 그려도 같은 픽셀", a.sameAs(b))
        assertEquals("다른 획이 있어도 이 획 자리는 그대로", band(a, 0.3f), band(c, 0.3f))
    }

    @Test
    fun grain_staysAnchoredToPostcardAcrossOutputSizes() {
        // 2048 저장 크기와 1024 화면 크기에서 결의 위치·크기가 같아야 한다: 16칸 블록 평균
        // 농도가 두 해상도에서 강하게 같이 움직이는지(상관) 본다.
        val s = stroke("anchor", DoodleTool.COLORED_PENCIL, 0xFF30415FL, horizontal(0.5f, 0.1f, 0.9f))
        val big = render(listOf(s), 2048)
        val small = render(listOf(s), 1024)
        val block = 16
        val a = ArrayList<Double>()
        val b = ArrayList<Double>()
        for (bx in (0.15f * 1024).toInt() / block until (0.85f * 1024).toInt() / block) {
            var sa = 0.0
            var sb = 0.0
            for (dy in -6..5) for (dx in 0 until block) {
                val x = bx * block + dx
                val y = 512 + dy
                sb += luma(small.getPixel(x, y))
                sa += (luma(big.getPixel(2 * x, 2 * y)) + luma(big.getPixel(2 * x + 1, 2 * y)) +
                    luma(big.getPixel(2 * x, 2 * y + 1)) + luma(big.getPixel(2 * x + 1, 2 * y + 1))) / 4
            }
            a += sa
            b += sb
        }
        val ma = a.average()
        val mb = b.average()
        var num = 0.0
        var da = 0.0
        var db = 0.0
        for (i in a.indices) {
            num += (a[i] - ma) * (b[i] - mb)
            da += (a[i] - ma) * (a[i] - ma)
            db += (b[i] - mb) * (b[i] - mb)
        }
        val corr = num / Math.sqrt(da * db)
        assertTrue("해상도별 결 블록 상관 $corr", corr > 0.8)
        assertTrue("평균 농도 차 ${abs(ma - mb) / block / 12}", abs(ma - mb) / (block * 12) < 6.0)
    }

    @Test
    fun tileBitmaps_areBuiltOnceAndReused() {
        val first = DoodleGrainTexture.tile(DoodleGrainTexture.Kind.PENCIL)
        render((1..20).map { stroke("many-$it", DoodleTool.PENCIL, PENCIL_GRAPHITE_ARGB, horizontal(0.05f + it * 0.04f)) })
        render((1..20).map { stroke("many-c-$it", DoodleTool.COLORED_PENCIL, 0xFF365C4AL, horizontal(0.05f + it * 0.04f)) })
        assertSame(first, DoodleGrainTexture.tile(DoodleGrainTexture.Kind.PENCIL))
        assertTrue("타일은 종류당 하나 ${DoodleGrainTexture.cachedTileCount}", DoodleGrainTexture.cachedTileCount <= 2)
        assertEquals(Bitmap.Config.ALPHA_8, first.config)
        assertEquals(DoodleGrainTexture.TILE_SIZE, first.width)
    }

    @Test
    fun existingPen_isUnchangedBySolidInk() {
        // 회귀 보호: 펜은 질감 없이 저장 색 그대로(중심이 완전 불투명) 그려진다.
        val px = band(render(listOf(stroke("pen", DoodleTool.PEN, 0xFF252525L))), 0.5f, halfRows = 1)
        assertTrue(px.all { it == 0xFF252525.toInt() })
    }

    private fun abs(v: Double) = kotlin.math.abs(v)
}
