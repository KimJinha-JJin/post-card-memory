package com.postcardmemory.utils

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 178일차 게이트 C 확정 보더 6종 × 4단계 세공 강도(24종) + 기준 2종(없음·현행 흰선) 공통 렌더러.
 *
 * - 화면 미리보기([PostcardFlipCanvasFrame]), 사진첩 썸네일([PhotoAlbumPanel]),
 *   공유/저장([PostcardImageExporter])이 모두 [PostcardRenderSpec.drawBaseContent]를 통해
 *   이 단일 렌더러를 공유한다.
 * - 모든 절차적 질감은 32비트 결정적 PRNG([Mulberry32])와 고정 시드를 사용해
 *   기기·실행·해상도 전환 시에도 동일한 세공 표현을 생성한다.
 * - 모든 24종 세공은 편지지 96px 안전 영역([96..1952] × [96..1952])을 침범하지 않는다.
 * - 리소 2도 오버프린트는 API 26(minSdk 26) HW/SW 편차를 피하기 위해 `BlendMode`/`saveLayer`
 *   대신 1판 기하 클립 기반 사전 혼색 경로를 사용한다.
 */
object PostcardBorderRenderer {

    private const val LOGICAL = PostcardRenderSpec.LOGICAL_SIZE
    private const val SQRT2 = 1.4142135f
    private const val GRAIN_TILE_SIZE = 256
    private const val RISO_TILE_SIZE = 40
    private const val MAX_RISO_SHADER_CACHE = 32

    private class Mulberry32(seed: Int) {
        private var a: Int = seed

        fun nextFloat(): Float {
            a += 0x6d2b79f5
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
            val u = (t xor (t ushr 14)).toLong() and 0xFFFF_FFFFL
            return u.toFloat() / 4294967296f
        }
    }

    internal fun lumaOf(argb: Long): Float {
        val c = argb.toInt()
        val r = Color.red(c)
        val g = Color.green(c)
        val b = Color.blue(c)
        return (r * 0.299f + g * 0.587f + b * 0.114f) / 255f
    }

    internal fun isDarkBackground(argb: Long): Boolean = lumaOf(argb) < 0.48f

