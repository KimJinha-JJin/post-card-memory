package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.postcardmemory.utils.PostcardRenderSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 158일차 글귀 크기 규칙과, 작성 창 미리보기가 엽서와 같은 그림인지(실제 Canvas). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class LetterWriteRulesTest {

    @Test
    fun currentSizeOption_onlyForCustomScale() {
        val steps = listOf("작게", "보통", "크게")
        for (scale in listOf(0.8f, 1f, 1.25f)) assertEquals(steps, letterScaleOptions(scale).map { it.label })
        for (scale in listOf(0.6f, 0.85f, 0.9f, 0.95f, 1.1f, 1.4f)) {
            assertEquals(listOf("지금 크기") + steps, letterScaleOptions(scale).map { it.label })
            assertEquals(scale, letterScaleOptions(scale).first().scale)
        }
    }

    @Test
    fun scale_changesOnlyWhenPicked() {
        assertEquals("글만 고치면 90% 그대로", 0.9f, letterScaleToSave(0.9f, null))
        assertEquals("골랐다가 되돌아오면 90% 그대로", 0.9f, letterScaleToSave(0.9f, 0.9f))
        assertEquals(1.25f, letterScaleToSave(0.9f, 1.25f))
    }

    @Test
    fun blankDraft_savesAsEmpty_otherwiseVerbatim() {
        assertEquals("", letterMessageToSave("  \n "))
        assertEquals("글\n둘째 줄", letterMessageToSave("글\n둘째 줄"))
    }

    @Test
    fun previewPanel_isPixelIdenticalToPostcard() {
        val size = PostcardRenderSpec.LOGICAL_SIZE.toInt()
        val background = 0xFFFFFBF7.toInt()
        val photo = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 140, 170)) }
        val long = "오늘은 바람이 좋아서 오래 걸었다. ".repeat(7).take(120)
        for (layout in listOf("STAMP", "POLAROID", "TAPED_FILM", "LETTER")) for (message in listOf("짧은 글", "첫 줄\n둘째 줄\n셋째 줄", long)) for (scale in listOf(0.8f, 0.9f, 1f, 1.25f)) {
            val card = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            PostcardRenderSpec.drawBaseContent(
                canvas = Canvas(card), sourceBitmap = photo, backgroundColorArgb = 0xFFFFFBF7L, backgroundPattern = "NONE",
                message = message, messageFont = "SERIF", layoutStyle = layout, capturedAt = 1_764_288_000_000L,
                dateFormat = "DOT", targetSize = size.toFloat(), messageTextScale = scale
            )
            val alone = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(background) }
            PostcardRenderSpec.drawMessagePanel(Canvas(alone), message, "SERIF", layout, scale)
            val panel = PostcardRenderSpec.messagePanelFor(layout)
            // 사진이 판 뒤에 걸치는 레이아웃에서는 바탕이 다를 수 있어 글자(짙은 잉크)만 비교한다.
            val left = panel.left.toInt(); val top = panel.top.toInt(); val w = panel.width().toInt(); val h = panel.height().toInt()
            val a = IntArray(w * h); val b = IntArray(w * h)
            card.getPixels(a, 0, w, left, top, w, h); alone.getPixels(b, 0, w, left, top, w, h)
            var ink = 0; var different = 0
            for (i in a.indices) {
                val dark = Color.red(b[i]) < 90
                if (dark) ink++
                if (dark && Color.red(a[i]) >= 110) different++
            }
            assertTrue("$layout 글자 있음", ink > 100)
            assertEquals("$layout $scale '${message.take(5)}' 글자 위치", 0, different)
            card.recycle(); alone.recycle()
        }
    }

    @Test
    fun previewPanel_doesNotDependOnPhotoAdjustments() {
        for (layout in listOf("STAMP", "POLAROID", "TAPED_FILM", "LETTER")) {
            assertEquals(
                PostcardRenderSpec.messagePanelFor(layout),
                PostcardRenderSpec.layoutFor(
                    layout, stampPhotoScale = 1.15f, polaroidPhotoScale = 0.8f, stampPhotoOffsetX = 40f, stampPhotoZoom = 1.5f
                ).messagePanel
            )
        }
    }

    @Test
    fun paperOutline_isStableAndStaysNearItsBounds() {
        val size = androidx.compose.ui.geometry.Size(272f, 192f)
        val first = letterOutline(size, 42, 11f, 0.9f).getBounds()
        assertEquals("볼 때마다 같은 종이", first, letterOutline(size, 42, 11f, 0.9f).getBounds())
        assertTrue(first.left > -1f && first.top > -1f && first.right < 273f && first.bottom < 193f)
        assertTrue(first.width > 270f && first.height > 190f)
    }
}
