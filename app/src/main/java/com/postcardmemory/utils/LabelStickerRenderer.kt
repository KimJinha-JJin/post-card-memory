package com.postcardmemory.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.postcardmemory.ui.detail.LABEL_STICKER_CUT_BAND_RATIO
import com.postcardmemory.ui.detail.LABEL_STICKER_LETTER_SPACING_EM
import com.postcardmemory.ui.detail.LABEL_STICKER_SHEEN_Y_RATIO
import com.postcardmemory.ui.detail.LabelTapePalette
import com.postcardmemory.ui.detail.labelStickerHeightPx
import com.postcardmemory.ui.detail.labelStickerWidthPx
import com.postcardmemory.ui.detail.scaleLabelTapeRgb
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 라벨 스티커를 실제로 그리는 단 하나의 경로. 미리보기(Compose의
 * LabelStickerContent)와 저장 이미지(PostcardImageExporter)가 둘 다 이
 * object의 [labelWidthPx]/[draw]를 호출하므로, 마스킹테이프·텍스트
 * 스티커처럼 "같은 절차를 두 군데에 각각 옮겨 적는" 방식이 아니라 계산식
 * 자체가 하나뿐이다 — 화면과 공유 결과가 어긋날 여지가 구조적으로 없다.
 *
 * android.graphics만 쓰고 Compose에 의존하지 않아 두 호출자 모두에서
 * 그대로 쓸 수 있다.
 *
 * 149일차 C4: 글자 재질은 [LabelMaterialShading]의 픽셀 계산이라, 라벨 한 장을
 * [renderBitmap]으로 비트맵에 그려 쓴다. 화면은 그 비트맵을 기억해 이동·회전 때
 * 재사용하고, 저장은 저장 해상도로 새로 그린다(화면 비트맵을 키워 쓰지 않는다).
 * 빛은 라벨 좌표계에 고정이라 회전·위치는 비트맵 내용에 영향이 없다.
 */
object LabelStickerRenderer {

    /**
     * 기계식 라벨 느낌을 내는 고정 스타일. 새 폰트 파일을 들여오지 않고
     * 시스템 MONOSPACE BOLD + 벌어진 자간만으로, 세리프 계열인 텍스트
     * 스티커(TextStickerContent)와 분명히 다른 글자꼴을 만든다.
     */
    fun createTextPaint(fontSizePx: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = fontSizePx
            letterSpacing = LABEL_STICKER_LETTER_SPACING_EM
            textAlign = Paint.Align.LEFT
            style = Paint.Style.FILL
        }

    /** 문구 길이에 따라 자동으로 정해지는 테이프 가로 길이. */
    fun labelWidthPx(
        text: String,
        fontSizePx: Float,
        textPaint: Paint = createTextPaint(fontSizePx)
    ): Float =
        labelStickerWidthPx(
            measuredTextWidthPx = textPaint.measureText(text),
            fontSizePx = fontSizePx
        )

    /** 테이프 세로 두께. 문구와 무관하게 고정이라 Paint가 필요 없다. */
    fun labelHeightPx(fontSizePx: Float): Float =
        labelStickerHeightPx(fontSizePx)

    /**
     * (left, top)을 좌상단으로 라벨 한 조각을 그린다. 회전은 호출자가
     * canvas.rotate로 감싸서 처리한다(오브젝트마다 회전 중심 기준이 달라
     * 여기서 정하지 않는다).
     */
    fun draw(
        canvas: Canvas,
        text: String,
        palette: LabelTapePalette,
        fontSizePx: Float,
        left: Float,
        top: Float,
        textPaint: Paint = createTextPaint(fontSizePx)
    ) {
        // 저장 이미지 경로: 이 해상도(fontSizePx)로 재질 비트맵을 새로 만들어
        // 양선형 보간으로 붙인 뒤 바로 해제한다. 회전된 canvas에서도 보간된다.
        val bitmap = renderBitmap(text, palette, fontSizePx, textPaint) ?: return
        try {
            canvas.drawBitmap(bitmap, left, top, bitmapPaint())
        } finally {
            bitmap.recycle()
        }
    }