    private fun withAlpha(rgbColor: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(rgbColor), Color.green(rgbColor), Color.blue(rgbColor))
    }

    private fun mixColor(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * k).roundToInt().coerceIn(0, 255)
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * k).roundToInt().coerceIn(0, 255)
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, bl)
    }

    private fun screenColor(a: Int, b: Int): Int {
        val r = 255 - ((255 - Color.red(a)) * (255 - Color.red(b)) / 255)
        val g = 255 - ((255 - Color.green(a)) * (255 - Color.green(b)) / 255)
        val bl = 255 - ((255 - Color.blue(a)) * (255 - Color.blue(b)) / 255)
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), bl.coerceIn(0, 255))
    }

    private fun multiplyColor(a: Int, b: Int): Int {
        val r = (Color.red(a) * Color.red(b)) / 255
        val g = (Color.green(a) * Color.green(b)) / 255
        val bl = (Color.blue(a) * Color.blue(b)) / 255
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), bl.coerceIn(0, 255))
    }

    /**
     * 논리 좌표계(0..2048)로 이미 축척된 [canvas] 위에 보더를 그린다.
     * [borderLayerCache]가 있으면 6종 세공 보더를 [targetSize]px 오프스크린 캐시 비트맵에서 복사한다.
     */
    fun drawBorder(
        canvas: Canvas,
        borderStyle: String,
        borderTone: String,
        borderIntensity: String,
        backgroundColorArgb: Long,
        targetSize: Float = LOGICAL,
        borderLayerCache: PostcardBorderLayerCache? = null
    ) {
        val style = PostcardBorderSpec.resolveStyle(borderStyle)
        if (style == PostcardBorderStyle.NONE) return
        if (style == PostcardBorderStyle.CURRENT_WHITE) {
            drawCurrentWhite(canvas)
            return
        }

        val intensity = PostcardBorderSpec.resolveIntensity(borderIntensity)
        val normalizedToneId = PostcardBorderSpec.resolveTone(style, borderTone)?.id ?: DEFAULT_BORDER_TONE

        val px = targetSize.roundToInt()
        if (borderLayerCache != null && px > 0) {
            val cached = borderLayerCache.layer(
                style = style,
                toneId = normalizedToneId,
                intensity = intensity,
                backgroundColorArgb = backgroundColorArgb,
                widthPx = px,
                heightPx = px,
                cropLogicalSize = 0f
            )
            if (cached != null) {
                canvas.drawBitmap(
                    cached,
                    null,
                    RectF(0f, 0f, LOGICAL, LOGICAL),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                return
            }
        }

        drawBorderDirect(
            canvas = canvas,
            style = style,
            toneId = normalizedToneId,
            intensity = intensity,
            backgroundColorArgb = backgroundColorArgb
        )
    }

    /**
     * UI 견본 타일(보더 스트립 · C안 물성 견본 조각)용 모서리 확대 렌더링.
     * 들꽃은 380px, 나머지 재료는 250px 좌상단 영역을 확대해 작은 화면에서도 세공 차이를 뚜렷하게 보여 준다.
     */
    fun drawBorderSampleTile(
        canvas: Canvas,
        widthPx: Int,
        heightPx: Int,
        borderStyle: PostcardBorderStyle,
        borderTone: String,
        borderIntensity: PostcardBorderIntensity,
        backgroundColorArgb: Long,
        cache: PostcardBorderLayerCache? = null
    ) {
        if (widthPx <= 0 || heightPx <= 0) return
        canvas.drawColor(backgroundColorArgb.toInt())
        if (borderStyle == PostcardBorderStyle.NONE) return

        val cropLogical = if (borderStyle == PostcardBorderStyle.BOTANICAL_CORNER) 380f else 250f
        val toneId = PostcardBorderSpec.resolveTone(borderStyle, borderTone)?.id ?: DEFAULT_BORDER_TONE

        if (borderStyle == PostcardBorderStyle.CURRENT_WHITE) {
            val scale = min(widthPx.toFloat(), heightPx.toFloat()) / cropLogical
            canvas.save()
            canvas.scale(scale, scale)
            drawCurrentWhite(canvas)
            canvas.restore()
            return
        }

        if (cache != null) {
            val cached = cache.layer(
                style = borderStyle,
                toneId = toneId,
                intensity = borderIntensity,
                backgroundColorArgb = backgroundColorArgb,
                widthPx = widthPx,
                heightPx = heightPx,
                cropLogicalSize = cropLogical
            )
            if (cached != null) {
                canvas.drawBitmap(cached, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                return
            }
        }

        val scale = min(widthPx.toFloat(), heightPx.toFloat()) / cropLogical
        canvas.save()
        canvas.scale(scale, scale)
        drawBorderDirect(canvas, borderStyle, toneId, borderIntensity, backgroundColorArgb)
        canvas.restore()
    }

    /** 현행 앱의 45% 흰색 8px 고정 사각선. 기존 엽서 외관과 100% 동일. */
    internal fun drawCurrentWhite(canvas: Canvas) {
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        canvas.drawRect(32f, 32f, LOGICAL - 32f, LOGICAL - 32f, innerBorderPaint)
    }

    internal fun drawBorderDirect(
        canvas: Canvas,
        style: PostcardBorderStyle,
        toneId: String,
        intensity: PostcardBorderIntensity,
        backgroundColorArgb: Long
    ) {
        when (style) {
            PostcardBorderStyle.NONE -> Unit
            PostcardBorderStyle.CURRENT_WHITE -> drawCurrentWhite(canvas)
            PostcardBorderStyle.BLIND_DEBOSS ->
                drawBlindDeboss(canvas, backgroundColorArgb, intensity)
            PostcardBorderStyle.AIRMAIL_RHYTHM ->
                drawAirmailRhythm(canvas, backgroundColorArgb, toneId, intensity)
            PostcardBorderStyle.LETTERPRESS_RULE ->
                drawLetterpressRule(canvas, backgroundColorArgb, toneId, intensity)
            PostcardBorderStyle.BOTANICAL_CORNER ->
                drawBotanicalCorner(canvas, backgroundColorArgb, toneId, intensity)
            PostcardBorderStyle.COLORED_PENCIL_FOUR ->
                drawColoredPencilFour(canvas, backgroundColorArgb, toneId, intensity)
            PostcardBorderStyle.RISO_OFFSET ->
                drawRisoOffset(canvas, backgroundColorArgb, toneId, intensity)
        }
    }

    /* =========================================================================
     * ① 형압 코튼 프레임 (BLIND_DEBOSS) — 4단계 세공
     * ========================================================================= */
    private fun drawBlindDeboss(
        canvas: Canvas,
        bgArgb: Long,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val luma = lumaOf(bgArgb)

        val shadowAlpha = if (dark) 0.58f else 0.13f + (1f - luma) * 0.11f
        val deepShadowAlpha = if (dark) 0.70f else 0.19f + (1f - luma) * 0.09f
        val lightAlpha = if (dark) 0.34f else 0.78f
        val ridgeLightAlpha = if (dark) 0.20f else 0.46f
        val floorTint = if (dark) Color.argb(61, 0, 0, 0) else Color.argb(11, 72, 54, 36)
        val shadowBase = if (dark) Color.rgb(4, 7, 12) else Color.rgb(68, 50, 34)
        val lightBase = if (dark) Color.rgb(235, 244, 255) else Color.rgb(255, 253, 248)
        val fiberColor = if (dark) Color.argb(6, 255, 255, 255) else Color.argb(6, 90, 68, 46)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.MITER
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun drawGroove(inset: Float, grooveWidth: Float, bevel: Float, strengthScale: Float = 1f) {
            if (strengthScale <= 0.02f) return
            val s = strengthScale.coerceAtMost(1f)
            val o = inset
            val w = LOGICAL - o * 2f
            val i0 = inset + grooveWidth
            val iw = LOGICAL - i0 * 2f

            if (bevel > 0.5f) {
                strokePaint.strokeWidth = bevel
                strokePaint.color = withAlpha(lightBase, ridgeLightAlpha * 0.88f * s)
                val topLeftBevel = Path().apply {
                    moveTo(o - bevel * 0.8f, LOGICAL - o + bevel * 0.4f)
                    lineTo(o - bevel * 0.8f, o - bevel * 0.8f)
                    lineTo(LOGICAL - o + bevel * 0.4f, o - bevel * 0.8f)
                }
                canvas.drawPath(topLeftBevel, strokePaint)

                strokePaint.color = withAlpha(shadowBase, shadowAlpha * 0.42f * s)
                val botRightBevel = Path().apply {
                    moveTo(LOGICAL - o + bevel * 0.8f, o - bevel * 0.4f)
                    lineTo(LOGICAL - o + bevel * 0.8f, LOGICAL - o + bevel * 0.8f)
                    lineTo(o - bevel * 0.4f, LOGICAL - o + bevel * 0.8f)
                }
                canvas.drawPath(botRightBevel, strokePaint)
            }

            canvas.save()
            val ringPath = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(o, o, o + w, o + w, Path.Direction.CW)
                addRect(i0, i0, i0 + iw, i0 + iw, Path.Direction.CW)
            }
            fillPaint.shader = null
            fillPaint.color = withAlpha(floorTint, (Color.alpha(floorTint) / 255f) * s)
            canvas.drawPath(ringPath, fillPaint)
            canvas.clipPath(ringPath)

            // 코튼지 미세 섬유질
            val rng = Mulberry32(4109 + (inset * 17f).roundToInt())
            fillPaint.color = withAlpha(fiberColor, (Color.alpha(fiberColor) / 255f) * s)
            val fiberCount = min(200, (grooveWidth * 14f).roundToInt())
            for (k in 0 until fiberCount) {
                val side = k % 4
                val pos = o + rng.nextFloat() * w
                val depth = rng.nextFloat() * grooveWidth
                val len = 12f + rng.nextFloat() * 24f
                when (side) {
                    0 -> canvas.drawRect(pos, o + depth, pos + len, o + depth + 1.4f, fillPaint)
                    1 -> canvas.drawRect(pos, LOGICAL - o - depth, pos + len, LOGICAL - o - depth + 1.4f, fillPaint)
                    2 -> canvas.drawRect(o + depth, pos, o + depth + 1.4f, pos + len, fillPaint)
                    else -> canvas.drawRect(LOGICAL - o - depth, pos, LOGICAL - o - depth + 1.4f, pos + len, fillPaint)
                }
            }

            // 4면 압착 내벽 음영 그라데이션
            val gradLen = max(2.2f, grooveWidth * 0.72f)
            val stops = floatArrayOf(0f, 0.45f, 1f)

            fillPaint.shader = LinearGradient(
                0f, o, 0f, o + gradLen,
                intArrayOf(
                    withAlpha(shadowBase, deepShadowAlpha * s),
                    withAlpha(shadowBase, shadowAlpha * 0.52f * s),
                    withAlpha(shadowBase, 0f)
                ),
                stops, Shader.TileMode.CLAMP
            )
            canvas.drawRect(o, o, o + w, o + gradLen + 0.5f, fillPaint)

            fillPaint.shader = LinearGradient(
                o, 0f, o + gradLen, 0f,
                intArrayOf(
                    withAlpha(shadowBase, deepShadowAlpha * 0.92f * s),
                    withAlpha(shadowBase, shadowAlpha * 0.48f * s),
                    withAlpha(shadowBase, 0f)
                ),
                stops, Shader.TileMode.CLAMP
            )
            canvas.drawRect(o, o, o + gradLen + 0.5f, o + w, fillPaint)

            fillPaint.shader = LinearGradient(
                0f, LOGICAL - i0, 0f, LOGICAL - i0 + gradLen * 0.9f,
                intArrayOf(
                    withAlpha(shadowBase, deepShadowAlpha * 0.84f * s),
                    withAlpha(shadowBase, shadowAlpha * 0.38f * s),
                    withAlpha(shadowBase, 0f)
                ),
                stops, Shader.TileMode.CLAMP
            )
            canvas.drawRect(i0, LOGICAL - i0, i0 + iw, LOGICAL - i0 + gradLen, fillPaint)

            fillPaint.shader = LinearGradient(
                LOGICAL - i0, 0f, LOGICAL - i0 + gradLen * 0.9f, 0f,
                intArrayOf(
                    withAlpha(shadowBase, deepShadowAlpha * 0.80f * s),
                    withAlpha(shadowBase, shadowAlpha * 0.36f * s),
                    withAlpha(shadowBase, 0f)
                ),
                stops, Shader.TileMode.CLAMP
            )
            canvas.drawRect(LOGICAL - i0, i0, LOGICAL - i0 + gradLen, i0 + iw, fillPaint)
            fillPaint.shader = null

            // 턱빛 하이라이트
            val hiStroke = (grooveWidth * 0.24f).coerceIn(1.8f, 3.6f)
            strokePaint.color = withAlpha(lightBase, lightAlpha * s)
            strokePaint.strokeWidth = hiStroke
            val innerHi = Path().apply {
                moveTo(i0, LOGICAL - i0)
                lineTo(i0, i0)
                lineTo(LOGICAL - i0, i0)
            }
            canvas.drawPath(innerHi, strokePaint)
            val outerHi = Path().apply {
                val edge = LOGICAL - o - hiStroke * 0.4f
                moveTo(o, edge)
                lineTo(edge, edge)
                lineTo(edge, o)
            }
            canvas.drawPath(outerHi, strokePaint)

            canvas.restore()
        }

        fun drawBlindDot(cx: Float, cy: Float, r: Float, alphaMul: Float = 1f) {
            fillPaint.shader = null
            fillPaint.color = withAlpha(shadowBase, deepShadowAlpha * 0.85f * alphaMul)
            canvas.drawCircle(cx - r * 0.22f, cy - r * 0.22f, r, fillPaint)
            fillPaint.color = withAlpha(lightBase, lightAlpha * 0.88f * alphaMul)
            canvas.drawCircle(cx + r * 0.28f, cy + r * 0.28f, r * 0.78f, fillPaint)
            fillPaint.color = withAlpha(floorTint, (Color.alpha(floorTint) / 255f) * alphaMul)
            canvas.drawCircle(cx, cy, r * 0.72f, fillPaint)
        }

        fun drawCornerDebossCraft() {
            val corners = arrayOf(
                floatArrayOf(0f, 0f, 1f, 1f),
                floatArrayOf(LOGICAL, 0f, -1f, 1f),
                floatArrayOf(LOGICAL, LOGICAL, -1f, -1f),
                floatArrayOf(0f, LOGICAL, 1f, -1f)
            )
            for (c in corners) {
                canvas.save()
                canvas.translate(c[0], c[1])
                canvas.scale(c[2], c[3])
                strokePaint.strokeWidth = 2.0f
                strokePaint.color = withAlpha(shadowBase, deepShadowAlpha * 0.78f)
                canvas.drawLine(40.5f, 40.5f, 72f, 72f, strokePaint)
                strokePaint.color = withAlpha(lightBase, lightAlpha * 0.80f)
                canvas.drawLine(42.2f, 39.2f, 73.7f, 70.7f, strokePaint)

                strokePaint.strokeWidth = 1.9f
                strokePaint.color = withAlpha(shadowBase, deepShadowAlpha * 0.72f)
                canvas.drawRect(52f, 52f, 68f, 68f, strokePaint)
                strokePaint.color = withAlpha(lightBase, lightAlpha * 0.72f)
                canvas.drawRect(53.4f, 53.4f, 69.4f, 69.4f, strokePaint)

                drawBlindDot(60f, 60f, 3.0f, 1f)
                canvas.restore()
            }
        }

        when (intensity) {
            PostcardBorderIntensity.LIGHT -> {
                drawGroove(46f, 12f, 2.8f, 1f)
                strokePaint.color = withAlpha(lightBase, lightAlpha * 0.45f)
                strokePaint.strokeWidth = 1.8f
                val rim = Path().apply {
                    moveTo(60f, LOGICAL - 60f)
                    lineTo(60f, 60f)
                    lineTo(LOGICAL - 60f, 60f)
                }
                canvas.drawPath(rim, strokePaint)
            }
            PostcardBorderIntensity.REGULAR -> {
                drawGroove(38f, 11.0f, 2.5f, 1f)
                drawGroove(63f, 4.5f, 1.7f, 1f)
            }
            PostcardBorderIntensity.FINE -> {
                drawGroove(35f, 8.5f, 2.2f, 1f)
                drawGroove(53f, 3.8f, 1.5f, 1f)
                drawGroove(68f, 2.2f, 1.0f, 0.94f)
            }
            PostcardBorderIntensity.INTRICATE -> {
                drawGroove(32f, 6.2f, 1.8f, 1f)
                drawGroove(45f, 3.0f, 1.2f, 1f)
                drawGroove(55f, 2.1f, 1.0f, 0.95f)
                drawGroove(68f, 3.4f, 1.3f, 1f)
                drawCornerDebossCraft()
                val mid = LOGICAL / 2f
                val mids = arrayOf(
                    floatArrayOf(mid - 22f, 61.5f), floatArrayOf(mid, 61.5f), floatArrayOf(mid + 22f, 61.5f),
                    floatArrayOf(mid - 22f, LOGICAL - 61.5f), floatArrayOf(mid, LOGICAL - 61.5f), floatArrayOf(mid + 22f, LOGICAL - 61.5f),
                    floatArrayOf(61.5f, mid - 22f), floatArrayOf(61.5f, mid), floatArrayOf(61.5f, mid + 22f),
                    floatArrayOf(LOGICAL - 61.5f, mid - 22f), floatArrayOf(LOGICAL - 61.5f, mid), floatArrayOf(LOGICAL - 61.5f, mid + 22f)
                )
                for (m in mids) drawBlindDot(m[0], m[1], 2.2f, 0.9f)
            }
        }
    }

    /* =========================================================================
     * ② 에어메일 리듬 (AIRMAIL_RHYTHM) — 4단계 세공
     * ========================================================================= */
    private fun drawAirmailRhythm(
        canvas: Canvas,
        bgArgb: Long,
        toneId: String,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val tone = PostcardBorderSpec.resolveTone(PostcardBorderStyle.AIRMAIL_RHYTHM, toneId)
            ?: PostcardBorderStyle.AIRMAIL_RHYTHM.tones.first()
        val redColor = if (dark) 0xFFD4665EL.toInt() else tone.primaryArgb!!.toInt()
        val blueColor = if (dark) 0xFF6B89B8L.toInt() else tone.secondaryArgb!!.toInt()

        val outer: Float
        val bandW: Float
        val stripeW: Float
        val gapW: Float
        val innerGuide: Boolean
        val outerHairline: Boolean
        val doubleInnerGuide: Boolean
        val finePinstripe: Boolean
        val cornerDots: Boolean

        when (intensity) {
            PostcardBorderIntensity.LIGHT -> {
                outer = 24f; bandW = 28f; stripeW = 48f; gapW = 50f
                innerGuide = false; outerHairline = false; doubleInnerGuide = false
                finePinstripe = false; cornerDots = false
            }
            PostcardBorderIntensity.REGULAR -> {
                outer = 22f; bandW = 32f; stripeW = 36f; gapW = 32f
                innerGuide = true; outerHairline = false; doubleInnerGuide = false
                finePinstripe = false; cornerDots = false
            }
            PostcardBorderIntensity.FINE -> {
                outer = 23f; bandW = 31f; stripeW = 30f; gapW = 30f
                innerGuide = true; outerHairline = true; doubleInnerGuide = false
                finePinstripe = false; cornerDots = true
            }
            PostcardBorderIntensity.INTRICATE -> {
                outer = 24f; bandW = 30f; stripeW = 28f; gapW = 34f
                innerGuide = true; outerHairline = true; doubleInnerGuide = true
                finePinstripe = true; cornerDots = true
            }
        }

        val inner = outer + bandW
        val halfPeriod = stripeW + gapW
        val rng = Mulberry32(19280701)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        canvas.save()
        val ringPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(outer, outer, LOGICAL - outer, LOGICAL - outer, Path.Direction.CW)
            addRect(inner, inner, LOGICAL - inner, LOGICAL - inner, Path.Direction.CW)
        }
        canvas.clipPath(ringPath)

        val stripePath = Path()
        val pinPath = Path()
        var idx = 0
        var d = -220f
        while (d < LOGICAL * 2f + 220f) {
            val col = if (idx % 2 == 0) redColor else blueColor
            val altCol = if (idx % 2 == 0) blueColor else redColor
            val alpha = if (dark) 0.90f else 0.86f
            val diag = stripeW * SQRT2
            val p0 = d
            val p1 = d + diag

            stripePath.rewind()
            stripePath.moveTo(p0, 0f)
            stripePath.lineTo(p1, 0f)
            stripePath.lineTo(p1 - LOGICAL, LOGICAL)
            stripePath.lineTo(p0 - LOGICAL, LOGICAL)
            stripePath.close()

            fillPaint.color = withAlpha(col, (alpha + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0.74f, 0.95f))
            canvas.drawPath(stripePath, fillPaint)
            strokePaint.color = withAlpha(col, 0.24f)
            strokePaint.strokeWidth = 1.4f
            canvas.drawPath(stripePath, strokePaint)

            if (finePinstripe) {
                val midGap = p1 + (gapW * SQRT2) * 0.5f
                val pinW = 3.2f * SQRT2
                pinPath.rewind()
                pinPath.moveTo(midGap - pinW * 0.5f, 0f)
                pinPath.lineTo(midGap + pinW * 0.5f, 0f)
                pinPath.lineTo(midGap + pinW * 0.5f - LOGICAL, LOGICAL)
                pinPath.lineTo(midGap - pinW * 0.5f - LOGICAL, LOGICAL)
                pinPath.close()
                fillPaint.color = withAlpha(altCol, if (dark) 0.62f else 0.52f)
                canvas.drawPath(pinPath, fillPaint)
            }
            idx++
            d += halfPeriod
        }

        // 옵셋 인쇄 미세 종이 비침 점
        fillPaint.color = withAlpha(bgArgb.toInt(), 0.55f)
        val pinCount = if (intensity == PostcardBorderIntensity.LIGHT) 260 else 400
        for (i in 0 until pinCount) {
            val side = i % 4
            val px: Float
            val py: Float
            when (side) {
                0 -> { px = outer + rng.nextFloat() * (LOGICAL - outer * 2f); py = outer + rng.nextFloat() * bandW }
                1 -> { px = outer + rng.nextFloat() * (LOGICAL - outer * 2f); py = LOGICAL - inner + rng.nextFloat() * bandW }
                2 -> { px = outer + rng.nextFloat() * bandW; py = outer + rng.nextFloat() * (LOGICAL - outer * 2f) }
                else -> { px = LOGICAL - inner + rng.nextFloat() * bandW; py = outer + rng.nextFloat() * (LOGICAL - outer * 2f) }
            }
            canvas.drawCircle(px, py, 0.8f + rng.nextFloat() * 1.3f, fillPaint)
        }
        canvas.restore()

        if (outerHairline) {
            val oh = outer - 6f
            strokePaint.pathEffect = null
            strokePaint.color = withAlpha(blueColor, if (dark) 0.48f else 0.38f)
            strokePaint.strokeWidth = 1.8f
            canvas.drawRect(oh, oh, LOGICAL - oh, LOGICAL - oh, strokePaint)
        }
        if (innerGuide) {
            val g1 = inner + 11f
            strokePaint.pathEffect = null
            strokePaint.color = withAlpha(blueColor, if (dark) 0.46f else 0.38f)
            strokePaint.strokeWidth = 2.3f
            canvas.drawRect(g1, g1, LOGICAL - g1, LOGICAL - g1, strokePaint)

            if (doubleInnerGuide) {
                val g2 = g1 + 9f
                strokePaint.color = withAlpha(redColor, if (dark) 0.50f else 0.40f)
                strokePaint.strokeWidth = 1.7f
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
                canvas.drawRect(g2, g2, LOGICAL - g2, LOGICAL - g2, strokePaint)
                strokePaint.pathEffect = null
            }
            if (cornerDots) {
                val gd = if (doubleInnerGuide) g1 + 9f else g1
                fillPaint.color = withAlpha(blueColor, if (dark) 0.65f else 0.55f)
                canvas.drawCircle(gd, gd, 3.2f, fillPaint)
                canvas.drawCircle(LOGICAL - gd, gd, 3.2f, fillPaint)
                canvas.drawCircle(LOGICAL - gd, LOGICAL - gd, 3.2f, fillPaint)
                canvas.drawCircle(gd, LOGICAL - gd, 3.2f, fillPaint)
            }
        }
    }

    /* =========================================================================
     * ③ 활판 이중 괘선 (LETTERPRESS_RULE) — 4단계 세공
     * ========================================================================= */
    private fun drawLetterpressRule(
        canvas: Canvas,
        bgArgb: Long,
        toneId: String,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val tone = PostcardBorderSpec.resolveTone(PostcardBorderStyle.LETTERPRESS_RULE, toneId)
        val inkColor = if (tone == null || tone.primaryArgb == null) {
            if (dark) 0xFFE3D3B3L.toInt() else 0xFF3A2C23L.toInt()
        } else {
            val base = tone.primaryArgb.toInt()
            if (dark) mixColor(base, 0xFFF2E5CAL.toInt(), 0.62f) else base
        }
        val bgColor = bgArgb.toInt()
        val biteLight = if (dark) Color.WHITE else Color.rgb(255, 252, 245)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.MITER
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        fun notchedSquarePath(inset: Float, n: Float): Path = Path().apply {
            val l = inset
            val r = LOGICAL - inset
            val t = inset
            val b = LOGICAL - inset
            if (n <= 0.5f) {
                addRect(l, t, r, b, Path.Direction.CW)
            } else {
                moveTo(l + n, t)
                lineTo(r - n, t)
                lineTo(r - n, t + n)
                lineTo(r, t + n)
                lineTo(r, b - n)
                lineTo(r - n, b - n)
                lineTo(r - n, b)
                lineTo(l + n, b)
                lineTo(l + n, b - n)
                lineTo(l, b - n)
                lineTo(l, t + n)
                lineTo(l + n, t + n)
                close()
            }
        }

        fun strokeLP(path: Path, width: Float, alphaMul: Float = 1f) {
            canvas.save()
            canvas.translate(1.6f, 2.0f)
            strokePaint.color = withAlpha(biteLight, (if (dark) 0.12f else 0.68f) * alphaMul)
            strokePaint.strokeWidth = width
            canvas.drawPath(path, strokePaint)
            canvas.restore()

            strokePaint.color = withAlpha(inkColor, (if (dark) 0.90f else 0.88f) * alphaMul)
            strokePaint.strokeWidth = width
            canvas.drawPath(path, strokePaint)

            if (width >= 5.5f) {
                strokePaint.color = withAlpha(bgColor, (if (dark) 0.14f else 0.13f) * alphaMul)
                strokePaint.strokeWidth = width * 0.42f
                canvas.drawPath(path, strokePaint)
            }
        }

        fun drawFleuron(cx: Float, cy: Float, r: Float, fine: Boolean) {
            canvas.save()
            canvas.translate(cx, cy)
            val mainPetal = Path().apply {
                moveTo(0f, -2.6f)
                quadTo(r * 0.38f, -r * 0.48f, 0f, -r)
                quadTo(-r * 0.38f, -r * 0.48f, 0f, -2.6f)
                close()
            }
            val subPetal = if (fine) {
                Path().apply {
                    moveTo(0f, -3f)
                    quadTo(r * 0.18f, -r * 0.42f, 0f, -r * 0.86f)
                    quadTo(-r * 0.18f, -r * 0.42f, 0f, -3f)
                    close()
                }
            } else {
                null
            }

            for (pass in 0..1) {
                canvas.save()
                if (pass == 0) {
                    canvas.translate(1.3f, 1.7f)
                    val col = withAlpha(biteLight, if (dark) 0.14f else 0.70f)
                    fillPaint.color = col
                    strokePaint.color = col
                } else {
                    fillPaint.color = withAlpha(inkColor, 0.90f)
                    strokePaint.color = withAlpha(inkColor, 0.88f)
                }

                for (a in 0 until 4) {
                    canvas.save()
                    canvas.rotate(a * 90f)
                    canvas.drawPath(mainPetal, fillPaint)
                    canvas.restore()
                }
                if (fine && subPetal != null) {
                    for (a in 0 until 4) {
                        canvas.save()
                        canvas.rotate(45f + a * 90f)
                        canvas.drawPath(subPetal, fillPaint)
                        canvas.drawCircle(0f, -r * 1.06f, 1.8f, fillPaint)
                        canvas.restore()
                    }
                    strokePaint.strokeWidth = 1.4f
                    canvas.drawCircle(0f, 0f, r * 0.38f, strokePaint)
                } else {
                    for (a in 0 until 4) {
                        val ang = Math.toRadians(45.0 + a * 90.0)
                        canvas.drawCircle(
                            (cos(ang) * r * 0.72).toFloat(),
                            (sin(ang) * r * 0.72).toFloat(),
                            2.3f,
                            fillPaint
                        )
                    }
                }
                canvas.restore()
            }
            fillPaint.color = bgColor
            canvas.drawCircle(0f, 0f, if (fine) 2.6f else 3.1f, fillPaint)
            canvas.restore()
        }

        fun drawMidOrnament(mx: Float, my: Float, horizontal: Boolean, triad: Boolean) {
            canvas.save()
            canvas.translate(mx, my)
            if (!horizontal) canvas.rotate(90f)
            fillPaint.color = withAlpha(inkColor, 0.86f)
            strokePaint.color = withAlpha(inkColor, 0.80f)
            if (!triad) {
                val diamond = Path().apply {
                    moveTo(0f, -5.2f)
                    lineTo(5.2f, 0f)
                    lineTo(0f, 5.2f)
                    lineTo(-5.2f, 0f)
                    close()
                }
                canvas.drawPath(diamond, fillPaint)
            } else {
                val diamond = Path().apply {
                    moveTo(0f, -5.4f)
                    lineTo(6.4f, 0f)
                    lineTo(0f, 5.4f)
                    lineTo(-6.4f, 0f)
                    close()
                }
                canvas.drawPath(diamond, fillPaint)
                fillPaint.color = bgColor
                canvas.drawCircle(0f, 0f, 1.7f, fillPaint)
                fillPaint.color = withAlpha(inkColor, 0.84f)
                strokePaint.strokeWidth = 1.6f
                for (s in floatArrayOf(-1f, 1f)) {
                    canvas.drawCircle(s * 14f, 0f, 2.1f, fillPaint)
                    canvas.drawLine(s * 20f, 0f, s * 38f, 0f, strokePaint)
                    canvas.drawCircle(s * 43f, 0f, 1.5f, fillPaint)
                }
            }
            canvas.restore()
        }

        when (intensity) {
            PostcardBorderIntensity.LIGHT -> {
                val o = 38f
                val i = 58f
                strokeLP(notchedSquarePath(o, 0f), 7.5f)
                strokeLP(notchedSquarePath(i, 0f), 2.5f)
                fillPaint.color = withAlpha(inkColor, 0.85f)
                val half = (i - o) / 2f
                canvas.drawCircle(o + half, o + half, 3.0f, fillPaint)
                canvas.drawCircle(LOGICAL - i + half, o + half, 3.0f, fillPaint)
                canvas.drawCircle(LOGICAL - i + half, LOGICAL - i + half, 3.0f, fillPaint)
                canvas.drawCircle(o + half, LOGICAL - i + half, 3.0f, fillPaint)
            }
            PostcardBorderIntensity.REGULAR -> {
                val o = 36f
                val i = 58f
                val notch = 42f
                strokeLP(notchedSquarePath(o, notch), 9.2f)
                strokeLP(notchedSquarePath(i, notch - (i - o) * 0.45f), 3.0f)
                val cOff = o + notch * 0.44f
                drawFleuron(cOff, cOff, 15.5f, fine = false)
                drawFleuron(LOGICAL - cOff, cOff, 15.5f, fine = false)
                drawFleuron(LOGICAL - cOff, LOGICAL - cOff, 15.5f, fine = false)
                drawFleuron(cOff, LOGICAL - cOff, 15.5f, fine = false)
            }
            PostcardBorderIntensity.FINE -> {
                val o = 34f
                val i = 56f
                val h = 68f
                val notch = 44f
                strokeLP(notchedSquarePath(o, notch), 8.4f)
                strokeLP(notchedSquarePath(i, notch - (i - o) * 0.45f), 2.6f)
                strokeLP(notchedSquarePath(h, notch - (h - o) * 0.52f), 1.5f, 0.72f)
                val cOff = o + notch * 0.44f
                drawFleuron(cOff, cOff, 16f, fine = false)
                drawFleuron(LOGICAL - cOff, cOff, 16f, fine = false)
                drawFleuron(LOGICAL - cOff, LOGICAL - cOff, 16f, fine = false)
                drawFleuron(cOff, LOGICAL - cOff, 16f, fine = false)
                val mid = (o + i) / 2f
                drawMidOrnament(LOGICAL / 2f, mid, horizontal = true, triad = false)
                drawMidOrnament(LOGICAL / 2f, LOGICAL - mid, horizontal = true, triad = false)
                drawMidOrnament(mid, LOGICAL / 2f, horizontal = false, triad = false)
                drawMidOrnament(LOGICAL - mid, LOGICAL / 2f, horizontal = false, triad = false)
            }
            PostcardBorderIntensity.INTRICATE -> {
                val o = 32f
                val m = 45f
                val i = 66f
                val notch = 46f
                strokeLP(notchedSquarePath(o, notch), 7.0f)
                strokeLP(notchedSquarePath(m, notch - (m - o) * 0.45f), 2.1f)
                strokeLP(notchedSquarePath(i, notch - (i - o) * 0.52f), 1.9f)
                val cOff = o + notch * 0.44f
                drawFleuron(cOff, cOff, 17f, fine = true)
                drawFleuron(LOGICAL - cOff, cOff, 17f, fine = true)
                drawFleuron(LOGICAL - cOff, LOGICAL - cOff, 17f, fine = true)
                drawFleuron(cOff, LOGICAL - cOff, 17f, fine = true)
                val mid = (m + i) / 2f
                drawMidOrnament(LOGICAL / 2f, mid, horizontal = true, triad = true)
                drawMidOrnament(LOGICAL / 2f, LOGICAL - mid, horizontal = true, triad = true)
                drawMidOrnament(mid, LOGICAL / 2f, horizontal = false, triad = true)
                drawMidOrnament(LOGICAL - mid, LOGICAL / 2f, horizontal = false, triad = true)
                strokePaint.color = withAlpha(inkColor, 0.55f)
                strokePaint.strokeWidth = 1.6f
                val seam = o + notch + 18f
                for (pos in floatArrayOf(seam, LOGICAL - seam)) {
                    canvas.drawLine(pos, m, pos, i, strokePaint)
                    canvas.drawLine(pos, LOGICAL - m, pos, LOGICAL - i, strokePaint)
                    canvas.drawLine(m, pos, i, pos, strokePaint)
                    canvas.drawLine(LOGICAL - m, pos, LOGICAL - i, pos, strokePaint)
                }
            }
        }

        // 활판 미세 잉크 끊김 질감
        val rng = Mulberry32(1892)
        fillPaint.color = withAlpha(bgColor, 0.34f)
        for (k in 0 until 130) {
            val side = k % 4
            val t = 110f + rng.nextFloat() * (LOGICAL - 220f)
            val jitter = (rng.nextFloat() - 0.5f) * 8f
            val x = if (side < 2) t else if (side == 2) 34f + jitter else LOGICAL - 34f + jitter
            val y = if (side >= 2) t else if (side == 0) 34f + jitter else LOGICAL - 34f + jitter
            canvas.drawRect(x, y, x + 2.0f, y + 1.3f, fillPaint)
        }
    }

    /* =========================================================================
     * ④ 들꽃 모서리 (BOTANICAL_CORNER) — 4단계 식물 세밀화 진화
     * ========================================================================= */
    private fun drawBotanicalCorner(
        canvas: Canvas,
        bgArgb: Long,
        toneId: String,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val tone = PostcardBorderSpec.resolveTone(PostcardBorderStyle.BOTANICAL_CORNER, toneId)
            ?: PostcardBorderStyle.BOTANICAL_CORNER.tones.first()
        val stemColor = if (dark) 0xFFB9CEB2L.toInt() else tone.primaryArgb!!.toInt()
        val bloomColor = if (dark) 0xFFE8C59BL.toInt() else tone.secondaryArgb!!.toInt()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        fun radToDeg(rad: Float): Float = (rad * 180.0 / PI).toFloat()

        fun drawCraftLeaf(x: Float, y: Float, len: Float, wid: Float, rotRad: Float, alpha: Float, detailLevel: Int) {
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(radToDeg(rotRad))

            if (detailLevel >= 1) {
                strokePaint.color = withAlpha(stemColor, alpha * 0.92f)
                strokePaint.strokeWidth = if (detailLevel >= 2) 1.5f else 1.8f
                canvas.drawLine(-4f, 0f, 2f, 0f, strokePaint)
            }

            val leafPath = Path().apply {
                moveTo(0f, 0f)
                cubicTo(len * 0.28f, -wid * 1.05f, len * 0.72f, -wid * 0.82f, len, 0f)
                cubicTo(len * 0.72f, wid * 0.82f, len * 0.28f, wid * 1.05f, 0f, 0f)
                close()
            }
            fillPaint.color = withAlpha(stemColor, alpha * if (detailLevel >= 2) 0.30f else 0.36f)
            canvas.drawPath(leafPath, fillPaint)

            if (detailLevel >= 2) {
                canvas.save()
                canvas.clipPath(leafPath)
                fillPaint.color = withAlpha(stemColor, alpha * 0.14f)
                canvas.drawRect(0f, 0f, len, wid * 1.2f, fillPaint)
                canvas.restore()
            }

            strokePaint.color = withAlpha(stemColor, alpha * 0.95f)
            strokePaint.strokeWidth = if (detailLevel >= 2) 1.65f else if (detailLevel == 1) 2.0f else 2.3f
            canvas.drawPath(leafPath, strokePaint)

            val midrib = Path().apply {
                moveTo(1.5f, 0f)
                quadTo(len * 0.5f, -wid * 0.06f, len * 0.86f, 0f)
            }
            strokePaint.strokeWidth = if (detailLevel >= 2) 1.35f else 1.5f
            canvas.drawPath(midrib, strokePaint)

            if (detailLevel >= 1) {
                val pairs = if (detailLevel >= 2) 5 else 3
                strokePaint.color = withAlpha(stemColor, alpha * if (detailLevel >= 2) 0.72f else 0.56f)
                strokePaint.strokeWidth = if (detailLevel >= 2) 0.95f else 1.1f
                val veinPath = Path()
                for (p in 1..pairs) {
                    val t = 0.16f + (p.toFloat() / (pairs + 1)) * 0.66f
                    val vx = len * t
                    val span = sin(t * PI).toFloat() * wid * 0.76f
                    val tipX = min(len * 0.90f, vx + len * if (detailLevel >= 2) 0.15f else 0.13f)
                    for (side in floatArrayOf(-1f, 1f)) {
                        veinPath.rewind()
                        veinPath.moveTo(vx, 0f)
                        veinPath.quadTo(vx + len * 0.06f, side * span * 0.58f, tipX, side * span * 0.88f)
                        canvas.drawPath(veinPath, strokePaint)
                    }
                }
            }
            canvas.restore()
        }

        fun drawCraftBud(x: Float, y: Float, size: Float, rotRad: Float, alpha: Float, detailLevel: Int) {
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(radToDeg(rotRad))
            if (detailLevel == 0) {
                fillPaint.color = withAlpha(bloomColor, alpha)
                canvas.drawCircle(0f, 0f, size, fillPaint)
            } else {
                val petalPath = Path().apply {
                    moveTo(0f, -size * 0.3f)
                    cubicTo(size * 0.9f, -size * 0.9f, size * 1.9f, -size * 0.5f, size * 2.2f, 0f)
                    cubicTo(size * 1.9f, size * 0.5f, size * 0.9f, size * 0.9f, 0f, size * 0.3f)
                    close()
                }
                fillPaint.color = withAlpha(bloomColor, if (dark) 0.62f else 0.54f)
                strokePaint.color = withAlpha(bloomColor, if (dark) 0.92f else 0.88f)
                strokePaint.strokeWidth = if (detailLevel >= 2) 1.4f else 1.7f
                canvas.drawPath(petalPath, fillPaint)
                canvas.drawPath(petalPath, strokePaint)

                val calyxPath = Path().apply {
                    moveTo(-size * 0.4f, 0f)
                    quadTo(size * 0.5f, -size * 0.85f, size * 1.25f, -size * 0.52f)
                    quadTo(size * 0.45f, 0f, size * 1.25f, size * 0.52f)
                    quadTo(size * 0.5f, size * 0.85f, -size * 0.4f, 0f)
                    close()
                }
                fillPaint.color = withAlpha(stemColor, alpha * 0.55f)
                strokePaint.color = withAlpha(stemColor, alpha * 0.95f)
                strokePaint.strokeWidth = if (detailLevel >= 2) 1.3f else 1.6f
                canvas.drawPath(calyxPath, fillPaint)
                canvas.drawPath(calyxPath, strokePaint)

                if (detailLevel >= 2) {
                    strokePaint.color = withAlpha(bloomColor, 0.72f)
                    strokePaint.strokeWidth = 0.9f
                    canvas.drawLine(size * 0.9f, 0f, size * 2.0f, 0f, strokePaint)
                }
            }
            canvas.restore()
        }

        fun drawCraftFlower(cx: Float, cy: Float, radius: Float, petals: Int, detailLevel: Int) {
            canvas.save()
            canvas.translate(cx, cy)

            if (detailLevel >= 2) {
                fillPaint.color = withAlpha(stemColor, if (dark) 0.55f else 0.45f)
                val sepal = Path().apply {
                    moveTo(0f, -radius * 0.25f)
                    lineTo(radius * 0.14f, -radius * 0.72f)
                    lineTo(-radius * 0.14f, -radius * 0.72f)
                    close()
                }
                for (s in 0 until petals) {
                    canvas.save()
                    canvas.rotate(radToDeg((((s + 0.5) * PI * 2.0) / petals + 0.2).toFloat()))
                    canvas.drawPath(sepal, fillPaint)
                    canvas.restore()
                }
            }

            val notchedPetal = if (detailLevel >= 2) {
                Path().apply {
                    moveTo(0f, -radius * 0.14f)
                    cubicTo(radius * 0.34f, -radius * 0.36f, radius * 0.36f, -radius * 0.88f, radius * 0.08f, -radius * 1.02f)
                    quadTo(0f, -radius * 0.94f, -radius * 0.08f, -radius * 1.02f)
                    cubicTo(-radius * 0.36f, -radius * 0.88f, -radius * 0.34f, -radius * 0.36f, 0f, -radius * 0.14f)
                    close()
                }
            } else {
                null
            }
            val ovalRect = RectF(
                -radius * 0.30f,
                -radius * 1.06f,
                radius * 0.30f,
                -radius * 0.06f
            )

            for (p in 0 until petals) {
                canvas.save()
                canvas.rotate(radToDeg(((p * PI * 2.0) / petals + 0.2).toFloat()))
                fillPaint.color = withAlpha(bloomColor, if (dark) 0.48f else 0.38f)
                strokePaint.color = withAlpha(bloomColor, if (dark) 0.92f else 0.88f)
                strokePaint.strokeWidth = if (detailLevel >= 2) 1.55f else if (detailLevel == 1) 1.85f else 2.1f
                if (notchedPetal != null) {
                    canvas.drawPath(notchedPetal, fillPaint)
                    canvas.drawPath(notchedPetal, strokePaint)
                    strokePaint.color = withAlpha(bloomColor, if (dark) 0.56f else 0.52f)
                    strokePaint.strokeWidth = 0.85f
                    val stria = Path()
                    for (spread in floatArrayOf(-0.12f, 0f, 0.12f)) {
                        stria.rewind()
                        stria.moveTo(0f, -radius * 0.20f)
                        stria.quadTo(radius * spread * 1.2f, -radius * 0.55f, radius * spread, -radius * 0.78f)
                        canvas.drawPath(stria, strokePaint)
                    }
                } else {
                    canvas.drawOval(ovalRect, fillPaint)
                    canvas.drawOval(ovalRect, strokePaint)
                }
                canvas.restore()
            }

            if (detailLevel >= 2) {
                for (i in 0 until 7) {
                    val ang = (i * PI * 2.0) / 7.0 + 0.15
                    val sr = radius * if (i % 2 == 0) 0.36f else 0.28f
                    val ex = (cos(ang) * sr).toFloat()
                    val ey = (sin(ang) * sr).toFloat()
                    strokePaint.color = withAlpha(stemColor, if (dark) 0.82f else 0.78f)
                    strokePaint.strokeWidth = 0.95f
                    canvas.drawLine(0f, 0f, ex, ey, strokePaint)
                    fillPaint.color = withAlpha(bloomColor, 0.96f)
                    canvas.drawCircle(ex, ey, max(1.3f, radius * 0.075f), fillPaint)
                }
                fillPaint.color = withAlpha(stemColor, if (dark) 0.92f else 0.88f)
                canvas.drawCircle(0f, 0f, radius * 0.15f, fillPaint)
            } else if (detailLevel == 1) {
                fillPaint.color = withAlpha(stemColor, if (dark) 0.90f else 0.85f)
                canvas.drawCircle(0f, 0f, radius * 0.17f, fillPaint)
                for (i in 0 until 5) {
                    val ang = (i * PI * 2.0) / 5.0
                    canvas.drawCircle(
                        (cos(ang) * radius * 0.28).toFloat(),
                        (sin(ang) * radius * 0.28).toFloat(),
                        max(1.2f, radius * 0.06f),
                        fillPaint
                    )
                }
            } else {
                fillPaint.color = withAlpha(stemColor, if (dark) 0.88f else 0.82f)
                canvas.drawCircle(0f, 0f, radius * 0.22f, fillPaint)
            }
            canvas.restore()
        }

        fun drawTaperedBezier(
            x0: Float, y0: Float, cx1: Float, cy1: Float,
            cx2: Float, cy2: Float, x1: Float, y1: Float,
            wStart: Float, wEnd: Float, alpha: Float
        ) {
            val segs = 28
            strokePaint.color = withAlpha(stemColor, alpha)
            var px = x0
            var py = y0
            for (i in 1..segs) {
                val t = i.toFloat() / segs
                val mt = 1f - t
                val nx = mt * mt * mt * x0 + 3f * mt * mt * t * cx1 + 3f * mt * t * t * cx2 + t * t * t * x1
                val ny = mt * mt * mt * y0 + 3f * mt * mt * t * cy1 + 3f * mt * t * t * cy2 + t * t * t * y1
                strokePaint.strokeWidth = wStart + (wEnd - wStart) * t
                canvas.drawLine(px, py, nx, ny, strokePaint)
                px = nx
                py = ny
            }
        }

        fun drawSeedPod(x: Float, y: Float, rotRad: Float, alpha: Float) {
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(radToDeg(rotRad))
            strokePaint.color = withAlpha(stemColor, alpha * 0.85f)
            fillPaint.color = withAlpha(stemColor, alpha * 0.32f)
            strokePaint.strokeWidth = 1.1f
            val pod = Path().apply {
                moveTo(0f, 0f)
                quadTo(6f, -3.2f, 13f, 0f)
                quadTo(6f, 3.2f, 0f, 0f)
                close()
            }
            canvas.drawPath(pod, fillPaint)
            canvas.drawPath(pod, strokePaint)
            canvas.drawLine(13f, 0f, 17f, -1.2f, strokePaint)
            canvas.restore()
        }

        fun drawAccentCornerSprig(cx: Float, cy: Float, angleRad: Float, detailLevel: Int, alpha: Float) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(radToDeg(angleRad))
            when (detailLevel) {
                0 -> {
                    drawCraftLeaf(22f, -4f, 19f, 7f, -0.35f, alpha * 0.8f, 0)
                    drawCraftLeaf(22f, 4f, 17f, 6.5f, 0.35f, alpha * 0.72f, 0)
                }
                1 -> {
                    drawCraftLeaf(24f, -6f, 22f, 8.2f, -0.38f, alpha * 0.85f, 1)
                    drawCraftLeaf(24f, 6f, 20f, 7.5f, 0.38f, alpha * 0.78f, 1)
                    drawCraftBud(42f, 0f, 4.0f, 0f, alpha * 0.9f, 1)
                }
                else -> {
                    strokePaint.color = withAlpha(stemColor, alpha * 0.85f)
                    strokePaint.strokeWidth = 1.6f
                    val twig = Path().apply { moveTo(4f, 0f); quadTo(26f, -3f, 46f, 0f) }
                    canvas.drawPath(twig, strokePaint)
                    drawCraftLeaf(18f, -3f, 21f, 7.6f, -0.48f, alpha * 0.88f, 2)
                    drawCraftLeaf(24f, 3f, 20f, 7.2f, 0.44f, alpha * 0.82f, 2)
                    drawCraftLeaf(34f, -2f, 14f, 5.2f, -0.30f, alpha * 0.80f, 2)
                    drawCraftBud(46f, 0f, 4.2f, 0.08f, alpha * 0.92f, 2)
                    drawSeedPod(30f, 5f, 0.65f, alpha * 0.82f)
                }
            }
            canvas.restore()
        }

        fun drawCornerBotanical(flipped: Boolean) {
            canvas.save()
            if (flipped) {
                canvas.translate(LOGICAL, LOGICAL)
                canvas.rotate(180f)
            }
            val alpha = if (dark) 0.88f else 0.84f
            val halfPi = (PI / 2.0).toFloat()
            val quarterPi = (PI / 4.0).toFloat()
            val hFlip = if (flipped) 0.05f else 0f
            val vFlip = if (flipped) -0.05f else 0f

            when (intensity) {
                PostcardBorderIntensity.LIGHT -> {
                    drawTaperedBezier(44f, 48f, 128f, 36f, 240f, 56f, 375f, 44f, 2.8f, 1.5f, alpha)
                    drawTaperedBezier(48f, 44f, 36f, 128f, 56f, 240f, 44f, 375f, 2.8f, 1.5f, alpha)
                    val hL = arrayOf(
                        floatArrayOf(124f, 42f, 30f, 9.5f, -0.44f),
                        floatArrayOf(192f, 48f, 29f, 9f, 0.46f),
                        floatArrayOf(268f, 50f, 26f, 8.5f, -0.40f),
                        floatArrayOf(326f, 47f, 22f, 7.5f, 0.34f)
                    )
                    for (l in hL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + hFlip, alpha, 0)
                    val vL = arrayOf(
                        floatArrayOf(42f, 126f, 30f, 9.5f, halfPi + 0.44f),
                        floatArrayOf(48f, 196f, 29f, 9f, halfPi - 0.46f),
                        floatArrayOf(50f, 272f, 26f, 8.5f, halfPi + 0.40f),
                        floatArrayOf(47f, 330f, 22f, 7.5f, halfPi - 0.34f)
                    )
                    for (l in vL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + vFlip, alpha, 0)
                    drawCraftFlower(56f, 56f, 21f, 5, 0)
                    drawCraftFlower(228f, 44f, 14f, 5, 0)
                    drawCraftBud(42f, 232f, 4.4f, 0f, alpha, 0)
                }
                PostcardBorderIntensity.REGULAR -> {
                    drawTaperedBezier(44f, 48f, 130f, 32f, 260f, 62f, 440f, 44f, 3.0f, 1.5f, alpha)
                    drawTaperedBezier(48f, 44f, 32f, 136f, 62f, 270f, 44f, 440f, 3.0f, 1.5f, alpha)
                    drawTaperedBezier(52f, 52f, 68f, 63f, 76f, 73f, 84f, 83f, 2.1f, 1.1f, alpha * 0.92f)
                    val hFlip2 = if (flipped) 0.06f else 0f
                    val hL = arrayOf(
                        floatArrayOf(115f, 40f, 33f, 10.5f, -0.45f),
                        floatArrayOf(148f, 45f, 35f, 10.5f, 0.52f),
                        floatArrayOf(212f, 52f, 33f, 10f, -0.52f),
                        floatArrayOf(262f, 54f, 31f, 9.5f, 0.42f),
                        floatArrayOf(322f, 52f, 29f, 9f, -0.42f),
                        floatArrayOf(368f, 49f, 25f, 8.2f, 0.36f),
                        floatArrayOf(412f, 46f, 21f, 7.2f, -0.25f)
                    )
                    for (l in hL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + hFlip2, alpha, 0)
                    val vL = arrayOf(
                        floatArrayOf(40f, 120f, 33f, 10.5f, halfPi + 0.48f),
                        floatArrayOf(45f, 158f, 35f, 10.5f, halfPi - 0.50f),
                        floatArrayOf(52f, 222f, 33f, 10f, halfPi + 0.48f),
                        floatArrayOf(54f, 274f, 31f, 9.5f, halfPi - 0.42f),
                        floatArrayOf(50f, 336f, 27f, 8.8f, halfPi + 0.38f),
                        floatArrayOf(47f, 386f, 23f, 7.8f, halfPi - 0.32f)
                    )
                    for (l in vL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + vFlip, alpha, 0)
                    drawCraftFlower(56f, 56f, 22.5f, 5, 0)
                    drawCraftFlower(184f, 42f, 15.5f, 5, 0)
                    drawCraftFlower(44f, 192f, 15.5f, 5, 0)
                    drawCraftBud(295f, 42f, 5.0f, 0f, alpha, 0)
                    drawCraftBud(392f, 38f, 4.0f, 0f, alpha, 0)
                    drawCraftBud(38f, 306f, 5.0f, 0f, alpha, 0)
                    drawCraftBud(84f, 84f, 5.4f, 0f, alpha, 0)
                }
                PostcardBorderIntensity.FINE -> {
                    drawTaperedBezier(44f, 48f, 130f, 32f, 260f, 62f, 446f, 44f, 3.1f, 1.4f, alpha)
                    drawTaperedBezier(48f, 44f, 32f, 136f, 62f, 270f, 44f, 446f, 3.1f, 1.4f, alpha)
                    drawTaperedBezier(140f, 43f, 168f, 28f, 192f, 24f, 218f, 28f, 1.8f, 0.9f, alpha * 0.9f)
                    drawTaperedBezier(254f, 53f, 278f, 66f, 302f, 72f, 330f, 68f, 1.6f, 0.85f, alpha * 0.88f)
                    drawTaperedBezier(43f, 146f, 26f, 174f, 24f, 198f, 28f, 224f, 1.8f, 0.9f, alpha * 0.9f)
                    drawTaperedBezier(53f, 260f, 68f, 286f, 73f, 312f, 68f, 340f, 1.6f, 0.85f, alpha * 0.88f)
                    drawTaperedBezier(52f, 52f, 68f, 62f, 76f, 74f, 84f, 84f, 2.0f, 1.0f, alpha * 0.92f)

                    val hL = arrayOf(
                        floatArrayOf(112f, 40f, 32f, 10.5f, -0.46f),
                        floatArrayOf(148f, 45f, 34f, 10.5f, 0.50f),
                        floatArrayOf(212f, 51f, 32f, 10f, -0.50f),
                        floatArrayOf(262f, 54f, 30f, 9.5f, 0.40f),
                        floatArrayOf(322f, 52f, 28f, 9f, -0.40f),
                        floatArrayOf(372f, 48f, 24f, 8f, 0.34f),
                        floatArrayOf(416f, 46f, 20f, 7f, -0.24f)
                    )
                    for (l in hL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + hFlip, alpha, 1)
                    val vL = arrayOf(
                        floatArrayOf(40f, 116f, 32f, 10.5f, halfPi + 0.46f),
                        floatArrayOf(45f, 156f, 34f, 10.5f, halfPi - 0.48f),
                        floatArrayOf(51f, 220f, 32f, 10f, halfPi + 0.46f),
                        floatArrayOf(54f, 272f, 30f, 9.5f, halfPi - 0.40f),
                        floatArrayOf(50f, 332f, 26f, 8.5f, halfPi + 0.36f),
                        floatArrayOf(47f, 384f, 22f, 7.5f, halfPi - 0.30f)
                    )
                    for (l in vL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + vFlip, alpha, 1)

                    drawCraftFlower(56f, 56f, 22f, 5, 1)
                    drawCraftFlower(186f, 42f, 15f, 5, 1)
                    drawCraftFlower(44f, 192f, 15f, 5, 1)
                    drawCraftBud(218f, 28f, 4.6f, -0.15f, alpha, 1)
                    drawCraftBud(330f, 68f, 4.2f, 0.22f, alpha, 1)
                    drawCraftBud(28f, 224f, 4.6f, halfPi + 0.15f, alpha, 1)
                    drawCraftBud(68f, 340f, 4.2f, halfPi - 0.22f, alpha, 1)
                    drawCraftBud(84f, 84f, 5.0f, quarterPi, alpha, 1)
                }
                PostcardBorderIntensity.INTRICATE -> {
                    drawTaperedBezier(44f, 48f, 132f, 30f, 264f, 62f, 452f, 44f, 3.2f, 1.15f, alpha)
                    drawTaperedBezier(48f, 44f, 30f, 136f, 62f, 272f, 44f, 452f, 3.2f, 1.15f, alpha)

                    drawTaperedBezier(102f, 41f, 126f, 24f, 150f, 20f, 174f, 24f, 1.75f, 0.85f, alpha * 0.92f)
                    drawTaperedBezier(164f, 46f, 188f, 66f, 214f, 76f, 244f, 72f, 1.7f, 0.8f, alpha * 0.90f)
                    drawTaperedBezier(258f, 53f, 286f, 30f, 314f, 22f, 344f, 26f, 1.55f, 0.75f, alpha * 0.88f)
                    drawTaperedBezier(338f, 50f, 362f, 68f, 386f, 72f, 412f, 66f, 1.35f, 0.70f, alpha * 0.85f)
                    drawTaperedBezier(206f, 70f, 222f, 82f, 240f, 84f, 258f, 79f, 1.0f, 0.55f, alpha * 0.78f)
                    drawTaperedBezier(302f, 26f, 316f, 18f, 330f, 16f, 342f, 19f, 0.95f, 0.55f, alpha * 0.75f)

                    drawTaperedBezier(41f, 106f, 22f, 132f, 20f, 156f, 24f, 180f, 1.75f, 0.85f, alpha * 0.92f)
                    drawTaperedBezier(46f, 170f, 68f, 194f, 76f, 220f, 72f, 250f, 1.7f, 0.8f, alpha * 0.90f)
                    drawTaperedBezier(53f, 264f, 28f, 292f, 22f, 320f, 26f, 350f, 1.55f, 0.75f, alpha * 0.88f)
                    drawTaperedBezier(50f, 344f, 68f, 368f, 72f, 392f, 66f, 418f, 1.35f, 0.70f, alpha * 0.85f)
                    drawTaperedBezier(70f, 214f, 82f, 232f, 84f, 250f, 79f, 268f, 1.0f, 0.55f, alpha * 0.78f)

                    drawTaperedBezier(52f, 52f, 66f, 62f, 74f, 72f, 83f, 83f, 1.9f, 0.85f, alpha * 0.92f)
                    drawTaperedBezier(66f, 62f, 78f, 56f, 86f, 58f, 90f, 64f, 1.05f, 0.6f, alpha * 0.8f)

                    // 줄기 마디 · 턱잎
                    strokePaint.color = withAlpha(stemColor, alpha * 0.85f)
                    strokePaint.strokeWidth = 1.1f
                    val nodes = arrayOf(
                        floatArrayOf(102f, 41f, -0.3f), floatArrayOf(164f, 46f, 0.3f),
                        floatArrayOf(258f, 53f, -0.25f), floatArrayOf(338f, 50f, 0.25f),
                        floatArrayOf(41f, 106f, 1.3f), floatArrayOf(46f, 170f, 1.8f),
                        floatArrayOf(53f, 264f, 1.3f), floatArrayOf(50f, 344f, 1.8f)
                    )
                    for (n in nodes) {
                        canvas.save()
                        canvas.translate(n[0], n[1])
                        canvas.rotate(radToDeg(n[2]))
                        canvas.drawLine(-2f, 0f, 6f, -5f, strokePaint)
                        canvas.drawLine(-2f, 0f, 6f, 5f, strokePaint)
                        canvas.restore()
                    }

                    val hL = arrayOf(
                        floatArrayOf(110f, 40f, 32f, 10f, -0.48f),
                        floatArrayOf(146f, 44f, 33f, 10.2f, 0.52f),
                        floatArrayOf(192f, 63f, 22f, 7.2f, 0.38f),
                        floatArrayOf(214f, 51f, 31f, 9.8f, -0.52f),
                        floatArrayOf(262f, 54f, 29f, 9.2f, 0.42f),
                        floatArrayOf(292f, 32f, 20f, 6.6f, -0.40f),
                        floatArrayOf(322f, 52f, 27f, 8.6f, -0.42f),
                        floatArrayOf(372f, 48f, 23f, 7.5f, 0.34f),
                        floatArrayOf(418f, 45f, 18f, 6.2f, -0.22f)
                    )
                    for (l in hL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + hFlip, alpha, 2)
                    val vL = arrayOf(
                        floatArrayOf(40f, 114f, 32f, 10f, halfPi + 0.48f),
                        floatArrayOf(45f, 152f, 33f, 10.2f, halfPi - 0.52f),
                        floatArrayOf(63f, 198f, 22f, 7.2f, halfPi - 0.36f),
                        floatArrayOf(51f, 220f, 31f, 9.8f, halfPi + 0.50f),
                        floatArrayOf(54f, 272f, 29f, 9.2f, halfPi - 0.42f),
                        floatArrayOf(32f, 300f, 20f, 6.6f, halfPi + 0.40f),
                        floatArrayOf(50f, 332f, 25f, 8.2f, halfPi + 0.38f),
                        floatArrayOf(47f, 384f, 21f, 7.0f, halfPi - 0.30f),
                        floatArrayOf(45f, 424f, 17f, 5.8f, halfPi + 0.22f)
                    )
                    for (l in vL) drawCraftLeaf(l[0], l[1], l[2], l[3], l[4] + vFlip, alpha, 2)

                    drawCraftFlower(56f, 56f, 22.5f, 5, 2)
                    drawCraftFlower(186f, 42f, 15.5f, 5, 2)
                    drawCraftFlower(44f, 192f, 15.5f, 5, 2)
                    drawCraftBud(174f, 24f, 4.4f, -0.10f, alpha, 2)
                    drawCraftBud(244f, 72f, 4.4f, 0.14f, alpha, 2)
                    drawCraftBud(344f, 26f, 4.0f, -0.08f, alpha, 2)
                    drawCraftBud(412f, 66f, 3.6f, 0.10f, alpha, 2)
                    drawCraftBud(24f, 180f, 4.4f, halfPi + 0.10f, alpha, 2)
                    drawCraftBud(72f, 250f, 4.4f, halfPi - 0.14f, alpha, 2)
                    drawCraftBud(26f, 350f, 4.0f, halfPi + 0.08f, alpha, 2)
                    drawCraftBud(66f, 418f, 3.6f, halfPi - 0.10f, alpha, 2)
                    drawCraftBud(83f, 83f, 4.6f, quarterPi, alpha, 2)
                    drawSeedPod(258f, 79f, 0.22f, alpha)
                    drawSeedPod(342f, 19f, -0.18f, alpha)
                    drawSeedPod(79f, 268f, halfPi - 0.20f, alpha)
                    drawSeedPod(90f, 64f, 0.65f, alpha)
                }
            }
            canvas.restore()
        }

        val f = 44f
        val lineGap = if (intensity == PostcardBorderIntensity.LIGHT) 388f else 458f
        val lineW = when (intensity) {
            PostcardBorderIntensity.INTRICATE -> 2.1f
            PostcardBorderIntensity.LIGHT -> 2.4f
            else -> 2.7f
        }
        strokePaint.color = withAlpha(stemColor, if (dark) 0.52f else 0.44f)
        strokePaint.strokeWidth = lineW
        val framePath1 = Path().apply {
            moveTo(lineGap, f)
            lineTo(LOGICAL - f, f)
            lineTo(LOGICAL - f, LOGICAL - lineGap)
        }
        val framePath2 = Path().apply {
            moveTo(f, lineGap)
            lineTo(f, LOGICAL - f)
            lineTo(LOGICAL - lineGap, LOGICAL - f)
        }
        canvas.drawPath(framePath1, strokePaint)
        canvas.drawPath(framePath2, strokePaint)

        if (intensity == PostcardBorderIntensity.INTRICATE) {
            strokePaint.color = withAlpha(stemColor, if (dark) 0.28f else 0.22f)
            strokePaint.strokeWidth = 1.25f
            val inner1 = Path().apply {
                moveTo(lineGap + 30f, f + 10f)
                lineTo(LOGICAL - f - 10f, f + 10f)
                lineTo(LOGICAL - f - 10f, LOGICAL - lineGap - 30f)
            }
            val inner2 = Path().apply {
                moveTo(f + 10f, lineGap + 30f)
                lineTo(f + 10f, LOGICAL - f - 10f)
                lineTo(LOGICAL - lineGap - 30f, LOGICAL - f - 10f)
            }
            canvas.drawPath(inner1, strokePaint)
            canvas.drawPath(inner2, strokePaint)
        }

        val sprigDetail = when (intensity) {
            PostcardBorderIntensity.INTRICATE -> 2
            PostcardBorderIntensity.FINE -> 1
            else -> 0
        }
        val sprigAlpha = if (dark) 0.80f else 0.74f
        drawAccentCornerSprig(LOGICAL - f, f, (PI * 0.75).toFloat(), sprigDetail, sprigAlpha)
        drawAccentCornerSprig(f, LOGICAL - f, (-PI * 0.25).toFloat(), sprigDetail, sprigAlpha)
        drawCornerBotanical(flipped = false)
        drawCornerBotanical(flipped = true)
    }

    /* =========================================================================
     * ⑤ 색연필 네 변 (COLORED_PENCIL_FOUR) — 4단계 세공 + A8 종이 결 타일
     * ========================================================================= */
    private val grainTileLock = Any()
    private var coloredPencilGrainStd: Bitmap? = null
    private var coloredPencilGrainFine: Bitmap? = null

    private fun generateColoredPencilGrainAlpha(fineMode: Boolean): ByteArray {
        val n = GRAIN_TILE_SIZE
        val out = ByteArray(n * n)

        fun hash2(x: Int, y: Int): Float {
            var h = x * 374761393 + y * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return ((h.toLong() and 0xFFFF_FFFFL).toFloat()) / 4294967296f
        }

        fun tileNoise(x: Int, y: Int, px: Int, py: Int, sx: Float, sy: Float, layer: Int): Float {
            val u = ((x + 0.5f) * px) / n + sx
            val v = ((y + 0.5f) * py) / n + sy
            val xi = floor(u).toInt()
            val yi = floor(v).toInt()
            val xf = u - xi
            val yf = v - yi
            val fx = xf * xf * (3f - 2f * xf)
            val fy = yf * yf * (3f - 2f * yf)
            val x0 = Math.floorMod(xi, px)
            val x1 = (x0 + 1) % px
            val y0 = Math.floorMod(yi, py)
            val y1 = (y0 + 1) % py
            val salt = layer * 1013
            val a = hash2(x0 + salt, y0 - salt)
            val b = hash2(x1 + salt, y0 - salt)
            val c0 = hash2(x0 + salt, y1 - salt)
            val d0 = hash2(x1 + salt, y1 - salt)
            return a + (b - a) * fx + (c0 - a) * fy + (a - b - c0 + d0) * fx * fy
        }

        fun stretch(v: Float, g: Float): Float = ((v - 0.5f) * g + 0.5f).coerceIn(0f, 1f)
        fun smoothStep(e0: Float, e1: Float, x: Float): Float {
            val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        val strength = 0.85f
        val threshold = 0.46f * strength
        val softness = 0.16f
        val peakGain = 0.22f
        val jitter = 0.30f * strength

        for (y in 0 until n) {
            for (x in 0 until n) {
                val f = stretch(
                    0.62f * tileNoise(x, y, 80, 80, 0f, 0f, 1) +
                        0.38f * tileNoise(x, y, 128, 128, 17.3f, 5.1f, 2),
                    2.1f
                )
                val q = stretch(
                    0.6f * tileNoise(x, y, 24, 64, 0f, 0f, 3) +
                        0.4f * tileNoise(x, y, 48, 20, 3.7f, 9.2f, 4),
                    2.2f
                )
                val g = 0.34f * f + 0.66f * q
                var a = smoothStep(threshold - softness, threshold + softness, g) *
                    (1f - peakGain + peakGain * g)
                val blotch = 0.5f * q + 0.5f * tileNoise(x, y, 16, 16, 11.1f, 4.4f, 5)
                a *= 1f + jitter * (blotch - 0.5f) * 1.6f
                out[y * n + x] = (a.coerceIn(0f, 1f) * 255f).roundToInt().toByte()
            }
        }

        if (fineMode) {
            val rng = Mulberry32(911 * 67 + 577)
            for (i in 0 until 420) {
                val px = (rng.nextFloat() * n).toInt().coerceIn(0, n - 1)
                val py = (rng.nextFloat() * n).toInt().coerceIn(0, n - 1)
                val idx = py * n + px
                val cur = out[idx].toInt() and 0xFF
                val boosted = (cur + ((255 - cur) * 0.72f).roundToInt()).coerceIn(0, 255)
                out[idx] = boosted.toByte()
            }
        }
        return out
    }

    private fun coloredPencilGrainTile(fineMode: Boolean): Bitmap = synchronized(grainTileLock) {
        val existing = if (fineMode) coloredPencilGrainFine else coloredPencilGrainStd
        if (existing != null) return@synchronized existing
        val created = Bitmap.createBitmap(GRAIN_TILE_SIZE, GRAIN_TILE_SIZE, Bitmap.Config.ALPHA_8).apply {
            copyPixelsFromBuffer(ByteBuffer.wrap(generateColoredPencilGrainAlpha(fineMode)))
            setHasMipMap(true)
            prepareToDraw()
        }
        if (fineMode) coloredPencilGrainFine = created else coloredPencilGrainStd = created
        created
    }

    private fun coloredPencilShader(fineMode: Boolean, ox: Float = 0f, oy: Float = 0f): BitmapShader =
        BitmapShader(coloredPencilGrainTile(fineMode), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            if (ox != 0f || oy != 0f) {
                setLocalMatrix(Matrix().apply { setTranslate(ox, oy) })
            }
        }

    private fun drawColoredPencilFour(
        canvas: Canvas,
        bgArgb: Long,
        toneId: String,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val tone = PostcardBorderSpec.resolveTone(PostcardBorderStyle.COLORED_PENCIL_FOUR, toneId)
            ?: PostcardBorderStyle.COLORED_PENCIL_FOUR.tones.first()
        val mainBase = tone.primaryArgb!!.toInt()
        val subBase = tone.secondaryArgb!!.toInt()
        val mainColor = if (dark) mixColor(mainBase, 0xFFF5E8CCL.toInt(), 0.65f) else mainBase
        val subColor = if (dark) mixColor(subBase, 0xFFE8C8ACL.toInt(), 0.60f) else subBase
        val fineMain = intensity == PostcardBorderIntensity.INTRICATE

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        fun drawHandEdge(
            x0: Float, y0: Float, x1: Float, y1: Float,
            baseWidth: Float, seed: Int,
            color: Int, fineGrain: Boolean, alphaScale: Float,
            dashed: Boolean = false,
            passes: Int = 2,
            overdrawTraces: Int = 1,
            pigmentSpecks: Boolean = false
        ) {
            val dx = x1 - x0
            val dy = y1 - y0
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            val steps = 84

            val xs = FloatArray(steps + 1)
            val ys = FloatArray(steps + 1)
            val ws = FloatArray(steps + 1)
            val alphas = FloatArray(steps + 1)

            for (trace in 0 until overdrawTraces) {
                val rng = Mulberry32(seed + trace * 313)
                val p1 = rng.nextFloat() * (PI * 2.0).toFloat()
                val p2 = rng.nextFloat() * (PI * 2.0).toFloat()
                val drift1 = (rng.nextFloat() - 0.5f) * 6.2f
                val drift2 = (rng.nextFloat() - 0.5f) * 3.4f
                val traceOff = when (trace) {
                    0 -> 0f
                    1 -> 2.4f
                    else -> -2.2f
                }
                val traceWidthMul = when (trace) {
                    0 -> 1.0f
                    1 -> 0.62f
                    else -> 0.42f
                }
                val traceAlphaMul = when (trace) {
                    0 -> 1.0f
                    1 -> 0.58f
                    else -> 0.44f
                }

                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val endEdge = min(min(1f, t / 0.065f), min(1f, (1f - t) / 0.075f)).coerceAtLeast(0f)
                    val endTaper = endEdge.toDouble().pow(0.55).toFloat()
                    val breath = 0.86f + 0.22f * sin(t * PI * 2.4 + p1).toFloat() + 0.09f * cos(t * PI * 5.2 + p2).toFloat()
                    val wobble = drift1 * sin(t * PI * 1.6 + p1).toFloat() +
                        drift2 * sin(t * PI * 4.2 + p2).toFloat() +
                        (rng.nextFloat() - 0.5f) * 1.4f
                    xs[i] = x0 + dx * t + nx * (wobble + traceOff)
                    ys[i] = y0 + dy * t + ny * (wobble + traceOff)
                    ws[i] = baseWidth * traceWidthMul * (0.45f + 0.55f * endTaper) * breath
                    alphas[i] = (0.35f + 0.65f * endTaper) * alphaScale * traceAlphaMul
                }

                for (pass in 0 until passes) {
                    val passAlpha = if (pass == 0) 0.86f else 0.34f
                    val ox = if (pass == 0) 0f else ((seed + trace * 19) % 73) * 2.3f
                    val oy = if (pass == 0) 0f else (((seed + trace * 19) * 7) % 67) * 2.1f
                    val jitterOff = if (pass == 0) 0f else 1.3f

                    strokePaint.color = color
                    strokePaint.shader = coloredPencilShader(fineGrain, ox, oy)

                    for (i in 0 until steps) {
                        if (dashed && i % 3 == 2) continue
                        val segAlpha = (alphas[i] * passAlpha).coerceIn(0.10f, 1f)
                        strokePaint.alpha = (segAlpha * 255f).roundToInt()
                        strokePaint.strokeWidth = ws[i] * if (pass == 0) 1f else 0.82f
                        canvas.drawLine(
                            xs[i] + nx * jitterOff,
                            ys[i] + ny * jitterOff,
                            xs[i + 1] + nx * jitterOff,
                            ys[i + 1] + ny * jitterOff,
                            strokePaint
                        )
                    }
                }
            }

            if (pigmentSpecks) {
                val rng = Mulberry32(seed + 9991)
                fillPaint.color = withAlpha(color, if (dark) 0.44f else 0.36f)
                for (i in 0 until 160) {
                    val t = 0.02f + rng.nextFloat() * 0.96f
                    val spread = (rng.nextFloat() - 0.5f) * (baseWidth * 1.35f)
                    val sx = x0 + dx * t + nx * spread
                    val sy = y0 + dy * t + ny * spread
                    val sz = 1.3f + rng.nextFloat() * 1.4f
                    canvas.drawRect(sx, sy, sx + sz, sy + sz, fillPaint)
                }
            }
        }

        fun drawFourMain(w: Float, alpha: Float, passes: Int, traces: Int, specks: Boolean) {
            drawHandEdge(26f, 46f, LOGICAL - 24f, 44f, w, 501, mainColor, fineMain, alpha, passes = passes, overdrawTraces = traces, pigmentSpecks = specks)
            drawHandEdge(22f, LOGICAL - 45f, LOGICAL - 28f, LOGICAL - 47f, w, 502, mainColor, fineMain, alpha, passes = passes, overdrawTraces = traces, pigmentSpecks = specks)
            drawHandEdge(46f, 24f, 48f, LOGICAL - 22f, w, 503, mainColor, fineMain, alpha, passes = passes, overdrawTraces = traces, pigmentSpecks = specks)
            drawHandEdge(LOGICAL - 46f, 26f, LOGICAL - 44f, LOGICAL - 24f, w, 504, mainColor, fineMain, alpha, passes = passes, overdrawTraces = traces, pigmentSpecks = specks)
        }

        fun drawFourSub(w: Float, alpha: Float, traces: Int = 1) {
            drawHandEdge(72f, 67f, LOGICAL - 70f, 68f, w, 601, subColor, false, alpha, dashed = true, passes = 2, overdrawTraces = traces)
            drawHandEdge(70f, LOGICAL - 67f, LOGICAL - 72f, LOGICAL - 66f, w, 602, subColor, false, alpha, dashed = true, passes = 2, overdrawTraces = traces)
            drawHandEdge(67f, 72f, 68f, LOGICAL - 70f, w, 603, subColor, false, alpha, dashed = true, passes = 2, overdrawTraces = traces)
            drawHandEdge(LOGICAL - 67f, 70f, LOGICAL - 66f, LOGICAL - 72f, w, 604, subColor, false, alpha, dashed = true, passes = 2, overdrawTraces = traces)
        }

        when (intensity) {
            PostcardBorderIntensity.LIGHT ->
                drawFourMain(10.0f, 0.78f, passes = 1, traces = 1, specks = false)
            PostcardBorderIntensity.REGULAR ->
                drawFourMain(11.2f, 0.86f, passes = 2, traces = 2, specks = false)
            PostcardBorderIntensity.FINE -> {
                drawFourMain(11.4f, 0.86f, passes = 2, traces = 2, specks = false)
                drawFourSub(5.2f, 0.68f, traces = 1)
            }
            PostcardBorderIntensity.INTRICATE -> {
                drawFourMain(11.4f, 0.86f, passes = 2, traces = 3, specks = true)
                drawFourSub(4.8f, 0.72f, traces = 2)
                // 모서리 가벼운 크로스 스침
                val corners = arrayOf(
                    floatArrayOf(46f, 46f, 1f, 1f),
                    floatArrayOf(LOGICAL - 46f, 46f, -1f, 1f),
                    floatArrayOf(LOGICAL - 46f, LOGICAL - 46f, -1f, -1f),
                    floatArrayOf(46f, LOGICAL - 46f, 1f, -1f)
                )
                strokePaint.color = mainColor
                strokePaint.shader = coloredPencilShader(fineMain)
                for (c in corners) {
                    val cx = c[0]
                    val cy = c[1]
                    val sx = c[2]
                    val sy = c[3]
                    for (k in 0 until 3) {
                        strokePaint.alpha = ((0.42f - k * 0.08f) * 255f).roundToInt()
                        strokePaint.strokeWidth = 2.6f - k * 0.4f
                        val off = 8f + k * 7f
                        canvas.drawLine(
                            cx + sx * (off - 6f), cy + sy * (off + 12f),
                            cx + sx * (off + 12f), cy + sy * (off - 6f),
                            strokePaint
                        )
                    }
                }
            }
        }
        strokePaint.shader = null
    }

    /* =========================================================================
     * ⑥ 리소 2도 어긋남 (RISO_OFFSET) — 15°/75° 망점 + minSdk 26 안전 오버프린트
     * ========================================================================= */
    private data class RisoTileKey(
        val color: Int,
        val alphaStep: Int,
        val angleDeg: Int,
        val intensity: PostcardBorderIntensity
    )

    private val risoTileCache = object : LinkedHashMap<RisoTileKey, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<RisoTileKey, Bitmap>?): Boolean =
            size > MAX_RISO_SHADER_CACHE
    }

    private fun risoHalftoneShader(
        color: Int,
        alpha: Float,
        angleDeg: Int,
        intensity: PostcardBorderIntensity
    ): BitmapShader {
        val alphaStep = (alpha * 100f).roundToInt()
        val key = RisoTileKey(color, alphaStep, angleDeg, intensity)
        val tile = synchronized(risoTileCache) {
            risoTileCache.getOrPut(key) {
                buildRisoHalftoneTile(color, alpha, angleDeg, intensity)
            }
        }
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun buildRisoHalftoneTile(
        color: Int,
        alpha: Float,
        angleDeg: Int,
        intensity: PostcardBorderIntensity
    ): Bitmap {
        val s = RISO_TILE_SIZE
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val g = Canvas(bmp)
        val r = Color.red(color)
        val gr = Color.green(color)
        val b = Color.blue(color)
        val rng = Mulberry32(angleDeg * 1301 + r * 31 + gr * 17 + b + intensity.ordinal * 73)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        if (intensity == PostcardBorderIntensity.LIGHT) {
            fillPaint.color = withAlpha(color, alpha * 0.80f)
            g.drawRect(0f, 0f, s.toFloat(), s.toFloat(), fillPaint)
            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            for (i in 0 until 40) {
                val px = rng.nextFloat() * s
                val py = rng.nextFloat() * s
                g.drawRect(px, py, px + 1.1f, py + 1.1f, clearPaint)
            }
        } else {
            val baseFill = when (intensity) {
                PostcardBorderIntensity.INTRICATE -> alpha * 0.56f
                PostcardBorderIntensity.FINE -> alpha * 0.64f
                else -> alpha * 0.70f
            }
            fillPaint.color = withAlpha(color, baseFill)
            g.drawRect(0f, 0f, s.toFloat(), s.toFloat(), fillPaint)

            val rad = Math.toRadians(angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val pitch = when (intensity) {
                PostcardBorderIntensity.INTRICATE -> 5.0f
                PostcardBorderIntensity.FINE -> 6.0f
                else -> 7.0f
            }
            val dotR = when (intensity) {
                PostcardBorderIntensity.INTRICATE -> 1.40f
                PostcardBorderIntensity.FINE -> 1.65f
                else -> 1.80f
            }
            fillPaint.color = withAlpha(color, min(1f, alpha * 1.08f))
            var gy = -s.toFloat()
            while (gy < s * 2f) {
                var gx = -s.toFloat()
                while (gx < s * 2f) {
                    val rx = gx * cosA - gy * sinA
                    val ry = gx * sinA + gy * cosA
                    val mx = ((rx % s) + s) % s
                    val my = ((ry % s) + s) % s
                    if (rng.nextFloat() > 0.12f) {
                        g.drawCircle(mx, my, dotR * (0.88f + rng.nextFloat() * 0.24f), fillPaint)
                    }
                    gx += pitch
                }
                gy += pitch
            }
        }
        return bmp
    }

    private fun drawRisoOffset(
        canvas: Canvas,
        bgArgb: Long,
        toneId: String,
        intensity: PostcardBorderIntensity
    ) {
        val dark = isDarkBackground(bgArgb)
        val tone = PostcardBorderSpec.resolveTone(PostcardBorderStyle.RISO_OFFSET, toneId)
            ?: PostcardBorderStyle.RISO_OFFSET.tones.first()
        val raw1 = tone.primaryArgb!!.toInt()
        val raw2 = tone.secondaryArgb!!.toInt()
        val plate1Color = if (dark) mixColor(raw1, Color.WHITE, 0.34f) else raw1
        val plate2Color = if (dark) mixColor(raw2, Color.WHITE, 0.30f) else raw2
        val overprintColor = if (dark) {
            screenColor(plate1Color, plate2Color)
        } else {
            tone.overprintArgb?.toInt() ?: multiplyColor(plate1Color, plate2Color)
        }

        val alpha1 = if (dark) 0.68f else 0.60f
        val alpha2 = if (dark) 0.86f else 0.80f
        val pat1 = risoHalftoneShader(plate1Color, alpha1, 15, intensity)
        val pat2 = risoHalftoneShader(plate2Color, alpha2, 75, intensity)
        val patOver = risoHalftoneShader(overprintColor, if (dark) 0.90f else 0.88f, 75, intensity)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.MITER
        }

        fun makePlate1Ring(o1: Float, w1: Float): Path {
            val i1 = o1 + w1
            return Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(o1, o1, LOGICAL - o1, LOGICAL - o1, Path.Direction.CW)
                addRect(i1, i1, LOGICAL - i1, LOGICAL - i1, Path.Direction.CW)
            }
        }

        fun drawPlate2Geometry(shader: BitmapShader, dx: Float, dy: Float, drawAction: () -> Unit) {
            fillPaint.shader = shader
            strokePaint.shader = shader
            canvas.save()
            canvas.translate(dx, dy)
            drawAction()
            canvas.restore()
        }

        fun renderWithOverprint(plate1Clip: Path, dx: Float, dy: Float, plate2Draw: () -> Unit) {
            // 2판 기본 인쇄
            drawPlate2Geometry(pat2, dx, dy, plate2Draw)
            // 1판과 2판이 겹치는 교집합에만 리소 오버프린트 혼색 적용 (minSdk 26 HW/SW 100% 일치)
            canvas.save()
            canvas.clipPath(plate1Clip)
            drawPlate2Geometry(patOver, dx, dy, plate2Draw)
            canvas.restore()
        }

        when (intensity) {
            PostcardBorderIntensity.LIGHT -> {
                val o1 = 36f
                val w1 = 18f
                val ring = makePlate1Ring(o1, w1)
                fillPaint.shader = pat1
                canvas.drawPath(ring, fillPaint)

                renderWithOverprint(ring, 6f, 5f) {
                    strokePaint.strokeWidth = 4.6f
                    canvas.drawRect(o1 + 5f, o1 + 5f, LOGICAL - (o1 + 5f), LOGICAL - (o1 + 5f), strokePaint)
                    val cb = 12f
                    canvas.drawRect(o1 + 2f, o1 + 2f, o1 + 2f + cb, o1 + 2f + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb - 2f, o1 + 2f, LOGICAL - o1 - 2f, o1 + 2f + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb - 2f, LOGICAL - o1 - cb - 2f, LOGICAL - o1 - 2f, LOGICAL - o1 - 2f, fillPaint)
                    canvas.drawRect(o1 + 2f, LOGICAL - o1 - cb - 2f, o1 + 2f + cb, LOGICAL - o1 - 2f, fillPaint)
                }
            }
            PostcardBorderIntensity.REGULAR -> {
                val o1 = 34f
                val w1 = 20f
                val ring = makePlate1Ring(o1, w1)
                fillPaint.shader = pat1
                canvas.drawPath(ring, fillPaint)

                renderWithOverprint(ring, 7f, 6f) {
                    strokePaint.strokeWidth = 5.4f
                    canvas.drawRect(o1 + 4f, o1 + 4f, LOGICAL - (o1 + 4f), LOGICAL - (o1 + 4f), strokePaint)
                    val cb = 15f
                    canvas.drawRect(o1, o1, o1 + cb, o1 + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb, o1, LOGICAL - o1, o1 + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb, LOGICAL - o1 - cb, LOGICAL - o1, LOGICAL - o1, fillPaint)
                    canvas.drawRect(o1, LOGICAL - o1 - cb, o1 + cb, LOGICAL - o1, fillPaint)

                    strokePaint.strokeWidth = 2.2f
                    val regMarks = arrayOf(
                        floatArrayOf(18f, 18f, 1f, 1f),
                        floatArrayOf(LOGICAL - 26f, 18f, -1f, 1f),
                        floatArrayOf(LOGICAL - 26f, LOGICAL - 26f, -1f, -1f),
                        floatArrayOf(18f, LOGICAL - 26f, 1f, -1f)
                    )
                    for (m in regMarks) {
                        val p = Path().apply {
                            moveTo(m[0], m[1] + m[3] * 9f)
                            lineTo(m[0], m[1])
                            lineTo(m[0] + m[2] * 9f, m[1])
                        }
                        canvas.drawPath(p, strokePaint)
                    }
                }
            }
            PostcardBorderIntensity.FINE -> {
                val o1 = 32f
                val w1 = 20f
                val i1 = o1 + w1
                val ring = makePlate1Ring(o1, w1)
                fillPaint.shader = pat1
                canvas.drawPath(ring, fillPaint)
                val mid = LOGICAL / 2f
                val dots = arrayOf(
                    floatArrayOf(mid - 40f, i1 + 12f), floatArrayOf(mid, i1 + 12f), floatArrayOf(mid + 40f, i1 + 12f),
                    floatArrayOf(mid - 40f, LOGICAL - i1 - 12f), floatArrayOf(mid, LOGICAL - i1 - 12f), floatArrayOf(mid + 40f, LOGICAL - i1 - 12f),
                    floatArrayOf(i1 + 12f, mid - 40f), floatArrayOf(i1 + 12f, mid), floatArrayOf(i1 + 12f, mid + 40f),
                    floatArrayOf(LOGICAL - i1 - 12f, mid - 40f), floatArrayOf(LOGICAL - i1 - 12f, mid), floatArrayOf(LOGICAL - i1 - 12f, mid + 40f)
                )
                for (pt in dots) canvas.drawCircle(pt[0], pt[1], 4.6f, fillPaint)

                renderWithOverprint(ring, 8f, 6f) {
                    strokePaint.strokeWidth = 5.4f
                    canvas.drawRect(o1 + 4f, o1 + 4f, LOGICAL - (o1 + 4f), LOGICAL - (o1 + 4f), strokePaint)
                    strokePaint.strokeWidth = 2.6f
                    canvas.drawRect(62f, 62f, LOGICAL - 62f, LOGICAL - 62f, strokePaint)
                    val cb = 15f
                    canvas.drawRect(o1, o1, o1 + cb, o1 + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb, o1, LOGICAL - o1, o1 + cb, fillPaint)
                    canvas.drawRect(LOGICAL - o1 - cb, LOGICAL - o1 - cb, LOGICAL - o1, LOGICAL - o1, fillPaint)
                    canvas.drawRect(o1, LOGICAL - o1 - cb, o1 + cb, LOGICAL - o1, fillPaint)

                    strokePaint.strokeWidth = 2.2f
                    val regMarks = arrayOf(
                        floatArrayOf(18f, 18f, 1f, 1f),
                        floatArrayOf(LOGICAL - 26f, 18f, -1f, 1f),
                        floatArrayOf(LOGICAL - 26f, LOGICAL - 26f, -1f, -1f),
                        floatArrayOf(18f, LOGICAL - 26f, 1f, -1f)
                    )
                    for (m in regMarks) {
                        val p = Path().apply {
                            moveTo(m[0], m[1] + m[3] * 9f)
                            lineTo(m[0], m[1])
                            lineTo(m[0] + m[2] * 9f, m[1])
                        }
                        canvas.drawPath(p, strokePaint)
                    }
                }
            }
            PostcardBorderIntensity.INTRICATE -> {
                val o1 = 30f
                val w1 = 16f
                val ring = makePlate1Ring(o1, w1)
                fillPaint.shader = pat1
                canvas.drawPath(ring, fillPaint)

                // 스텐실 눈금 띠
                var p = 84f
                while (p <= LOGICAL - 84f) {
                    canvas.drawRect(p, 56f, p + 10f, 61.5f, fillPaint)
                    canvas.drawRect(p, LOGICAL - 61.5f, p + 10f, LOGICAL - 56f, fillPaint)
                    canvas.drawRect(56f, p, 61.5f, p + 10f, fillPaint)
                    canvas.drawRect(LOGICAL - 61.5f, p, LOGICAL - 56f, p + 10f, fillPaint)
                    p += 28f
                }

                renderWithOverprint(ring, 5f, 4f) {
                    strokePaint.strokeWidth = 4.2f
                    canvas.drawRect(o1 + 3f, o1 + 3f, LOGICAL - (o1 + 3f), LOGICAL - (o1 + 3f), strokePaint)
                    strokePaint.strokeWidth = 2.0f
                    canvas.drawRect(52f, 52f, LOGICAL - 52f, LOGICAL - 52f, strokePaint)
                    strokePaint.strokeWidth = 1.6f
                    canvas.drawRect(70f, 70f, LOGICAL - 70f, LOGICAL - 70f, strokePaint)

                    val corners = arrayOf(
                        floatArrayOf(o1, o1, 1f, 1f),
                        floatArrayOf(LOGICAL - o1, o1, -1f, 1f),
                        floatArrayOf(LOGICAL - o1, LOGICAL - o1, -1f, -1f),
                        floatArrayOf(o1, LOGICAL - o1, 1f, -1f)
                    )
                    for (c in corners) {
                        canvas.save()
                        canvas.translate(c[0], c[1])
                        canvas.scale(c[2], c[3])
                        canvas.drawRect(0f, 0f, 12f, 12f, fillPaint)
                        canvas.drawRect(14f, 14f, 22f, 22f, fillPaint)
                        canvas.drawRect(24f, 0f, 30f, 6f, fillPaint)
                        canvas.drawRect(0f, 24f, 6f, 30f, fillPaint)
                        canvas.restore()
                    }

                    strokePaint.strokeWidth = 1.8f
                    val crosses = arrayOf(
                        floatArrayOf(18f, 18f),
                        floatArrayOf(LOGICAL - 23f, 18f),
                        floatArrayOf(LOGICAL - 23f, LOGICAL - 23f),
                        floatArrayOf(18f, LOGICAL - 23f)
                    )
                    for (cr in crosses) {
                        val rx = cr[0]
                        val ry = cr[1]
                        canvas.drawLine(rx - 6f, ry, rx + 6f, ry, strokePaint)
                        canvas.drawLine(rx, ry - 6f, rx, ry + 6f, strokePaint)
                        canvas.drawCircle(rx, ry, 3.2f, strokePaint)
                    }
                }
            }
        }
        fillPaint.shader = null
        strokePaint.shader = null
    }
}

