package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.postcardmemory.utils.PostcardImageExporter
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 159일차 무늬 중앙 배치. 반복 위치 계산과, 화면·저장 이미지가 실제로 그린 그림의 균형을 함께 본다.
 * (실기기 GPU 결과가 아니라 software NATIVE 결과다.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class MaskingTapePatternCenteringTest {

    // STOP 3 목업에서 확인한 9가지(길이 배율 × 굵기 배율). 기준 크기는 엽서의 132×40dp.
    private val sizes = listOf(
        "기본" to (132f to 40f), "짧게" to (66f to 40f), "길게" to (396f to 40f),
        "얇게" to (132f to 20f), "굵게" to (132f to 120f), "기존안 경계" to (134.4f to 40f),
        "중앙안 경계" to (126f to 40f), "짧고 굵게" to (66f to 120f), "길고 얇게" to (396f to 20f)
    )
    private val centered = listOf(
        MaskingTapePatternKind.GRID, MaskingTapePatternKind.DOT,
        MaskingTapePatternKind.STAR, MaskingTapePatternKind.HEART
    )

    @Test
    fun columnsAreSymmetricInsideTapeWithUnchangedPitch() {
        for ((name, s) in sizes) for (shifted in listOf(false, true)) {
            val (w, h) = s
            val xs = maskingTapeColumns(w, h, shifted)
            assertTrue("$name 비어 있지 않음", xs.isNotEmpty())
            xs.forEachIndexed { i, x ->
                assertEquals("$name 좌우 대칭", w - x, xs[xs.lastIndex - i], 0.01f)
                assertTrue("$name 테이프 안", x >= -0.01f && x <= w + 0.01f)
                if (i > 0) assertEquals("$name 간격 유지", h * 0.42f, x - xs[i - 1], 0.01f)
            }
            assertTrue("$name 끝까지 채움", xs.first() < h * 0.42f)
            if (!shifted) assertTrue("$name 가운데 무늬", xs.any { abs(it - w / 2f) < 0.01f })
        }
        assertEquals("경계에 걸린 양 끝이 함께 남음", 0f, maskingTapeColumns(84f, 100f, false).first(), 0.01f)
        assertEquals(3, maskingTapeColumns(84f, 100f, false).size)
        assertTrue(maskingTapeColumns(0f, 40f, false).isEmpty())
        assertTrue(maskingTapeColumns(40f, 0f, false).isEmpty())
    }

    @Test
    fun rowsAreCenteredForEveryKindAndHeartOnlyIsCorrected() {
        for (kind in centered) {
            val ys = buildList { forEachMaskingTapeRow(100f, kind) { _, y -> add(y) } }
            val center = if (kind == MaskingTapePatternKind.HEART) 49.42f else 50f
            assertEquals(listOf(center - 21f, center + 21f).toString(), center, (ys[0] + ys[1]) / 2f, 1e-3f)
            assertEquals(42f, ys[1] - ys[0], 1e-3f)
        }
    }

    private fun exporterPattern(kind: MaskingTapePatternKind, w: Float, h: Float, left: Float = 0f, top: Float = 0f): Bitmap {
        val m = PostcardImageExporter::class.java.getDeclaredMethod(
            "drawMaskingTapePatternOverlay", Canvas::class.java, RectF::class.java,
            java.lang.Long.TYPE, MaskingTapePatternKind::class.java
        ).apply { isAccessible = true }
        val b = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.translate(-left, -top)
        m.invoke(PostcardImageExporter, c, RectF(left, top, left + w, top + h), 0xFF335577L, kind)
        return b
    }

    private fun screenPattern(kind: MaskingTapePatternKind, w: Float, h: Float): Bitmap {
        val shapes = Class.forName("com.postcardmemory.ui.components.MaskingTapeShapesKt")
        val m = shapes.declaredMethods.single { it.name.startsWith("drawMaskingTapePattern") }.apply { isAccessible = true }
        val b = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(b.asImageBitmap()), Size(w, h)
        ) {
            val scope: DrawScope = this
            val args = m.parameterTypes.map { t ->
                when {
                    DrawScope::class.java.isAssignableFrom(t) -> scope
                    t == MaskingTapeItem::class.java -> MaskingTapeItem(
                        style = MaskingTapeStyle.CUSTOM, customBaseColorArgb = 0xFFFFFFFFL,
                        customPatternColorArgb = 0xFF335577L, customPatternKind = kind
                    )
                    else -> error("예상 밖 인자 $t")
                }
            }
            m.invoke(null, *args.toTypedArray())
        }
        return b
    }

    /** 검사 자체가 쏠림을 잡는지 확인: 예전처럼 8% 위로 치우친 그림이면 가운데 기준을 벗어난다. */
    @Test
    fun centeringCheckDetectsTheOldOffset() {
        val b = exporterPattern(MaskingTapePatternKind.DOT, 330f, 100f)
        val shifted = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        Canvas(shifted).drawBitmap(b, 0f, -8f, null)
        assertTrue(abs(rowCenter(shifted) - 0.5) > 0.05)
    }

    private fun alpha(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        .map { Color.alpha(it) }

    /** 위 절반·아래 절반 줄의 잉크 무게중심 평균(0~1). 줄마다 무늬 개수가 달라도 줄 위치만 본다. */
    private fun rowCenter(b: Bitmap): Double {
        val a = alpha(b)
        fun half(range: IntRange): Double {
            var sum = 0.0; var weighted = 0.0
            for (y in range) for (x in 0 until b.width) { val v = a[y * b.width + x]; sum += v; weighted += v * (y + 0.5) }
            return weighted / sum
        }
        return (half(0 until b.height / 2) + half(b.height / 2 until b.height)) / 2 / b.height
    }

    @Test
    fun drawnPatternIsVerticallyCenteredAndMirroredAtNineSizes() {
        for (kind in centered) for ((name, s) in sizes) {
            val w = Math.round(s.first * 5 / 2) * 2f; val h = s.second * 5
            val b = exporterPattern(kind, w, h)
            assertEquals("$kind $name 세로 가운데", 0.5, rowCenter(b), 0.004)
            val a = alpha(b)
            val diff = a.indices.count { i ->
                val x = i % b.width
                val mirror = b.width - 1 - x
                // 곡선 가장자리는 부분 픽셀 처리 방향 때문에 한 픽셀 안에서 달라질 수 있어 옆 픽셀까지 본다.
                (-1..1).none { d ->
                    val m = mirror + d
                    m in 0 until b.width && abs(a[i] - a[i - x + m]) <= 40
                }
            }
            assertTrue("$kind $name 좌우 대칭(다른 픽셀 $diff)", diff < a.size / 2000)
        }
    }

    @Test
    fun screenAndExportDrawTheSamePattern() {
        for (kind in MaskingTapePatternKind.entries) for ((name, s) in sizes) {
            val w = Math.round(s.first * 3).toFloat(); val h = s.second * 3
            val screen = alpha(screenPattern(kind, w, h))
            val export = alpha(exporterPattern(kind, w, h))
            val diff = screen.indices.count { abs(screen[it] - export[it]) > 3 }
            assertEquals("$kind $name 화면과 저장 이미지가 다른 픽셀", 0, diff)
            // 저장 이미지 안의 어느 자리에 붙어도 같은 배치.
            val moved = alpha(exporterPattern(kind, w, h, left = 512f, top = 256f))
            val movedDiff = export.indices.count { abs(export[it] - moved[it]) > 40 }
            assertEquals("$kind $name 자리를 옮겨도 같음(가장자리 부분 픽셀 오차 제외)", 0, movedDiff)
        }
    }

    @Test
    fun savedLineHasNoNewFieldAndKeepsEveryValue() {
        // 실제 저장 파일과 같은 13칸 줄. 배치 표시 같은 새 칸이 붙으면 실패한다.
        for (kind in MaskingTapePatternKind.entries) {
            val line = listOf(
                "old-id", "CUSTOM", "12.5", "-3.0", "1.25", "-17.0", "0.8", "NOTCHED_BOTH",
                "4294241502", "4287389440", kind.name, "~", "1.4"
            ).joinToString("\t")
            assertEquals(line, deserializeMaskingTapeItem(line)!!.serialize())
        }
    }
}