    /** 재질 비트맵을 붙일 때 쓰는 보간 Paint(회전·소수 위치에서 계단이 생기지 않게). */
    fun bitmapPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /**
     * 라벨 한 장을 재질까지 계산해 새 ARGB_8888 비트맵으로 돌려준다. 크기는
     * [labelWidthPx]·[labelHeightPx]를 올림한 값이고, 테이프는 (0,0)에서 시작한다
     * (올림으로 생긴 가장자리 1px 미만은 투명). 호출자가 비트맵 수명을 책임진다.
     *
     * @param checkpoint 계산 도중 주기적으로 불린다. 취소 예외를 던지면 즉시 멈추고
     *   만들던 비트맵은 여기서 해제된다.
     */
    fun renderBitmap(
        text: String,
        palette: LabelTapePalette,
        fontSizePx: Float,
        textPaint: Paint = createTextPaint(fontSizePx),
        checkpoint: () -> Unit = {}
    ): Bitmap? {
        if (fontSizePx <= 0f || !fontSizePx.isFinite()) return null

        val width = labelWidthPx(text, fontSizePx, textPaint)
        val height = labelHeightPx(fontSizePx)
        val bitmapWidth = ceil(width).toInt().coerceAtLeast(1)
        val bitmapHeight = ceil(height).toInt().coerceAtLeast(1)
        val bounds = RectF(0f, 0f, width, height)

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            drawTapeSurface(Canvas(bitmap), bounds, palette, fontSizePx)
            checkpoint()

            val mask = textMask(text, bounds, bitmapWidth, bitmapHeight, textPaint)
            checkpoint()

            val pixels = IntArray(bitmapWidth * bitmapHeight)
            bitmap.getPixels(pixels, 0, bitmapWidth, 0, 0, bitmapWidth, bitmapHeight)
            LabelMaterialShading.shade(
                pixels = pixels,
                mask = mask,
                w = bitmapWidth,
                h = bitmapHeight,
                pxPerEm = fontSizePx.toDouble(),
                textArgb = palette.textColorArgb.toInt(),
                checkpoint = checkpoint
            )
            bitmap.setPixels(pixels, 0, bitmapWidth, 0, 0, bitmapWidth, bitmapHeight)
            return bitmap
        } catch (t: Throwable) {
            bitmap.recycle()
            throw t
        }
    }

    /**
     * 재질 비트맵이 준비되기 전 잠깐 쓰는 가벼운 임시 표시: 같은 직각 테이프 면
     * (벡터, 재질 비트맵과 같은 그라데이션·유광띠·단면) 위에 평평한 문자색 글자.
     * 위치·크기·글자 배치는 최종 비트맵과 같다. 최종 표현은 실기기 QA에서 정한다.
     */
    fun drawProvisional(
        canvas: Canvas,
        text: String,
        palette: LabelTapePalette,
        fontSizePx: Float,
        left: Float,
        top: Float,
        textPaint: Paint = createTextPaint(fontSizePx)
    ) {
        if (fontSizePx <= 0f) return
        val bounds = RectF(
            left,
            top,
            left + labelWidthPx(text, fontSizePx, textPaint),
            top + labelHeightPx(fontSizePx)
        )
        drawTapeSurface(canvas, bounds, palette, fontSizePx)
        if (text.isEmpty()) return
        textPaint.color = palette.textColorArgb.toInt()
        canvas.drawText(text, textOriginX(text, bounds, textPaint), textBaselineY(bounds, textPaint), textPaint)
    }

    /** 글자를 흰색으로 그린 알파(0~1) 마스크. 배치는 현행 렌더러와 같다(가로 가운데·metrics 기준선). */
    private fun textMask(
        text: String,
        bounds: RectF,
        bitmapWidth: Int,
        bitmapHeight: Int,
        textPaint: Paint
    ): FloatArray {
        val mask = FloatArray(bitmapWidth * bitmapHeight)
        if (text.isEmpty()) return mask
        val maskBitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            textPaint.color = Color.WHITE
            Canvas(maskBitmap).drawText(
                text,
                textOriginX(text, bounds, textPaint),
                textBaselineY(bounds, textPaint),
                textPaint
            )
            val argb = IntArray(bitmapWidth * bitmapHeight)
            maskBitmap.getPixels(argb, 0, bitmapWidth, 0, 0, bitmapWidth, bitmapHeight)
            for (i in argb.indices) mask[i] = (argb[i] ushr 24) / 255f
        } finally {
            maskBitmap.recycle()
        }
        return mask
    }

    private fun textOriginX(text: String, bounds: RectF, textPaint: Paint): Float =
        bounds.left + (bounds.width() - textPaint.measureText(text)) / 2f

    /** 세로 위치는 글리프 경계가 아니라 폰트 metrics로 잡아 영문·한글이 같은 자리에 놓인다. */
    private fun textBaselineY(bounds: RectF, textPaint: Paint): Float {
        val metrics = textPaint.fontMetrics
        return bounds.top + bounds.height() / 2f - (metrics.ascent + metrics.descent) / 2f
    }

    /**
     * 플라스틱 테이프의 물성 — 가운데가 살짝 밝은 세로 그라데이션, 잘린
     * 양 끝의 단면 음영, 표면을 스치는 얇은 하이라이트. 전부 고정 비율이라
     * 매번 같은 모양이 재현된다(랜덤 요소 없음).
     *
     * 라벨을 둘러싸는 명시적인 외곽선은 두지 않는다 — 테두리로 형태를
     * 설명하면 버튼·chip처럼 읽혀서, 빛과 표면 차이만으로 형태가 드러나게
     * 한다. 형태가 흐려 보인다면 새 테두리나 그림자를 더하는 대신 여기
     * 그라데이션·단면 음영의 강도를 조정한다.
     */
    private fun drawTapeSurface(
        canvas: Canvas,
        bounds: RectF,
        palette: LabelTapePalette,
        fontSizePx: Float
    ) {
        val surfacePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bounds.left,
                    bounds.top,
                    bounds.left,
                    bounds.bottom,
                    intArrayOf(
                        scaleRgb(palette.baseColorArgb, 0.88f),
                        scaleRgb(palette.baseColorArgb, 1.14f),
                        palette.baseColorArgb.toInt(),
                        scaleRgb(palette.baseColorArgb, 0.82f)
                    ),
                    floatArrayOf(0f, 0.3f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

        // 149일차 C4: 커터로 자른 테이프 — 네 모서리 반경 0의 직사각형.
        canvas.drawRect(bounds, surfacePaint)

        canvas.save()
        canvas.clipRect(bounds)

        drawCutEndBands(canvas, bounds, palette, fontSizePx)

        // 표면을 스치는 아주 얇은 반사. 디지털 UI의 균일한 면이 아니라
        // 빛을 받는 플라스틱처럼 보이게 하는 최소 장치다.
        val sheenPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x24FFFFFF
            }
        val sheenY = bounds.top + bounds.height() * LABEL_STICKER_SHEEN_Y_RATIO
        val sheenInset = fontSizePx * 0.35f
        canvas.drawRect(
            bounds.left + sheenInset,
            sheenY,
            bounds.right - sheenInset,
            sheenY + fontSizePx * 0.055f,
            sheenPaint
        )

        drawGlossAndCutEdges(canvas, bounds, palette, fontSizePx)

        canvas.restore()
    }

    /**
     * C4 유광 플라스틱: 테이프 높이 6~52% 구간의 넓은 반사띠(구간의 38%에서 가장
     * 밝음), 잘린 끝 단면이 빛을 받는 얇은 선과 그 안쪽의 어두운 두께선.
     */
    private fun drawGlossAndCutEdges(
        canvas: Canvas,
        bounds: RectF,
        palette: LabelTapePalette,
        fontSizePx: Float
    ) {
        val w = bounds.width()
        val h = bounds.height()
        val x0 = bounds.left
        val y0 = bounds.top

        val bandTop = y0 + h * GLOSS_TOP_RATIO
        val bandBottom = y0 + h * GLOSS_BOTTOM_RATIO
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                x0, bandTop, x0, bandBottom,
                intArrayOf(0x00FFFFFF, whiteWithAlpha(GLOSS_BAND_ALPHA), 0x00FFFFFF),
                floatArrayOf(0f, GLOSS_PEAK_POSITION, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(x0, bandTop, x0 + w, bandBottom, glossPaint)

        val inset = fontSizePx * CUT_LINE_INSET_EM
        val lineWidth = max(fontSizePx * CUT_LINE_WIDTH_EM, 0.5f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = whiteWithAlpha(CUT_LINE_ALPHA) }
        canvas.drawRect(x0 + inset, y0, x0 + inset + lineWidth, y0 + h, linePaint)
        canvas.drawRect(x0 + w - inset - lineWidth, y0, x0 + w - inset, y0 + h, linePaint)

        val darkWidth = max(fontSizePx * CUT_DARK_WIDTH_EM, 0.5f)
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(palette.edgeColorArgb, alphaByte(CUT_DARK_ALPHA))
        }
        canvas.drawRect(x0 + inset + lineWidth, y0, x0 + inset + lineWidth + darkWidth, y0 + h, darkPaint)
        canvas.drawRect(x0 + w - inset - lineWidth - darkWidth, y0, x0 + w - inset - lineWidth, y0 + h, darkPaint)
    }

    private fun alphaByte(alpha: Float): Int = (alpha * 255f).roundToInt().coerceIn(0, 255)

    private fun whiteWithAlpha(alpha: Float): Int = (alphaByte(alpha) shl 24) or 0x00FFFFFF

    // C4 테이프 면 기준값(글자 크기 대비 비율). HTML 목업 C4와 같다.
    private const val GLOSS_TOP_RATIO = 0.06f
    private const val GLOSS_BOTTOM_RATIO = 0.52f
    private const val GLOSS_PEAK_POSITION = 0.38f
    private const val GLOSS_BAND_ALPHA = 0.17f
    private const val CUT_LINE_ALPHA = 0.20f
    private const val CUT_LINE_WIDTH_EM = 0.028f
    private const val CUT_LINE_INSET_EM = 0.012f
    private const val CUT_DARK_ALPHA = 0.26f
    private const val CUT_DARK_WIDTH_EM = 0.022f

    /**
     * 양 끝에 안쪽으로 흐려지는 음영대를 깔아 "잘라낸 테이프 단면"처럼
     * 보이게 한다. 딱 떨어지는 선 하나를 긋는 것보다 두께가 있는 물건처럼
     * 읽히고, path 계산을 복잡하게 만들지 않는다.
     */
    private fun drawCutEndBands(
        canvas: Canvas,
        bounds: RectF,
        palette: LabelTapePalette,
        fontSizePx: Float
    ) {
        val bandWidth = fontSizePx * LABEL_STICKER_CUT_BAND_RATIO
        if (bandWidth <= 0f) return

        val bandColor = withAlpha(palette.edgeColorArgb, 0x5C)
        val transparent = withAlpha(palette.edgeColorArgb, 0x00)

        val leftPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bounds.left,
                    bounds.top,
                    bounds.left + bandWidth,
                    bounds.top,
                    bandColor,
                    transparent,
                    Shader.TileMode.CLAMP
                )
            }
        canvas.drawRect(
            bounds.left,
            bounds.top,
            bounds.left + bandWidth,
            bounds.bottom,
            leftPaint
        )

        val rightPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bounds.right,
                    bounds.top,
                    bounds.right - bandWidth,
                    bounds.top,
                    bandColor,
                    transparent,
                    Shader.TileMode.CLAMP
                )
            }
        canvas.drawRect(
            bounds.right - bandWidth,
            bounds.top,
            bounds.right,
            bounds.bottom,
            rightPaint
        )
    }

    /** 기타 색상 테이프의 단면색을 만들 때와 같은 식을 쓴다(scaleLabelTapeRgb 한 곳에만 존재). */
    private fun scaleRgb(colorArgb: Long, factor: Float): Int =
        scaleLabelTapeRgb(colorArgb, factor).toInt()

    private fun withAlpha(colorArgb: Long, alpha: Int): Int =
        ((alpha and 0xFF) shl 24) or (colorArgb.toInt() and 0x00FFFFFF)
}