/**
 * 178일차: 화면 미리보기 및 견본 조각용 보더 오프스크린 층 캐시([HandDrawnPatternLayerCache] 패턴 계승).
 *
 * - 키는 보더 렌더링 결과에 실제 영향을 주는 속성(종류·배색·강도·배경색·출력 크기·크롭 영역)만 포함한다.
 * - 배경 무늬(pattern/density)는 보더 층 픽셀에 영향을 주지 않으므로 키에서 제외해 무늬 조절 중에도 100% 적중한다.
 * - 항목 수([maxEntries])와 총 메모리([maxBytes]) 상한을 함께 제한하며, 밀려나거나 [clear]된 비트맵은
 *   Compose 디스플레이 리스트가 아직 참조할 수 있어 강제 recycle하지 않고 참조만 해제해 GC에 맡긴다.
 * - 저장·공유 exporter는 이 캐시를 넘기지 않고 출력 크기(2048px)로 직접 그린다.
 */
class PostcardBorderLayerCache(
    private val maxEntries: Int = 4,
    private val maxBytes: Int = 16 * 1024 * 1024
) {
    private data class Key(
        val style: PostcardBorderStyle,
        val toneId: String,
        val intensity: PostcardBorderIntensity,
        val backgroundColorArgb: Long,
        val widthPx: Int,
        val heightPx: Int,
        val cropLogicalBits: Int
    )

    private val entries = LinkedHashMap<Key, Bitmap>(16, 0.75f, true)
    private var currentBytes: Long = 0L

    val size: Int @Synchronized get() = entries.size
    val cachedBytes: Long @Synchronized get() = currentBytes

    @Synchronized
    fun layer(
        style: PostcardBorderStyle,
        toneId: String,
        intensity: PostcardBorderIntensity,
        backgroundColorArgb: Long,
        widthPx: Int,
        heightPx: Int,
        cropLogicalSize: Float = 0f
    ): Bitmap? {
        if (widthPx <= 0 || heightPx <= 0) return null
        if (style == PostcardBorderStyle.NONE || style == PostcardBorderStyle.CURRENT_WHITE) return null

        val key = Key(
            style = style,
            toneId = toneId,
            intensity = intensity,
            backgroundColorArgb = backgroundColorArgb,
            widthPx = widthPx,
            heightPx = heightPx,
            cropLogicalBits = cropLogicalSize.toRawBits()
        )
        entries[key]?.let { return it }

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = if (cropLogicalSize > 0f) {
            min(widthPx.toFloat(), heightPx.toFloat()) / cropLogicalSize
        } else {
            widthPx.toFloat() / PostcardRenderSpec.LOGICAL_SIZE
        }
        canvas.scale(scale, scale)
        PostcardBorderRenderer.drawBorderDirect(
            canvas = canvas,
            style = style,
            toneId = toneId,
            intensity = intensity,
            backgroundColorArgb = backgroundColorArgb
        )

        val itemBytes = widthPx.toLong() * heightPx.toLong() * 4L
        entries[key] = bitmap
        currentBytes += itemBytes
        evictIfNeeded()
        return bitmap
    }

    @Synchronized
    fun clear() {
        entries.clear()
        currentBytes = 0L
    }

    private fun evictIfNeeded() {
        val iterator = entries.entries.iterator()
        while (entries.size > maxEntries || (entries.size > 1 && currentBytes > maxBytes)) {
            if (!iterator.hasNext()) break
            val eldest = iterator.next()
            currentBytes -= eldest.value.width.toLong() * eldest.value.height.toLong() * 4L
            iterator.remove()
        }
        if (currentBytes < 0L) currentBytes = 0L
    }
}
