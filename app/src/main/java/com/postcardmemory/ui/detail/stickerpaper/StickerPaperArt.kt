package com.postcardmemory.ui.detail.stickerpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import coil.imageLoader
import coil.request.ImageRequest
import com.postcardmemory.ui.detail.PhotoStickerEdgeStyle
import com.postcardmemory.ui.detail.photoStickerPaperSpec
import com.postcardmemory.utils.PostcardImageExporter
import java.nio.ByteBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 인쇄면을 떼는 방향으로 돌려 곡면 계산에 넘긴다. */
internal fun stickerSurface(print: Bitmap, scale: Int): StickerPeelSurface {
    val size = StickerPeelGeometry.SPAN * scale
    val turned = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(turned).apply {
        translate(size / 2f, size / 2f)
        rotate(-Math.toDegrees(StickerPeelGeometry.ANGLE).toFloat())
        drawBitmap(
            print, null, RectF(-size / 2f, -size / 2f, size / 2f, size / 2f),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
    }
    return StickerPeelSurface(scale, IntArray(size * size).also { turned.getPixels(it, 0, size, 0, 0, size, size) })
        .also { turned.recycle() }
}

/** 사진 스티커 한 장의 겉모습 — 엽서에 붙은 뒤 편집 화면이 그리는 것과 같은 값들. */
internal data class PhotoStickerLook(
    val uri: Uri,
    val isBackgroundRemoved: Boolean,
    val rotationDegrees: Float,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val edgeStyle: PhotoStickerEdgeStyle = PhotoStickerEdgeStyle.DEFAULT,
    val edgeSeed: Long = 0L
)

/**
 * 휘는 사진 스티커 한 장. 스티커 칸(정사각형) 한 변을 [CELL] 단위로 두어, 어느 각도로 돌려도
 * 곡면 계산 범위(한 변 160) 안에 들어온다. 좌표는 칸 중심이 원점이다.
 */
internal class StickerPaperArt private constructor(
    private val print: Bitmap,
    /** 떼어 낸 자리에 남는 이형지(떼기에서만). */
    private val liner: Bitmap?,
    scale: Int
) {
    val surface = stickerSurface(print, scale)
    val peelSpan = StickerPeelSpan.of(surface)
    val attachSpan = StickerAttachSpan.of(surface)
    private val face = Bitmap.createBitmap(surface.size, surface.size, Bitmap.Config.ARGB_8888)
    private val shade =
        Bitmap.createBitmap(StickerPeelSurface.SHADE_SIZE, StickerPeelSurface.SHADE_SIZE, Bitmap.Config.ALPHA_8)
    private val shadeBuffer = ByteBuffer.allocate(shade.rowBytes * StickerPeelSurface.SHADE_SIZE)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = Color.rgb(55, 35, 18) }
    private val fixed = Path()
    private var foldedKey: Any? = null

    private fun fold(key: Any, bend: StickerBend, overlap: Double) {
        if (key == foldedKey) return
        foldedKey = key
        surface.fold(bend)
        val from = surface.firstRow
        face.setPixels(surface.face, from * surface.size, surface.size, 0, from, surface.size, surface.lastRow - from + 1)
        shadeBuffer.rewind()
        for (row in 0 until StickerPeelSurface.SHADE_SIZE) {
            shadeBuffer.position(row * shade.rowBytes)
            shadeBuffer.put(surface.shade, row * StickerPeelSurface.SHADE_SIZE, StickerPeelSurface.SHADE_SIZE)
        }
        shadeBuffer.rewind()
        shade.copyPixelsFromBuffer(shadeBuffer)
        fixed.rewind()
        fixed.moveTo(-HALF, -HALF)
        for (v in -StickerPeelGeometry.HALF..StickerPeelGeometry.HALF step 2) {
            fixed.lineTo((bend.root(v.toDouble()) + overlap).toFloat(), v.toFloat())
        }
        fixed.lineTo(-HALF, HALF)
        fixed.close()
    }

    private fun drawFolded(canvas: Canvas, showFixed: Boolean) {
        canvas.save()
        canvas.rotate(ANGLE_DEG)
        canvas.drawBitmap(shade, null, SHADE, shadePaint)
        if (showFixed) {
            canvas.save()
            canvas.clipPath(fixed)
            canvas.rotate(-ANGLE_DEG)
            canvas.drawBitmap(print, null, SPAN, smooth)
            canvas.restore()
        }
        canvas.drawBitmap(face, null, SPAN, smooth)
        canvas.restore()
    }

    /** 이형지에서 떼는 중. 캔버스 원점은 칸 중심, 1 = 1단위. */
    fun drawPeel(canvas: Canvas, progress: Double, lean: Double) {
        liner?.let { canvas.drawBitmap(it, null, SPAN, smooth) }
        fold(Triple("peel", progress, lean), StickerPeelBend(progress, lean, peelSpan), SEAM_OVERLAP)
        drawFolded(canvas, showFixed = true)
    }

    /** 엽서에 쓸어 붙이는 중. 다 붙으면 붙은 스티커와 똑같은 평평한 그림이다. */
    fun drawAttach(canvas: Canvas, contact: Double, hover: Double) {
        if (contact == 1.0) {
            canvas.drawBitmap(print, null, SPAN, smooth)
            return
        }
        fold(Triple("attach", contact, hover), StickerAttachBend(contact, hover, attachSpan), SEAM_OVERLAP)
        drawFolded(canvas, showFixed = hover == 0.0)
    }

    companion object {
        /** 스티커 칸 한 변. 대각선까지 돌려도 ±63 안이라 곡면·그림자 범위를 넘지 않는다. */
        const val CELL = 88f
        private const val HALF = StickerPeelGeometry.HALF.toFloat()
        private const val SEAM_OVERLAP = .6
        private const val MAX_CELL_PX = 800f
        private val ANGLE_DEG = Math.toDegrees(StickerPeelGeometry.ANGLE).toFloat()
        private val SPAN = RectF(-HALF, -HALF, HALF, HALF)
        private val SHADE =
            (HALF + StickerPeelSurface.SHADE_PAD.toFloat() / StickerPeelSurface.SHADE_SCALE).let { RectF(-it, -it, it, it) }

        private val LINER_PAPER = Color.rgb(246, 240, 226)
        private val LINER_HOLE = Color.rgb(235, 227, 211)
        private val CUT_LINE = Color.rgb(142, 124, 100)
        private const val LINER_PHOTO_ALPHA = 46

        /** 붙은 스티커를 화면(DetailScreen)이 그리는 순서 그대로 그린다. [cell]은 회전 전 칸. */
        fun paintSticker(canvas: Canvas, bitmap: Bitmap, look: PhotoStickerLook, cell: RectF, cornerRadiusPx: Float) {
            val spec = if (look.isBackgroundRemoved) null else photoStickerPaperSpec(look.edgeStyle, look.edgeSeed)
            canvas.save()
            if (!look.isBackgroundRemoved && spec == null) {
                // 기본 모양은 둥근 칸이 돌지 않고 그 안의 사진만 돈다
                canvas.clipPath(Path().apply { addRoundRect(cell, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW) })
            }
            canvas.rotate(look.rotationDegrees, cell.centerX(), cell.centerY())
            canvas.scale(
                if (look.flipHorizontal) -1f else 1f, if (look.flipVertical) -1f else 1f,
                cell.centerX(), cell.centerY()
            )
            when {
                look.isBackgroundRemoved -> PostcardImageExporter.drawFitCenteredBitmap(canvas, bitmap, cell)
                spec != null -> PostcardImageExporter.drawPaperStyledSticker(
                    canvas, bitmap, cell, spec, look.flipHorizontal, look.flipVertical
                )
                else -> PostcardImageExporter.drawCenterCroppedBitmap(canvas, bitmap, cell)
            }
            canvas.restore()
        }

        /**
         * 이형지: 사진이 있던 자리는 배경이 옅게 비치는 종이가 되고, 누끼 가장자리를 따라 칼선이 난다.
         * 배경제거 결과는 원본과 같은 크기라 두 그림을 같은 칸에 맞추면 윤곽이 겹친다.
         */
        fun paintLiner(canvas: Canvas, original: Bitmap, cutout: Bitmap, look: PhotoStickerLook, cell: RectF, cutLinePx: Float) {
            val fit = min(cell.width() / original.width, cell.height() / original.height)
            val sheet = RectF(
                cell.centerX() - original.width * fit / 2f, cell.centerY() - original.height * fit / 2f,
                cell.centerX() + original.width * fit / 2f, cell.centerY() + original.height * fit / 2f
            )
            val flags = Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG
            fun tint(color: Int) = Paint(flags).apply { colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN) }
            canvas.save()
            canvas.rotate(look.rotationDegrees, cell.centerX(), cell.centerY())
            canvas.scale(
                if (look.flipHorizontal) -1f else 1f, if (look.flipVertical) -1f else 1f,
                cell.centerX(), cell.centerY()
            )
            canvas.drawRect(sheet, Paint(flags).apply { color = LINER_PAPER })
            canvas.drawBitmap(original, null, sheet, Paint(flags).apply { alpha = LINER_PHOTO_ALPHA })
            val line = tint(CUT_LINE)
            for (i in 0 until 12) {
                val angle = Math.PI * 2 * i / 12
                val moved = RectF(sheet).apply { offset((cos(angle) * cutLinePx).toFloat(), (sin(angle) * cutLinePx).toFloat()) }
                canvas.drawBitmap(cutout, null, moved, line)
            }
            canvas.drawBitmap(cutout, null, sheet, tint(LINER_HOLE))
            canvas.restore()
        }

        private fun cellPx(sidePx: Float) = sidePx.coerceIn(1f, MAX_CELL_PX)

        private fun spanBitmap(cellPx: Float, draw: (Canvas, RectF) -> Unit): Bitmap {
            val size = (cellPx * StickerPeelGeometry.SPAN / CELL).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val half = cellPx / 2
            draw(Canvas(bitmap), RectF(size / 2f - half, size / 2f - half, size / 2f + half, size / 2f + half))
            return bitmap
        }

        /** 큰 스티커는 들린 종이도 더 촘촘히 계산한다. */
        private fun surfaceScale(sidePx: Float) = if (sidePx > 420f) 6 else 4

        fun forAttach(sticker: Bitmap, look: PhotoStickerLook, sidePx: Float, cornerRadiusPx: Float): StickerPaperArt {
            val cell = cellPx(sidePx)
            val print = spanBitmap(cell) { canvas, rect ->
                paintSticker(canvas, sticker, look, rect, cornerRadiusPx * cell / sidePx)
            }
            return StickerPaperArt(print, null, surfaceScale(sidePx))
        }

        fun forPeel(original: Bitmap, cutout: Bitmap, look: PhotoStickerLook, sidePx: Float): StickerPaperArt {
            val cell = cellPx(sidePx)
            val print = spanBitmap(cell) { canvas, rect -> paintSticker(canvas, cutout, look, rect, 0f) }
            val liner = spanBitmap(cell) { canvas, rect ->
                paintLiner(canvas, original, cutout, look, rect, max(1f, cell * .0045f))
            }
            return StickerPaperArt(print, liner, surfaceScale(sidePx))
        }

        /** 화면의 AsyncImage와 같은 로더로 읽는다(사진 방향 보정 포함). 읽기만 한다. */
        private suspend fun read(context: Context, uri: Uri, sidePx: Float): Bitmap? {
            val request = ImageRequest.Builder(context)
                .data(uri)
                .size((cellPx(sidePx) * 1.5f).roundToInt().coerceAtLeast(64))
                .allowHardware(false)
                .build()
            return (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
        }

        /** 준비하지 못하면 null — 부르는 쪽은 연출 없이 바로 붙이거나 떼기를 건너뛴다. */
        suspend fun loadForAttach(context: Context, look: PhotoStickerLook, sidePx: Float, cornerRadiusPx: Float) =
            prepared { read(context, look.uri, sidePx)?.let { forAttach(it, look, sidePx, cornerRadiusPx) } }

        suspend fun loadForPeel(context: Context, original: Uri, look: PhotoStickerLook, sidePx: Float) =
            prepared {
                val photo = read(context, original, sidePx)
                val cutout = read(context, look.uri, sidePx)
                if (photo == null || cutout == null) null else forPeel(photo, cutout, look, sidePx)
            }

        private suspend fun prepared(make: suspend () -> StickerPaperArt?): StickerPaperArt? =
            withContext(Dispatchers.Default) {
                try {
                    make()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                } catch (_: OutOfMemoryError) {
                    null
                }
            }
    }
}
