package com.postcardmemory.utils

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import kotlin.math.atan2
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
        val width = DoodleStroke(
            points = listOf(DoodlePoint(0.5f, 0.5f)),
            colorArgb = 0xFFF2C94CL,
            width = DoodleStrokeWidth.MEDIUM,
            tool = DoodleTool.HIGHLIGHTER
        ).renderWidth
        // 한 점 펜촉: 길이 = 굵기, 두께 = 굵기×0.32, 151일차 +18° → 가로 폭 = 굵기×(sin18 + 0.32·cos18).
        val bounds = RectF()
        PostcardRenderSpec.highlighterNibPath(listOf(DoodlePoint(0.5f, 0.5f)), width).computeBounds(bounds, true)
        val expectedWidth = width * (SIN_18 + 0.32f * COS_18)
        val expectedHeight = width * (COS_18 + 0.32f * SIN_18)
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

    /**
     * 151일차: 펜촉이 `/` 방향(+18°)으로 기울었는지 실제 픽셀로 확인한다. 각도 부호가
     * 뒤집히면(예전 -30°처럼 `\`) 위쪽 끝이 왼쪽으로 가서 이 검사가 실패한다 —
     * 바운딩 박스는 좌우 대칭이라 방향을 구분하지 못한다.
     */
    @Test
    fun highlighter_day151NibLeansForwardSlash() {
        val out = Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        PostcardRenderSpec.drawDoodleStrokes(
            canvas = Canvas(out),
            strokes = listOf(
                DoodleStroke(
                    points = listOf(DoodlePoint(0.5f, 0.5f)),
                    colorArgb = 0xFF30415FL,
                    width = DoodleStrokeWidth.MEDIUM,
                    tool = DoodleTool.HIGHLIGHTER
                )
            )
        )
        // 보통 굵기 렌더 30×1.9×0.82 = 46.74: 긴 축 위쪽 끝 근처(오른쪽 위)는 칠해지고,
        // 좌우 거울 위치(왼쪽 위)는 펜촉 두께 밖이라 비어 있어야 한다.
        val upRight = out.getPixel(1024 + 6, 1024 - 20)
        val upLeft = out.getPixel(1024 - 7, 1024 - 20)
        out.recycle()
        assertTrue("오른쪽 위 칠해짐", Color.blue(upRight) < 230)
        assertNear(Color.WHITE, upLeft, "왼쪽 위 비어 있음")
    }

    /**
     * 151일차 승인 수치(+18°·82%)의 진행 방향별 획 두께. 획을 진행 방향이 가로가 되도록
     * 돌린 뒤 세로 폭을 잰다. 가로 밑줄이 가장 굵고 세로가 가장 얇으며, `\`가 `/`보다 굵다.
     */
    @Test
    fun highlighter_day151DirectionalThickness() {
        val renderWidth = DoodleStroke(
            points = listOf(DoodlePoint(0.5f, 0.5f)),
            colorArgb = 0xFFF2C94CL,
            width = DoodleStrokeWidth.MEDIUM,
            tool = DoodleTool.HIGHLIGHTER
        ).renderWidth
        assertEquals(30f * 1.9f * 0.82f, renderWidth, 0.001f)

        fun thickness(from: DoodlePoint, to: DoodlePoint): Float {
            val path = PostcardRenderSpec.highlighterNibPath(listOf(from, to), renderWidth)
            val angle = Math.toDegrees(atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())).toFloat()
            path.transform(Matrix().apply { setRotate(-angle) })
            val bounds = RectF()
            path.computeBounds(bounds, true)
            return bounds.height()
        }

        val horizontal = thickness(DoodlePoint(0.3f, 0.5f), DoodlePoint(0.7f, 0.5f))
        val vertical = thickness(DoodlePoint(0.5f, 0.3f), DoodlePoint(0.5f, 0.7f))
        val backslash = thickness(DoodlePoint(0.3f, 0.3f), DoodlePoint(0.7f, 0.7f))
        val slash = thickness(DoodlePoint(0.3f, 0.7f), DoodlePoint(0.7f, 0.3f))

        val diagonal = 0.70710677f
        assertEquals(renderWidth * (COS_18 + 0.32f * SIN_18), horizontal, 0.5f)
        assertEquals(renderWidth * (SIN_18 + 0.32f * COS_18), vertical, 0.5f)
        assertEquals(
            renderWidth * diagonal * ((SIN_18 + COS_18) + 0.32f * (COS_18 - SIN_18)),
            backslash,
            0.5f
        )
        assertEquals(
            renderWidth * diagonal * ((COS_18 - SIN_18) + 0.32f * (COS_18 + SIN_18)),
            slash,
            0.5f
        )
        assertTrue("가로 > `\\` > `/` > 세로", horizontal > backslash && backslash > slash && slash > vertical)
    }

    private companion object {
        const val SIN_18 = 0.309017f
        const val COS_18 = 0.95105652f
    }
}
