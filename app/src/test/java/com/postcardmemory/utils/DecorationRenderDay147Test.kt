package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 147일차 D: 승인된 엽서 결과물 디자인(글귀 A·날짜 B·낙서/점선 곡선 보간·형광펜 사각 펜촉)을
 * 화면·저장 공용 렌더러(PostcardRenderSpec)에서 실제 Android Canvas로 그려 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class DecorationRenderDay147Test {

    private val lightBackground = 0xFFFFFBF7L
    private val darkBackground = 0xFF2E2638L

    private fun assertNear(expected: Int, actual: Int, label: String, tolerance: Int = 3) {
        val diff = maxOf(
            kotlin.math.abs(Color.red(expected) - Color.red(actual)),
            kotlin.math.abs(Color.green(expected) - Color.green(actual)),
            kotlin.math.abs(Color.blue(expected) - Color.blue(actual))
        )
        assertTrue("$label: 기대 #${Integer.toHexString(expected)} 실제 #${Integer.toHexString(actual)}", diff <= tolerance)
    }

    private fun renderBase(background: Long): Bitmap {
        val size = PostcardRenderSpec.OUTPUT_SIZE
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val photo = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 140, 170)) }
        PostcardRenderSpec.drawBaseContent(
            canvas = Canvas(out),
            sourceBitmap = photo,
            backgroundColorArgb = background,
            backgroundPattern = "NONE",
            message = "오늘도 고마웠어",
            messageFont = "SERIF",
            layoutStyle = "STAMP",
            capturedAt = 1_764_288_000_000L,
            dateFormat = "DOT"
        )
        photo.recycle()
        return out
    }

    @Test
    fun messagePanel_usesRadius8AndFaintContactShadow() {
        val out = renderBase(lightBackground)
        val panelColor = Color.argb(222, 255, 252, 247)
        // 우표 레이아웃 글귀 판 (220,1505)–(1828,1748). 반경 8이면 모서리에서 3px 안쪽은 판 안이다(반경 34면 바깥).
        val cornerPixel = out.getPixel(223, 1508)
        val composite = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(lightBackground.toInt())
            Canvas(this).drawColor(panelColor)
        }.getPixel(0, 0)
        assertNear(composite, cornerPixel, "반경 8 모서리 안쪽")
        // 옛 그림자(+12,+14 · 알파 55)가 덮던 판 오른쪽 6~12px은 이제 엽서 바탕 그대로다.
        assertNear(lightBackground.toInt(), out.getPixel(1828 + 8, 1600), "판 오른쪽 옛 그림자 자리", tolerance = 1)
        // 새 그림자(+4,+8 · 알파 18)는 판 오른쪽 1~3px에 아주 옅게만 남는다.
        val shadow = out.getPixel(1828 + 2, 1600)
        val dimming = Color.red(lightBackground.toInt()) - Color.red(shadow)
        assertTrue("옅은 접촉 그림자 존재·과하지 않음: $dimming", dimming in 1..20)
        out.recycle()
    }

    @Test
    fun datePanel_hasNoWhitePlate_andPrintInkFollowsBackground() {
        val out = renderBase(darkBackground)
        // 날짜 판 (544,1846)–(1504,1932): 글자 없는 왼쪽 끝은 판 없이 엽서 바탕 그대로.
        assertNear(darkBackground.toInt(), out.getPixel(560, 1889), "날짜 칸 왼쪽 끝(판 없음)", tolerance = 1)
        out.recycle()

        assertEquals(Color.rgb(0x46, 0x39, 0x2E), PostcardRenderSpec.datePrintInk(lightBackground))
        assertEquals(Color.rgb(0xEF, 0xE4, 0xD2), PostcardRenderSpec.datePrintInk(darkBackground))
    }

    @Test
    fun penPath_curvesThroughStoredPoints_withoutSharpCorner() {
        val points = listOf(DoodlePoint(0.2f, 0.2f), DoodlePoint(0.5f, 0.2f), DoodlePoint(0.5f, 0.5f))
        val out = Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        PostcardRenderSpec.drawDoodleStrokes(
            canvas = Canvas(out),
            strokes = listOf(
                DoodleStroke(points = points, colorArgb = 0xFF30415FL, width = DoodleStrokeWidth.THIN)
            )
        )
        // 첫 점·끝 점은 그대로 지난다.
        assertNear(Color.rgb(0x30, 0x41, 0x5F), out.getPixel(410, 410), "첫 점")
        assertNear(Color.rgb(0x30, 0x41, 0x5F), out.getPixel(1024, 1023), "끝 점")
        // 직선 연결이면 칠해졌을 꺾인 모서리(1024,410)는 곡선이 안쪽으로 지나가 비어 있다.
        assertNear(Color.WHITE, out.getPixel(1024, 410), "꺾인 모서리")
        out.recycle()
    }

    @Test
    fun highlighter_slantedNib_andNoSelfDarkeningWithinStroke() {
        val width = DoodleStrokeWidth.MEDIUM.logicalWidth * HIGHLIGHTER_WIDTH_MULTIPLIER
        // 한 점 펜촉: 길이 = 굵기, 두께 = 굵기×0.32, -30° → 가로 폭 = 굵기×(sin30 + 0.32·cos30).
        val bounds = RectF()
        PostcardRenderSpec.highlighterNibPath(listOf(DoodlePoint(0.5f, 0.5f)), width).computeBounds(bounds, true)
        val expectedWidth = width * (0.5f + 0.32f * 0.8660254f)
        val expectedHeight = width * (0.8660254f + 0.32f * 0.5f)
        assertEquals(expectedWidth, bounds.width(), 0.5f)
        assertEquals(expectedHeight, bounds.height(), 0.5f)

        // 같은 자리를 오가는 한 획: 겹친 곳도 한 번 칠한 농도와 같다.
        val back = listOf(DoodlePoint(0.3f, 0.5f), DoodlePoint(0.7f, 0.5f), DoodlePoint(0.3f, 0.5f), DoodlePoint(0.5f, 0.5f))
        val once = listOf(DoodlePoint(0.3f, 0.5f), DoodlePoint(0.7f, 0.5f))
        fun render(points: List<DoodlePoint>): Int {
            val out = Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
            PostcardRenderSpec.drawDoodleStrokes(
                canvas = Canvas(out),
                strokes = listOf(
                    DoodleStroke(points = points, colorArgb = 0xFFF2C94CL, width = DoodleStrokeWidth.MEDIUM, tool = DoodleTool.HIGHLIGHTER)
                )
            )
            return out.getPixel(1024, 1024).also { out.recycle() }
        }
        val single = render(once)
        assertNear(single, render(back), "한 획 안 겹침", tolerance = 1)
        assertTrue("형광펜이 칠해짐", Color.blue(single) < 230)
    }
}
