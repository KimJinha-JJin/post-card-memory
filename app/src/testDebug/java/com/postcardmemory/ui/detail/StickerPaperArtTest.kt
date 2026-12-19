package com.postcardmemory.ui.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import com.postcardmemory.ui.detail.stickerpaper.PhotoStickerLook
import com.postcardmemory.ui.detail.stickerpaper.StickerAttachSession
import com.postcardmemory.ui.detail.stickerpaper.StickerPaperArt
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelGeometry
import com.postcardmemory.ui.detail.stickerpaper.StickerPeelSession
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 166일차: 크기·모양이 제각각인 실제 사진 스티커가 종이처럼 떼어지고 붙는지 실제 Android 그리기로 본다.
 * 눈으로 볼 장면은 build/reports/sticker-paper-day166/에 남긴다(커밋 대상 아님). 손맛은 확인하지 못한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerPaperArtTest {
    private val out = File(if (File("src/main").exists()) "." else "app", "build/reports/sticker-paper-day166").apply { mkdirs() }
    private val uri = Uri.parse("file:///none")
    private val side = 337f

    private fun bitmap(w: Int, h: Int, draw: (Canvas) -> Unit) =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    /** 하늘·들판 앞의 컵 사진과 그 누끼(같은 크기). */
    private fun cup(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(180f, 0f, 420f, 0f, Color.rgb(214, 92, 74), Color.rgb(150, 44, 40), Shader.TileMode.CLAMP)
        canvas.drawPath(Path().apply { moveTo(190f, 260f); lineTo(410f, 260f); lineTo(380f, 600f); lineTo(220f, 600f); close() }, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 34f; paint.color = Color.rgb(176, 60, 52)
        canvas.drawOval(RectF(360f, 320f, 490f, 480f), paint)
        paint.style = Paint.Style.FILL; paint.color = Color.rgb(250, 240, 220)
        canvas.drawOval(RectF(190f, 230f, 410f, 290f), paint)
    }

    private val photo = bitmap(600, 800) {
        it.drawColor(Color.rgb(132, 176, 204))
        it.drawRect(0f, 520f, 600f, 800f, Paint().apply { color = Color.rgb(120, 150, 92) })
        cup(it)
    }
    private val cutout = bitmap(600, 800, ::cup)

    private fun scene(draw: (Canvas) -> Unit) = bitmap(700, 700) {
        it.drawColor(Color.rgb(238, 226, 206))
        it.translate(350f, 350f)
        it.scale(side / StickerPaperArt.CELL, side / StickerPaperArt.CELL)
        draw(it)
    }

    private fun Bitmap.save(name: String) =
        also { b -> File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    private fun Bitmap.all() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private fun peel(rotation: Float = 0f) =
        StickerPaperArt.forPeel(photo, cutout, PhotoStickerLook(uri, true, rotation), side)

    private fun attach(look: PhotoStickerLook) =
        StickerPaperArt.forAttach(if (look.isBackgroundRemoved) cutout else photo, look, side, 45f)

    @Test
    fun cutoutSitsExactlyOnItsCutLine_andLeavesTheReleasePaperBehind() {
        for (rotation in listOf(0f, 25f)) {
            val art = peel(rotation)
            for (p in listOf(0.055, .3, .6, 1.0)) scene { art.drawPeel(it, p, 0.0) }.save("peel-r${rotation.toInt()}-$p")
        }
        val art = peel()
        val rest = scene { art.drawPeel(it, 0.0, 0.0) }
        val gone = scene { art.drawPeel(it, 1.0, 0.0) }
        // 컵 가운데: 떼기 전에는 컵, 뗀 뒤에는 이형지
        val cupRed = rest.getPixel(350, 380)
        assertTrue(Color.red(cupRed) > Color.green(cupRed) + 40)
        val hole = gone.getPixel(350, 420)
        assertTrue("뗀 자리는 종이색", Color.red(hole) - Color.blue(hole) in 5..60 && Color.green(hole) > 120)
    }

    @Test
    fun everyLookEndsAsTheFlatSticker_withoutAJump() {
        val looks = mapOf(
            "cutout" to PhotoStickerLook(uri, true, 20f, flipHorizontal = true),
            "photo" to PhotoStickerLook(uri, false, 0f),
            "photo-turned" to PhotoStickerLook(uri, false, 30f),
            "polaroid" to PhotoStickerLook(uri, false, -12f, edgeStyle = PhotoStickerEdgeStyle.POLAROID),
            "torn" to PhotoStickerLook(uri, false, 45f, edgeStyle = PhotoStickerEdgeStyle.TORN, edgeSeed = 7L)
        )
        for ((name, look) in looks) {
            val art = attach(look)
            val flat = scene { StickerPaperArt.paintSticker(it, if (look.isBackgroundRemoved) cutout else photo, look, RectF(-44f, -44f, 44f, 44f), 45f * 88f / side) }
            val done = scene { art.drawAttach(it, 1.0, 0.0) }.save("attach-$name-done")
            scene { art.drawAttach(it, 0.0, 1.0) }.save("attach-$name-hover")
            scene { art.drawAttach(it, .45, 0.0) }.save("attach-$name-half")
            val a = flat.all(); val b = done.all()
            val mean = a.indices.sumOf { i -> listOf(0, 8, 16).sumOf { kotlin.math.abs((a[i] shr it and 255) - (b[i] shr it and 255)) } } / (a.size * 3.0)
            assertTrue("$name 평균 차 $mean", mean < 1.0)
        }
    }

    @Test
    fun attachedPartIsAlreadyInItsFinalPlace() {
        val art = attach(PhotoStickerLook(uri, false, 0f))
        val done = scene { art.drawAttach(it, 1.0, 0.0) }.all()
        for (c in listOf(.3, .5, .8)) {
            val now = scene { art.drawAttach(it, c, 0.0) }.all()
            var compared = 0
            for (py in 0 until 700 step 3) for (px in 0 until 700 step 3) {
                val x = (px + .5 - 350) * StickerPaperArt.CELL / side
                val y = (py + .5 - 350) * StickerPaperArt.CELL / side
                if (kotlin.math.abs(x) > 42 || kotlin.math.abs(y) > 42) continue
                val root = art.attachSpan.let {
                    com.postcardmemory.ui.detail.stickerpaper.StickerAttachGeometry.root(c, StickerPeelGeometry.acrossPeel(x, y), it)
                }
                if (StickerPeelGeometry.alongPeel(x, y) > root - 1) continue
                assertEquals("c=$c ($px,$py)", done[py * 700 + px], now[py * 700 + px])
                compared++
            }
            assertTrue("$c: $compared", compared > 300)
        }
    }

    @Test
    fun everySizeCanBePeeledAndAttachedFromEndToEnd() {
        val small = bitmap(600, 800) { it.drawCircle(300f, 400f, 60f, Paint().apply { color = Color.RED }) }
        for (sticker in listOf(cutout, small)) {
            val art = StickerPaperArt.forAttach(sticker, PhotoStickerLook(uri, true, 0f), side, 0f)
            val surface = art.surface
            art.drawAttach(Canvas(bitmap(10, 10) {}), .999, 0.0)
            assertTrue("다 붙을 무렵 들린 종이가 없다", surface.face.all { it == 0 })
            val attach = StickerAttachSession(art.attachSpan)
            assertTrue(attach.press(1, 0.0, 0.0, true))
            val d = art.attachSpan.travel
            attach.drag(1, d * StickerPeelGeometry.COS, d * StickerPeelGeometry.SIN)
            var n = 0
            while (attach.advance(16.0)) check(++n < 500)
            assertTrue(attach.complete)
            val peel = StickerPeelSession(art.peelSpan)
            val u = art.surface.alongMax - 2
            assertTrue(peel.press(1, u * StickerPeelGeometry.COS, u * StickerPeelGeometry.SIN, true))
            peel.drag(1, (u - d) * StickerPeelGeometry.COS, (u - d) * StickerPeelGeometry.SIN)
            while (peel.advance(16.0)) check(++n < 1000)
            assertTrue(peel.complete)
        }
    }
}
