package com.postcardmemory.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.exifinterface.media.ExifInterface
import com.postcardmemory.ui.components.PostcardDateFormat
import java.io.File
import java.io.IOException
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object PostcardRenderSpec {
    const val LOGICAL_SIZE = 2048f
    const val OUTPUT_SIZE = 2048
    const val STAMP_BORDER_WIDTH = 18f
    /**
     * 153일차: 점선 = 펜으로 끊어 그은 짧은 대시. 보이는 조각 길이(둥근 끝 포함)는 굵기의
     * 3배, 보이는 간격은 1.5배. (이전: 길이 0.1 + Cap.ROUND의 굵기만 한 동그란 점, 간격 2.2배)
     */
    internal const val DOTTED_DASH_MULTIPLIER = 3f
    internal const val DOTTED_GAP_MULTIPLIER = 1.5f

    /** 147일차 D-A안 글귀 패널: 반경 8 + 아주 옅은 접촉 그림자. */
    internal const val MESSAGE_PANEL_RADIUS = 8f
    internal const val MESSAGE_PANEL_SHADOW_DX = 4f
    internal const val MESSAGE_PANEL_SHADOW_DY = 8f
    internal const val MESSAGE_PANEL_SHADOW_ALPHA = 18

    /** 147일차 D-B안 인쇄 날짜: 자간 약간(em). */
    internal const val DATE_PRINT_LETTER_SPACING = 0.08f

    /**
     * 형광펜: 비스듬한 사각 펜촉. 펜촉 길이 = 굵기, 두께 = 굵기 × 0.32(147일차 D-B안).
     * 각도는 세로 긴 축 기준, 양수 = `/` 방향 — 151일차에 -30°(`\`)에서 오른손으로
     * 쥔 형광펜 방향인 +18°(`/`)로 바꿨다. 저장값이 아니라 렌더 상수라 예전 획도 새 각도로 보인다.
     */
    internal const val HIGHLIGHTER_NIB_THICKNESS_RATIO = 0.32f
    internal const val HIGHLIGHTER_NIB_ANGLE_DEGREES = 18f

    private const val SPECKLE_PATTERN_SEED = 20240704L
    private const val SPECKLE_COUNT = 900
    private const val HEISEI_PATTERN_SEED = 19990615L
    private const val STAMP_BASE_PHOTO_SIZE = 1000f
    private const val STAMP_PHOTO_ZONE_CENTER_Y = 802.5f
    private const val POLAROID_ANCHOR_X = 1024f
    private const val POLAROID_ANCHOR_Y = 805f
    private const val POLAROID_PAPER_HALF_WIDTH = 630f
    private const val POLAROID_PAPER_HALF_HEIGHT = 685f
    private const val POLAROID_PHOTO_HALF_WIDTH = 570f
    private const val POLAROID_PHOTO_TOP_OFFSET = 625f
    private const val POLAROID_PHOTO_BOTTOM_OFFSET = 515f
    private const val TAPED_FILM_ANCHOR_X = 1024f
    private const val TAPED_FILM_ANCHOR_Y = 720f
    private const val TAPED_FILM_HALF_WIDTH = 760f
    private const val TAPED_FILM_HALF_HEIGHT = 290f
    private const val TAPED_FILM_PHOTO_SIDE_INSET = 50f
    private const val TAPED_FILM_PHOTO_VERTICAL_INSET = 100f
    private const val TAPED_FILM_SPROCKET_SIZE = 26f
    private const val TAPED_FILM_SPROCKET_GAP = 22f
    private const val TAPED_FILM_TAPE_WIDTH = 210f
    private const val TAPED_FILM_TAPE_HEIGHT = 92f
    private const val LETTER_ANCHOR_X = 1024f
    private const val LETTER_ANCHOR_Y = 710f
    private const val LETTER_PHOTO_HALF_WIDTH = 928f
    private const val LETTER_PHOTO_HALF_HEIGHT = 570f
    private const val LETTER_DIVIDER_Y = 1312f
    private const val LETTER_DIVIDER_LEFT = 96f
    private const val LETTER_DIVIDER_RIGHT = 1952f

    enum class LayoutStyle {
        STAMP,
        POLAROID,
        TAPED_FILM,
        LETTER
    }

    enum class PhotoFrameStyle {
        PINKING,
        POLAROID,
        TAPED_FILM,
        LETTER
    }

    data class RenderLayout(
        val stampBounds: RectF,
        val messagePanel: RectF,
        val datePanel: RectF,
        val photoBounds: RectF = stampBounds,
        val photoFrameStyle: PhotoFrameStyle = PhotoFrameStyle.PINKING,
        val compactMessage: Boolean = false,
        val compactDate: Boolean = false,
        val darkMessageOverlay: Boolean = false,
        val photoOffsetX: Float = 0f,
        val photoOffsetY: Float = 0f,
        val photoZoom: Float = 1f,
        /** 사진과 문구 사이 얇은 구분선(편지지 레이아웃 전용). 다른 레이아웃은 null이라 그리지 않는다. */
        val dividerY: Float? = null
    )

    fun resolveLayoutStyle(
        layoutStyle: String
    ): LayoutStyle {
        return when (layoutStyle) {
            "POLAROID" -> LayoutStyle.POLAROID
            "TAPED_FILM" -> LayoutStyle.TAPED_FILM
            "LETTER" -> LayoutStyle.LETTER
            else -> LayoutStyle.STAMP
        }
    }

    fun layoutFor(
        layoutStyle: String,
        stampPhotoScale: Float = 1f,
        polaroidPhotoScale: Float = 1f,
        stampPhotoOffsetX: Float = 0f,
        stampPhotoOffsetY: Float = 0f,
        polaroidPhotoOffsetX: Float = 0f,
        polaroidPhotoOffsetY: Float = 0f,
        tapedFilmPhotoOffsetX: Float = 0f,
        tapedFilmPhotoOffsetY: Float = 0f,
        stampPhotoZoom: Float = 1f,
        polaroidPhotoZoom: Float = 1f,
        tapedFilmPhotoZoom: Float = 1f
    ): RenderLayout {
        return when (resolveLayoutStyle(layoutStyle)) {
            LayoutStyle.STAMP -> {
                val clampedScale =
                    stampPhotoScale.coerceIn(0.7f, 1.3f)
                val photoSize =
                    STAMP_BASE_PHOTO_SIZE * clampedScale
                val half = photoSize / 2f
                val centerX = LOGICAL_SIZE / 2f
                val centerY = STAMP_PHOTO_ZONE_CENTER_Y

                RenderLayout(
                    stampBounds = RectF(
                        centerX - half,
                        centerY - half,
                        centerX + half,
                        centerY + half
                    ),
                    messagePanel = RectF(220f, 1505f, 1828f, 1748f),
                    datePanel = RectF(544f, 1846f, 1504f, 1932f),
                    photoOffsetX = stampPhotoOffsetX,
                    photoOffsetY = stampPhotoOffsetY,
                    photoZoom = stampPhotoZoom
                )
            }

            LayoutStyle.POLAROID -> {
                val clampedScale =
                    polaroidPhotoScale.coerceIn(0.75f, 1.05f)

                RenderLayout(
                    stampBounds = RectF(
                        POLAROID_ANCHOR_X -
                                POLAROID_PAPER_HALF_WIDTH * clampedScale,
                        POLAROID_ANCHOR_Y -
                                POLAROID_PAPER_HALF_HEIGHT * clampedScale,
                        POLAROID_ANCHOR_X +
                                POLAROID_PAPER_HALF_WIDTH * clampedScale,
                        POLAROID_ANCHOR_Y +
                                POLAROID_PAPER_HALF_HEIGHT * clampedScale
                    ),
                    photoBounds = RectF(
                        POLAROID_ANCHOR_X -
                                POLAROID_PHOTO_HALF_WIDTH * clampedScale,
                        POLAROID_ANCHOR_Y -
                                POLAROID_PHOTO_TOP_OFFSET * clampedScale,
                        POLAROID_ANCHOR_X +
                                POLAROID_PHOTO_HALF_WIDTH * clampedScale,
                        POLAROID_ANCHOR_Y +
                                POLAROID_PHOTO_BOTTOM_OFFSET * clampedScale
                    ),
                    photoFrameStyle = PhotoFrameStyle.POLAROID,
                    messagePanel = RectF(220f, 1565f, 1828f, 1798f),
                    datePanel = RectF(544f, 1860f, 1504f, 1946f),
                    photoOffsetX = polaroidPhotoOffsetX,
                    photoOffsetY = polaroidPhotoOffsetY,
                    photoZoom = polaroidPhotoZoom
                )
            }

            LayoutStyle.TAPED_FILM -> {
                val clampedScale =
                    stampPhotoScale.coerceIn(0.85f, 1.15f)
                val halfWidth =
                    TAPED_FILM_HALF_WIDTH * clampedScale
                val halfHeight =
                    TAPED_FILM_HALF_HEIGHT * clampedScale
                val sideInset =
                    TAPED_FILM_PHOTO_SIDE_INSET * clampedScale
                val verticalInset =
                    TAPED_FILM_PHOTO_VERTICAL_INSET * clampedScale

                val filmBounds =
                    RectF(
                        TAPED_FILM_ANCHOR_X - halfWidth,
                        TAPED_FILM_ANCHOR_Y - halfHeight,
                        TAPED_FILM_ANCHOR_X + halfWidth,
                        TAPED_FILM_ANCHOR_Y + halfHeight
                    )
                val photoBounds =
                    RectF(
                        filmBounds.left + sideInset,
                        filmBounds.top + verticalInset,
                        filmBounds.right - sideInset,
                        filmBounds.bottom - verticalInset
                    )

                RenderLayout(
                    stampBounds = filmBounds,
                    photoBounds = photoBounds,
                    photoFrameStyle = PhotoFrameStyle.TAPED_FILM,
                    messagePanel = RectF(220f, 1300f, 1828f, 1560f),
                    datePanel = RectF(544f, 1620f, 1504f, 1716f),
                    photoOffsetX = tapedFilmPhotoOffsetX,
                    photoOffsetY = tapedFilmPhotoOffsetY,
                    photoZoom = tapedFilmPhotoZoom
                )
            }

            // 편지지: 사진은 상단 약 60~65%, 얇은 구분선 아래로 기존 레이아웃보다
            // 넓은 문구 영역, 날짜는 하단 오른쪽. Postcard/Room에 새 컬럼을
            // 추가하지 않도록 TAPED_FILM과 동일하게 stampPhoto* 값을 재사용한다.
            LayoutStyle.LETTER -> {
                val clampedScale =
                    stampPhotoScale.coerceIn(0.85f, 1.15f)
                val halfWidth =
                    LETTER_PHOTO_HALF_WIDTH * clampedScale
                val halfHeight =
                    LETTER_PHOTO_HALF_HEIGHT * clampedScale

                val photoBounds =
                    RectF(
                        LETTER_ANCHOR_X - halfWidth,
                        LETTER_ANCHOR_Y - halfHeight,
                        LETTER_ANCHOR_X + halfWidth,
                        LETTER_ANCHOR_Y + halfHeight
                    )

                RenderLayout(
                    stampBounds = photoBounds,
                    photoBounds = photoBounds,
                    photoFrameStyle = PhotoFrameStyle.LETTER,
                    // 다른 레이아웃보다 세로로 넓은 문구 영역.
                    messagePanel = RectF(96f, 1352f, 1952f, 1840f),
                    // 우측 정렬처럼 보이도록 패널 자체를 오른쪽으로 좁게 배치.
                    datePanel = RectF(1300f, 1868f, 1952f, 1952f),
                    photoOffsetX = stampPhotoOffsetX,
                    photoOffsetY = stampPhotoOffsetY,
                    photoZoom = stampPhotoZoom,
                    dividerY = LETTER_DIVIDER_Y
                )
            }
        }
    }

    fun drawBaseContent(
        canvas: Canvas,
        sourceBitmap: Bitmap,
        backgroundColorArgb: Long,
        backgroundPattern: String,
        message: String,
        messageFont: String,
        layoutStyle: String,
        capturedAt: Long,
        dateFormat: String,
        targetSize: Float = LOGICAL_SIZE,
        messageTextScale: Float = 1f,
        dateTextScale: Float = 1f,
        backgroundPatternDensity: Float = 1f,
        stampPhotoScale: Float = 1f,
        polaroidPhotoScale: Float = 1f,
        photoEdgeBlur: Float = 0f,
        stampPhotoOffsetX: Float = 0f,
        stampPhotoOffsetY: Float = 0f,
        polaroidPhotoOffsetX: Float = 0f,
        polaroidPhotoOffsetY: Float = 0f,
        tapedFilmPhotoOffsetX: Float = 0f,
        tapedFilmPhotoOffsetY: Float = 0f,
        stampPhotoZoom: Float = 1f,
        polaroidPhotoZoom: Float = 1f,
        tapedFilmPhotoZoom: Float = 1f,
        // 157일차 I: backgroundPattern이 HAND:<해시>일 때 그 해시의 무늬 내용. 해시가 다르면 쓰지 않는다.
        handDrawnPattern: ResolvedHandDrawnPattern? = null,
        // 화면 미리보기 전용 무늬 층 캐시. 저장·공유 exporter는 넘기지 않아 출력 크기로 직접 그린다.
        handDrawnLayerCache: HandDrawnPatternLayerCache? = null,
        // 178일차: 앞면 보더 6종 + 4단계 세공 강도. 기본값은 현행 흰선(CURRENT_WHITE)으로 기존 호출 호환.
        borderStyle: String = DEFAULT_BORDER_STYLE,
        borderTone: String = DEFAULT_BORDER_TONE,
        borderIntensity: String = DEFAULT_BORDER_INTENSITY,
        // 화면 미리보기 전용 보더 층 캐시. 저장·공유 exporter는 넘기지 않아 출력 크기로 직접 그린다.
        borderLayerCache: PostcardBorderLayerCache? = null
    ) {
        val scale =
            targetSize / LOGICAL_SIZE

        canvas.save()
        canvas.scale(scale, scale)

        val layout =
            layoutFor(
                layoutStyle = layoutStyle,
                stampPhotoScale = stampPhotoScale,
                polaroidPhotoScale = polaroidPhotoScale,
                stampPhotoOffsetX = stampPhotoOffsetX,
                stampPhotoOffsetY = stampPhotoOffsetY,
                polaroidPhotoOffsetX = polaroidPhotoOffsetX,
                polaroidPhotoOffsetY = polaroidPhotoOffsetY,
                tapedFilmPhotoOffsetX = tapedFilmPhotoOffsetX,
                tapedFilmPhotoOffsetY = tapedFilmPhotoOffsetY,
                stampPhotoZoom = stampPhotoZoom,
                polaroidPhotoZoom = polaroidPhotoZoom,
                tapedFilmPhotoZoom = tapedFilmPhotoZoom
            )

        drawBackgroundSurface(
            canvas = canvas,
            backgroundColorArgb = backgroundColorArgb,
            backgroundPattern = backgroundPattern,
            patternDensity = backgroundPatternDensity,
            handDrawnPattern = handDrawnPattern,
            handDrawnLayerCache = handDrawnLayerCache,
            targetSize = targetSize
        )
        PostcardBorderRenderer.drawBorder(
            canvas = canvas,
            borderStyle = borderStyle,
            borderTone = borderTone,
            borderIntensity = borderIntensity,
            backgroundColorArgb = backgroundColorArgb,
            targetSize = targetSize,
            borderLayerCache = borderLayerCache
        )
        when (layout.photoFrameStyle) {
            PhotoFrameStyle.PINKING -> {
                drawStampPhoto(
                    canvas = canvas,
                    sourceBitmap = sourceBitmap,
                    stampBounds = layout.stampBounds,
                    edgeBlur = photoEdgeBlur,
                    offsetX = layout.photoOffsetX,
                    offsetY = layout.photoOffsetY,
                    zoom = layout.photoZoom
                )
            }

            PhotoFrameStyle.POLAROID -> {
                drawPolaroidPhoto(
                    canvas = canvas,
                    sourceBitmap = sourceBitmap,
                    paperBounds = layout.stampBounds,
                    photoBounds = layout.photoBounds,
                    edgeBlur = photoEdgeBlur,
                    offsetX = layout.photoOffsetX,
                    offsetY = layout.photoOffsetY,
                    zoom = layout.photoZoom
                )
            }

            PhotoFrameStyle.TAPED_FILM -> {
                drawTapedFilmPhoto(
                    canvas = canvas,
                    sourceBitmap = sourceBitmap,
                    filmBounds = layout.stampBounds,
                    photoBounds = layout.photoBounds,
                    edgeBlur = photoEdgeBlur,
                    offsetX = layout.photoOffsetX,
                    offsetY = layout.photoOffsetY,
                    zoom = layout.photoZoom
                )
            }

            PhotoFrameStyle.LETTER -> {
                drawLetterPhoto(
                    canvas = canvas,
                    sourceBitmap = sourceBitmap,
                    photoBounds = layout.photoBounds,
                    edgeBlur = photoEdgeBlur,
                    offsetX = layout.photoOffsetX,
                    offsetY = layout.photoOffsetY,
                    zoom = layout.photoZoom
                )
            }
        }
        layout.dividerY?.let { dividerY ->
            drawLetterDivider(
                canvas = canvas,
                dividerY = dividerY,
                left = LETTER_DIVIDER_LEFT,
                right = LETTER_DIVIDER_RIGHT
            )
        }
        drawMessage(
            canvas = canvas,
            message = message,
            messageFont = messageFont,
            messagePanel = layout.messagePanel,
            darkOverlay = layout.darkMessageOverlay,
            compact = layout.compactMessage,
            textScale = messageTextScale
        )
        drawDate(
            canvas = canvas,
            capturedAt = capturedAt,
            dateFormat = dateFormat,
            datePanel = layout.datePanel,
            backgroundColorArgb = backgroundColorArgb,
            compact = layout.compactDate,
            textScale = dateTextScale
        )

        canvas.restore()
    }

    /**
     * 점선 도구의 대시 패턴 [on, off](LOGICAL_SIZE 기준이라 미리보기·내보내기가 같은 비율).
     *
     * Paint는 Cap.ROUND라 각 조각 양끝이 굵기의 절반씩 늘어난다. 그만큼 on을 줄이고 off를
     * 늘려, 실제로 보이는 조각 = 굵기×3, 보이는 간격 = 굵기×1.5가 되게 한다(끝만 살짝 둥근
     * 펜 대시). 굵기 단계를 바꾸면 조각과 간격이 함께 커지고 좁아진다.
     */
    internal fun dottedDashIntervals(strokeWidth: Float): FloatArray {
        val on = (strokeWidth * (DOTTED_DASH_MULTIPLIER - 1f)).coerceAtLeast(0.1f)
        val off = (strokeWidth * (DOTTED_GAP_MULTIPLIER + 1f)).coerceAtLeast(1f)
        return floatArrayOf(on, off)
    }

    private fun dottedPathEffect(strokeWidth: Float): DashPathEffect =
        DashPathEffect(dottedDashIntervals(strokeWidth), 0f)

    /**
     * 낙서 획을 엽서 최상단에 그린다. 미리보기(Compose Canvas의 nativeCanvas)와
     * PostcardImageExporter가 이 함수 하나만 공유해서 호출하므로, 좌표·굵기
     * 계산이 두 경로에서 따로 갈라질 수 없다 — drawBaseContent와 동일한
     * targetSize/LOGICAL_SIZE 스케일 방식을 그대로 재사용한다.
     */
    fun drawDoodleStrokes(
        canvas: Canvas,
        strokes: List<DoodleStroke>,
        targetSize: Float = LOGICAL_SIZE
    ) {
        if (strokes.isEmpty()) return

        val scale = targetSize / LOGICAL_SIZE

        canvas.save()
        canvas.scale(scale, scale)
        canvas.clipRect(0f, 0f, LOGICAL_SIZE, LOGICAL_SIZE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue

            val strokeWidth = stroke.renderWidth

            // 획마다 색·알파·굵기·PathEffect를 매번 다시 지정한다. 앞 획이
            // 형광펜이나 점선이어도 다음 획에 설정이 새지 않는다.
            paint.color = stroke.colorArgb.toInt()
            if (stroke.tool == DoodleTool.HIGHLIGHTER) {
                // color 대입이 알파를 색 원본값(불투명)으로 되돌리므로 그 뒤에 적용한다.
                paint.alpha = HIGHLIGHTER_ALPHA
            }
            paint.strokeWidth = strokeWidth
            paint.pathEffect =
                if (stroke.tool == DoodleTool.DOTTED) {
                    dottedPathEffect(strokeWidth)
                } else {
                    null
                }

            if (stroke.tool == DoodleTool.HIGHLIGHTER) {
                // 147일차 D-B안: 비스듬한 사각 펜촉이 지나간 자리를 한 경로로 모아
                // 한 번에 칠한다 — 한 획 안에서는 겹쳐도 진해지지 않고(기존과 같음),
                // 다른 획과 겹치면 알파가 쌓여 진해진다.
                paint.style = Paint.Style.FILL
                canvas.drawPath(highlighterNibPath(stroke.points, strokeWidth), paint)
                paint.style = Paint.Style.STROKE
                continue
            }

            val grainKind = DoodleGrainTexture.kindFor(stroke.tool)
            if (grainKind != null) {
                drawGrainTexturedStroke(canvas, stroke, strokeWidth, grainKind, paint)
                continue
            }

            if (stroke.points.size == 1) {
                // 점 하나짜리 획(짧게 탭)은 점선이어도 점 하나로 찍는다 —
                // PathEffect는 경로 길이를 나누는 방식이라 길이가 없으면 의미가 없다.
                val dot = stroke.points[0]
                paint.style = Paint.Style.FILL
                canvas.drawCircle(
                    dot.x * LOGICAL_SIZE,
                    dot.y * LOGICAL_SIZE,
                    strokeWidth / 2f,
                    paint
                )
                paint.style = Paint.Style.STROKE
                continue
            }

            canvas.drawPath(smoothDoodlePath(stroke.points), paint)
        }

        canvas.restore()
    }

    /**
     * 152일차 연필·색연필(목업 C안 근사). 획 모양은 펜과 같은 smoothDoodlePath를 한 번에
     * 칠해 한 획 안에서는 겹쳐도 진해지지 않는다. 색은 A8 종이 결 타일 Shader가 Paint 색으로
     * 물들어 나오므로 흰색을 포함한 저장 색이 그대로 쓰인다.
     *
     * 1차 패스는 엽서에 고정된 결(같은 자리를 다시 그으면 같은 골이 빔), 2차 패스는 획 id로
     * 민 결을 약하게 더해 다른 획을 덧그을 때 골이 조금씩 메워지며 진해진다. 레이어를 만들지
     * 않으므로 BlendMode·saveLayer 없이 minSdk 26에서 동작한다. 들어올 때의 Paint 설정은
     * 끝에서 되돌린다.
     */
    private fun drawGrainTexturedStroke(
        canvas: Canvas,
        stroke: DoodleStroke,
        strokeWidth: Float,
        kind: DoodleGrainTexture.Kind,
        paint: Paint
    ) {
        val path =
            if (stroke.points.size == 1) {
                val dot = stroke.points[0]
                Path().apply {
                    addCircle(dot.x * LOGICAL_SIZE, dot.y * LOGICAL_SIZE, strokeWidth / 2f, Path.Direction.CW)
                }
            } else {
                smoothDoodlePath(stroke.points)
            }
        val style = if (stroke.points.size == 1) Paint.Style.FILL else Paint.Style.STROKE
        val (offsetX, offsetY) = DoodleGrainTexture.secondaryOffset(stroke.id)

        paint.pathEffect = null
        paint.style = style
        paint.isFilterBitmap = true

        paint.shader = DoodleGrainTexture.shader(kind)
        paint.alpha = (kind.baseDensity * DoodleGrainTexture.PRIMARY_PASS_SHARE * 255f).toInt()
        canvas.drawPath(path, paint)

        paint.shader = DoodleGrainTexture.shader(kind, offsetX, offsetY)
        paint.alpha = (kind.baseDensity * DoodleGrainTexture.SECONDARY_PASS_SHARE * 255f).toInt()
        canvas.drawPath(path, paint)

        paint.shader = null
        paint.isFilterBitmap = false
        paint.style = Paint.Style.STROKE
    }

    /**
     * 147일차 D-A안 곡선 보간: 저장된 점을 그대로 두고, 이웃 점의 중점을 잇는
     * 2차 곡선으로 지나간다. 새 점을 만들지 않으며 첫 점·끝 점은 정확히 지난다.
     * 펜·점선이 쓰고, 화면과 저장이 이 함수 하나를 공유한다.
     */
    internal fun smoothDoodlePath(points: List<DoodlePoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val first = points[0]
        path.moveTo(first.x * LOGICAL_SIZE, first.y * LOGICAL_SIZE)
        if (points.size == 1) return path
        for (index in 1 until points.size - 1) {
            val control = points[index]
            val next = points[index + 1]
            path.quadTo(
                control.x * LOGICAL_SIZE,
                control.y * LOGICAL_SIZE,
                (control.x + next.x) / 2f * LOGICAL_SIZE,
                (control.y + next.y) / 2f * LOGICAL_SIZE
            )
        }
        val last = points[points.size - 1]
        path.lineTo(last.x * LOGICAL_SIZE, last.y * LOGICAL_SIZE)
        return path
    }

    /**
     * 147일차 D-B안 형광펜 펜촉 자국. 펜촉은 길이 = 굵기, 두께 = 굵기 × 0.32인
     * 사각형을 HIGHLIGHTER_NIB_ANGLE_DEGREES(151일차 +18°)만큼 기울인 모양이고, 점과 점 사이마다 양 끝 펜촉 네 모서리의
     * 볼록 껍질(같은 방향으로 감긴 다각형)을 더한다. 기본 감김 규칙이라 겹친
     * 자리도 한 번만 칠해진다. 점 하나짜리 획은 펜촉 한 번 찍은 모양이다.
     */
    internal fun highlighterNibPath(points: List<DoodlePoint>, strokeWidth: Float): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val angle = Math.toRadians(HIGHLIGHTER_NIB_ANGLE_DEGREES.toDouble())
        val halfLong = strokeWidth / 2f
        val halfShort = strokeWidth * HIGHLIGHTER_NIB_THICKNESS_RATIO / 2f
        // 긴 축 = (0,1)을 angle만큼 회전, 짧은 축 = (1,0)을 angle만큼 회전.
        val longX = (-sin(angle)).toFloat() * halfLong
        val longY = cos(angle).toFloat() * halfLong
        val shortX = cos(angle).toFloat() * halfShort
        val shortY = sin(angle).toFloat() * halfShort

        fun corners(point: DoodlePoint): List<Pair<Float, Float>> {
            val x = point.x * LOGICAL_SIZE
            val y = point.y * LOGICAL_SIZE
            return listOf(
                (x + shortX + longX) to (y + shortY + longY),
                (x + shortX - longX) to (y + shortY - longY),
                (x - shortX - longX) to (y - shortY - longY),
                (x - shortX + longX) to (y - shortY + longY)
            )
        }

        fun addPolygon(polygon: List<Pair<Float, Float>>) {
            if (polygon.size < 3) return
            path.moveTo(polygon[0].first, polygon[0].second)
            for (index in 1 until polygon.size) {
                path.lineTo(polygon[index].first, polygon[index].second)
            }
            path.close()
        }

        if (points.size == 1) {
            addPolygon(convexHull(corners(points[0])))
            return path
        }
        for (index in 0 until points.size - 1) {
            addPolygon(convexHull(corners(points[index]) + corners(points[index + 1])))
        }
        return path
    }

    /** 단조 사슬 볼록 껍질. 결과는 항상 같은 방향으로 감긴다(중복·일직선 점 제거). */
    private fun convexHull(input: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val sorted = input.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (sorted.size < 3) return sorted
        fun cross(o: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>): Float =
            (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)
        val lower = ArrayList<Pair<Float, Float>>()
        for (point in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], point) <= 0f) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(point)
        }
        val upper = ArrayList<Pair<Float, Float>>()
        for (point in sorted.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], point) <= 0f) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(point)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }

    fun decodeSourceBitmap(
        sourceFile: File
    ): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source =
                ImageDecoder.createSource(sourceFile)

            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val decodedBitmap =
                BitmapFactory.decodeFile(sourceFile.absolutePath)
                    ?: throw IOException("사진을 불러오지 못했어.")
            val orientation =
                ExifInterface(sourceFile.absolutePath)
                    .getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )

            rotateDecodedBitmapForExifOrientation(
                bitmap = decodedBitmap,
                orientation = orientation
            )
        }
    }

    fun drawCenterCroppedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        destinationRect: RectF,
        edgeBlur: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        zoom: Float = 1f
    ) {
        val sourceWidth =
            bitmap.width.toFloat()
        val sourceHeight =
            bitmap.height.toFloat()

        if (sourceWidth <= 0f || sourceHeight <= 0f) {
            throw IOException("사진 크기를 확인하지 못했어.")
        }

        val destinationRatio =
            destinationRect.width() /
                    destinationRect.height()
        val sourceRatio =
            sourceWidth /
                    sourceHeight

        val sourceWidthInt =
            bitmap.width
        val sourceHeightInt =
            bitmap.height
        val clampedOffsetX = offsetX.coerceIn(-1f, 1f)
        val clampedOffsetY = offsetY.coerceIn(-1f, 1f)
        val clampedZoom = zoom.coerceIn(1f, 3f)

        // Base crop is the largest window matching destinationRatio that
        // still fits inside the source bitmap; zoom then shrinks it further
        // (both dimensions, keeping the ratio), which is what opens up pan
        // room on whichever axis had none at zoom = 1.
        val baseCroppedWidth: Float
        val baseCroppedHeight: Float

        if (sourceRatio > destinationRatio) {
            baseCroppedHeight = sourceHeight
            baseCroppedWidth = sourceHeight * destinationRatio
        } else {
            baseCroppedWidth = sourceWidth
            baseCroppedHeight = sourceWidth / destinationRatio
        }

        val croppedWidth = baseCroppedWidth / clampedZoom
        val croppedHeight = baseCroppedHeight / clampedZoom

        val slackX = (sourceWidth - croppedWidth).coerceAtLeast(0f)
        val slackY = (sourceHeight - croppedHeight).coerceAtLeast(0f)

        val left =
            (slackX / 2f + clampedOffsetX * (slackX / 2f))
                .coerceIn(0f, slackX)
        val top =
            (slackY / 2f + clampedOffsetY * (slackY / 2f))
                .coerceIn(0f, slackY)

        val sourceRect =
            Rect(
                left.toInt()
                    .coerceIn(0, sourceWidthInt),
                top.toInt()
                    .coerceIn(0, sourceHeightInt),
                (left + croppedWidth).toInt()
                    .coerceIn(0, sourceWidthInt),
                (top + croppedHeight).toInt()
                    .coerceIn(0, sourceHeightInt)
            )

        val paint =
            Paint(
                Paint.ANTI_ALIAS_FLAG or
                        Paint.FILTER_BITMAP_FLAG
            )

        canvas.drawBitmap(
            bitmap,
            sourceRect,
            destinationRect,
            paint
        )

        val clampedEdgeBlur =
            edgeBlur.coerceIn(0f, 1f)

        if (clampedEdgeBlur > 0f) {
            drawEdgeBlurOverlay(
                canvas = canvas,
                bitmap = bitmap,
                sourceRect = sourceRect,
                destinationRect = destinationRect,
                intensity = clampedEdgeBlur,
                paint = paint
            )
        }
    }

    private fun drawEdgeBlurOverlay(
        canvas: Canvas,
        bitmap: Bitmap,
        sourceRect: Rect,
        destinationRect: RectF,
        intensity: Float,
        paint: Paint
    ) {
        val croppedWidth =
            sourceRect.width()
        val croppedHeight =
            sourceRect.height()

        if (croppedWidth <= 0 || croppedHeight <= 0) {
            return
        }

        val visibleBitmap =
            Bitmap.createBitmap(
                bitmap,
                sourceRect.left,
                sourceRect.top,
                croppedWidth,
                croppedHeight
            )

        val blurredBitmap =
            createFullyBlurredBitmap(
                bitmap = visibleBitmap
            )

        val saveCount =
            canvas.saveLayer(
                destinationRect.left,
                destinationRect.top,
                destinationRect.right,
                destinationRect.bottom,
                null
            )

        val blurredPaint =
            Paint(paint).apply {
                alpha =
                    (intensity * 255f)
                        .roundToInt()
                        .coerceIn(0, 255)
            }

        canvas.drawBitmap(
            blurredBitmap,
            null,
            destinationRect,
            blurredPaint
        )

        // Shorter-side radius keeps the fade even on all edges, not just corners.
        val vignetteRadius =
            min(
                destinationRect.width(),
                destinationRect.height()
            ) / 2f

        val gradient =
            RadialGradient(
                destinationRect.centerX(),
                destinationRect.centerY(),
                vignetteRadius,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.BLACK
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )

        val maskPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = gradient
                xfermode =
                    PorterDuffXfermode(
                        PorterDuff.Mode.DST_IN
                    )
            }

        canvas.drawRect(
            destinationRect,
            maskPaint
        )

        canvas.restoreToCount(saveCount)

        if (visibleBitmap !== bitmap) {
            visibleBitmap.recycle()
        }

        if (blurredBitmap !== visibleBitmap) {
            blurredBitmap.recycle()
        }
    }

    // Repeated halving looks smoother than one big downsample/upsample jump.
    private fun createFullyBlurredBitmap(
        bitmap: Bitmap
    ): Bitmap {
        val halvingSteps = 6
        val width = bitmap.width
        val height = bitmap.height

        var current = bitmap
        val intermediates = mutableListOf<Bitmap>()

        repeat(halvingSteps) {
            val nextWidth =
                (current.width / 2)
                    .coerceAtLeast(1)
            val nextHeight =
                (current.height / 2)
                    .coerceAtLeast(1)

            if (
                nextWidth == current.width &&
                nextHeight == current.height
            ) {
                return@repeat
            }

            val smaller =
                Bitmap.createScaledBitmap(
                    current,
                    nextWidth,
                    nextHeight,
                    true
                )

            if (current !== bitmap) {
                intermediates.add(current)
            }

            current = smaller
        }

        val blurred =
            Bitmap.createScaledBitmap(
                current,
                width,
                height,
                true
            )

        if (current !== bitmap) {
            intermediates.add(current)
        }

        intermediates.forEach { candidate ->
            if (candidate !== blurred) {
                candidate.recycle()
            }
        }

        return blurred
    }

    fun createPinkingPath(
        bounds: RectF,
        inset: Float = 0f
    ): Path {
        val left = bounds.left + inset
        val top = bounds.top + inset
        val right = bounds.right - inset
        val bottom = bounds.bottom - inset
        val width = right - left
        val height = bottom - top
        val path = Path()
        if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) {
            return path
        }

        // Current stamp/photo/guide callers use square bounds. Keep the public RectF adapter
        // for other bounds, scaling the same unit contour without introducing another design.
        val arcBounds = RectF()
        traceStampPerforation(object : StampPerforationSink {
            override fun moveTo(x: Double, y: Double) =
                path.moveTo((left + x * width).toFloat(), (top + y * height).toFloat())

            override fun lineTo(x: Double, y: Double) =
                path.lineTo((left + x * width).toFloat(), (top + y * height).toFloat())

            override fun arcTo(
                centerX: Double, centerY: Double, radius: Double, start: Double, sweep: Double
            ) {
                arcBounds.set(
                    (left + (centerX - radius) * width).toFloat(),
                    (top + (centerY - radius) * height).toFloat(),
                    (left + (centerX + radius) * width).toFloat(),
                    (top + (centerY + radius) * height).toFloat()
                )
                path.arcTo(
                    arcBounds,
                    start.toFloat(), sweep.toFloat(), false
                )
            }

            override fun close() = path.close()
        })
        return path
    }

    private fun drawBackground(
        canvas: Canvas,
        backgroundColorArgb: Long,
        backgroundPattern: String,
        patternDensity: Float = 1f,
        handDrawnPattern: ResolvedHandDrawnPattern? = null,
        handDrawnLayerCache: HandDrawnPatternLayerCache? = null,
        targetSize: Float = LOGICAL_SIZE
    ) {
        drawBackgroundSurface(
            canvas = canvas,
            backgroundColorArgb = backgroundColorArgb,
            backgroundPattern = backgroundPattern,
            patternDensity = patternDensity,
            handDrawnPattern = handDrawnPattern,
            handDrawnLayerCache = handDrawnLayerCache,
            targetSize = targetSize
        )
        PostcardBorderRenderer.drawCurrentWhite(canvas)
    }

    private fun drawBackgroundSurface(
        canvas: Canvas,
        backgroundColorArgb: Long,
        backgroundPattern: String,
        patternDensity: Float = 1f,
        handDrawnPattern: ResolvedHandDrawnPattern? = null,
        handDrawnLayerCache: HandDrawnPatternLayerCache? = null,
        targetSize: Float = LOGICAL_SIZE
    ) {
        canvas.drawColor(backgroundColorArgb.toInt())

        // 157일차 I: Room의 HAND:<해시>와 넘겨받은 무늬의 해시가 같을 때만 그린다. 파일이 없거나
        // 손상돼 무늬가 없으면 아무것도 그리지 않는다(기존 when은 HAND: 값을 모르므로 무동작).
        val handDrawn = HandDrawnPatternCodec.hashOf(backgroundPattern)
            ?.let { hash -> handDrawnPattern?.takeIf { it.hash == hash } }
        if (handDrawn != null) {
            val px = targetSize.roundToInt()
            val layer = handDrawnLayerCache?.layer(
                pattern = handDrawn,
                backgroundColorArgb = backgroundColorArgb,
                density = patternDensity,
                widthPx = px,
                heightPx = px,
                scale = targetSize / LOGICAL_SIZE
            )
            if (layer != null) {
                canvas.drawBitmap(layer, null, RectF(0f, 0f, LOGICAL_SIZE, LOGICAL_SIZE), Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                HandDrawnPatternRenderer.draw(canvas, handDrawn.motif, backgroundColorArgb, patternDensity)
            }
        } else {
            drawBackgroundPattern(
                canvas = canvas,
                backgroundPattern = backgroundPattern,
                backgroundColorArgb = backgroundColorArgb,
                patternDensity = patternDensity
            )
        }
    }

    // 156일차: 배경 탭 무늬 견본이 엽서와 같은 무늬 코드를 쓰도록 접근 범위만 internal로 열었다(계산·시드·색 그대로).
    internal fun drawBackgroundPattern(
        canvas: Canvas,
        backgroundPattern: String,
        backgroundColorArgb: Long,
        patternDensity: Float = 1f
    ) {
        if (backgroundPattern == "NONE") {
            return
        }

        val patternColor =
            getPatternColor(backgroundColorArgb)
        val density =
            patternDensity.coerceIn(0.7f, 1.5f)

        when (backgroundPattern) {
            "CHECKER" -> drawCheckerPattern(canvas, patternColor, density)
            "DOTS" -> drawDotsPattern(canvas, patternColor, density)
            "STRIPES" -> drawStripePattern(canvas, patternColor, density)
            "WAVES" -> drawWavePattern(canvas, patternColor, density)
            "GRID" -> drawGridPattern(canvas, patternColor, density)
            "CROSSHATCH" -> drawCrosshatchPattern(canvas, patternColor, density)
            "SPECKLE" -> drawSpecklePattern(canvas, patternColor, density)
            "HEISEI" -> drawHeiseiPattern(canvas, patternColor, density)
        }
    }

    private fun drawDotsPattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val cellSize = 260f / density
        val horizontalCount = (LOGICAL_SIZE / cellSize).toInt() + 3
        val verticalCount = (LOGICAL_SIZE / cellSize).toInt() + 3
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }

        for (row in -1..verticalCount) {
            val staggerOffset =
                if (row % 2 == 0) 0f else cellSize / 2f

            for (column in -1..horizontalCount) {
                canvas.drawCircle(
                    column * cellSize + staggerOffset,
                    row * cellSize,
                    if ((row + column) % 2 == 0) 13f else 8f,
                    paint
                )
            }
        }
    }

    private fun drawStripePattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
        val spacing = 64f / density
        var offset = -LOGICAL_SIZE

        while (offset < LOGICAL_SIZE * 2f) {
            canvas.drawLine(
                offset,
                0f,
                offset + LOGICAL_SIZE,
                LOGICAL_SIZE,
                paint
            )
            offset += spacing
        }
    }

    private fun drawWavePattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
        val waveLength = 120f / density
        val amplitude = 16f
        val rowSpacing = 70f / density
        var y = 0f

        while (y < LOGICAL_SIZE + rowSpacing) {
            val path =
                Path().apply {
                    moveTo(0f, y)

                    var x = 0f

                    while (x < LOGICAL_SIZE) {
                        quadTo(
                            x + waveLength / 4f,
                            y - amplitude,
                            x + waveLength / 2f,
                            y
                        )
                        quadTo(
                            x + waveLength * 3f / 4f,
                            y + amplitude,
                            x + waveLength,
                            y
                        )
                        x += waveLength
                    }
                }

            canvas.drawPath(path, paint)
            y += rowSpacing
        }
    }

    private fun drawGridPattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        val spacing = 96f / density
        var x = 0f

        while (x <= LOGICAL_SIZE) {
            canvas.drawLine(x, 0f, x, LOGICAL_SIZE, paint)
            x += spacing
        }

        var y = 0f

        while (y <= LOGICAL_SIZE) {
            canvas.drawLine(0f, y, LOGICAL_SIZE, y, paint)
            y += spacing
        }
    }

    private fun drawCrosshatchPattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        val spacing = 80f / density
        var offset = -LOGICAL_SIZE

        while (offset < LOGICAL_SIZE * 2f) {
            canvas.drawLine(
                offset,
                0f,
                offset + LOGICAL_SIZE,
                LOGICAL_SIZE,
                paint
            )
            canvas.drawLine(
                offset,
                LOGICAL_SIZE,
                offset + LOGICAL_SIZE,
                0f,
                paint
            )
            offset += spacing
        }
    }

    private fun drawSpecklePattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }
        val random = Random(SPECKLE_PATTERN_SEED)
        val speckleCount =
            (SPECKLE_COUNT * density).toInt()

        repeat(speckleCount) {
            canvas.drawCircle(
                random.nextFloat() * LOGICAL_SIZE,
                random.nextFloat() * LOGICAL_SIZE,
                3f + random.nextFloat() * 4f,
                paint
            )
        }
    }

    /** 헤이세이풍 편지지처럼, 살짝 흩뿌린 잔꽃 실루엣을 흐리게 반복한다. */
    private fun drawHeiseiPattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }
        val cellSize = 300f / density
        val horizontalCount = (LOGICAL_SIZE / cellSize).toInt() + 3
        val verticalCount = (LOGICAL_SIZE / cellSize).toInt() + 3
        val random = Random(HEISEI_PATTERN_SEED)

        for (row in -1..verticalCount) {
            for (column in -1..horizontalCount) {
                val jitterX = (random.nextFloat() - 0.5f) * cellSize * 0.5f
                val jitterY = (random.nextFloat() - 0.5f) * cellSize * 0.5f
                val centerX = column * cellSize + cellSize / 2f + jitterX
                val centerY = row * cellSize + cellSize / 2f + jitterY

                drawTinyFlower(canvas, centerX, centerY, paint)
            }
        }
    }

    private fun drawTinyFlower(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        paint: Paint
    ) {
        val petalRadius = 7f
        val petalDistance = 9f

        for (petalIndex in 0 until 5) {
            val angle = Math.toRadians((petalIndex * 72f).toDouble())
            val petalX = centerX + (petalDistance * cos(angle)).toFloat()
            val petalY = centerY + (petalDistance * sin(angle)).toFloat()

            canvas.drawCircle(petalX, petalY, petalRadius, paint)
        }

        canvas.drawCircle(centerX, centerY, petalRadius * 0.7f, paint)
    }

    private fun drawStampPhoto(
        canvas: Canvas,
        sourceBitmap: Bitmap,
        stampBounds: RectF,
        edgeBlur: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        zoom: Float = 1f
    ) {
        val stampPath =
            createPinkingPath(
                bounds = stampBounds
            )
        val shadowBounds =
            RectF(
                stampBounds.left + 11f,
                stampBounds.top + 13f,
                stampBounds.right + 11f,
                stampBounds.bottom + 13f
            )
        val shadowPath =
            createPinkingPath(
                bounds = shadowBounds,
                inset = STAMP_BORDER_WIDTH / 2f
            )
        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                // User-selected micro relief: a short, faint contact shadow, without blur.
                color = Color.argb(18, 18, 12, 28)
                style = Paint.Style.FILL
            }

        canvas.drawPath(shadowPath, shadowPaint)
        canvas.save()
        canvas.clipPath(stampPath)
        drawCenterCroppedBitmap(
            canvas = canvas,
            bitmap = sourceBitmap,
            destinationRect = stampBounds,
            edgeBlur = edgeBlur,
            offsetX = offsetX,
            offsetY = offsetY,
            zoom = zoom
        )
        val whiteBorderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                // Clip a doubled centred stroke to leave the existing width inside C2.
                strokeWidth = STAMP_BORDER_WIDTH * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }

        canvas.drawPath(stampPath, whiteBorderPaint)
        canvas.restore()
    }

    private fun drawPolaroidPhoto(
        canvas: Canvas,
        sourceBitmap: Bitmap,
        paperBounds: RectF,
        photoBounds: RectF,
        edgeBlur: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        zoom: Float = 1f
    ) {
        val paperCornerRadius = 18f
        val shadowBounds =
            RectF(
                paperBounds.left + 18f,
                paperBounds.top + 22f,
                paperBounds.right + 18f,
                paperBounds.bottom + 22f
            )
        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 18, 12, 28)
                style = Paint.Style.FILL
            }

        canvas.drawRoundRect(
            shadowBounds,
            paperCornerRadius,
            paperCornerRadius,
            shadowPaint
        )

        val paperPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(255, 253, 248)
                style = Paint.Style.FILL
            }

        canvas.drawRoundRect(
            paperBounds,
            paperCornerRadius,
            paperCornerRadius,
            paperPaint
        )

        val paperOutlinePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(45, 40, 30, 35)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }

        canvas.drawRoundRect(
            paperBounds,
            paperCornerRadius,
            paperCornerRadius,
            paperOutlinePaint
        )

        val photoCornerRadius = 8f
        val photoPath =
            Path().apply {
                addRoundRect(
                    photoBounds,
                    photoCornerRadius,
                    photoCornerRadius,
                    Path.Direction.CW
                )
            }

        canvas.save()
        canvas.clipPath(photoPath)
        drawCenterCroppedBitmap(
            canvas = canvas,
            bitmap = sourceBitmap,
            destinationRect = photoBounds,
            edgeBlur = edgeBlur,
            offsetX = offsetX,
            offsetY = offsetY,
            zoom = zoom
        )
        canvas.restore()

        val photoBorderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(45, 30, 24, 34)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }

        canvas.drawRoundRect(
            photoBounds,
            photoCornerRadius,
            photoCornerRadius,
            photoBorderPaint
        )
    }

    private fun drawTapedFilmPhoto(
        canvas: Canvas,
        sourceBitmap: Bitmap,
        filmBounds: RectF,
        photoBounds: RectF,
        edgeBlur: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        zoom: Float = 1f
    ) {
        val frameCornerRadius = 16f

        val shadowBounds =
            RectF(
                filmBounds.left + 18f,
                filmBounds.top + 22f,
                filmBounds.right + 18f,
                filmBounds.bottom + 22f
            )
        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(70, 18, 12, 28)
                style = Paint.Style.FILL
            }

        canvas.drawRoundRect(shadowBounds, frameCornerRadius, frameCornerRadius, shadowPaint)

        val filmPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(28, 24, 26)
                style = Paint.Style.FILL
            }

        canvas.drawRoundRect(filmBounds, frameCornerRadius, frameCornerRadius, filmPaint)

        canvas.save()
        canvas.clipRect(photoBounds)
        drawCenterCroppedBitmap(
            canvas = canvas,
            bitmap = sourceBitmap,
            destinationRect = photoBounds,
            edgeBlur = edgeBlur,
            offsetX = offsetX,
            offsetY = offsetY,
            zoom = zoom
        )
        canvas.restore()

        val photoBorderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(160, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }

        canvas.drawRect(photoBounds, photoBorderPaint)

        drawFilmSprocketRow(
            canvas = canvas,
            filmBounds = filmBounds,
            centerY = (filmBounds.top + photoBounds.top) / 2f
        )
        drawFilmSprocketRow(
            canvas = canvas,
            filmBounds = filmBounds,
            centerY = (photoBounds.bottom + filmBounds.bottom) / 2f
        )

        drawMaskingTape(
            canvas = canvas,
            centerX = filmBounds.left + TAPED_FILM_TAPE_WIDTH * 0.55f,
            centerY = filmBounds.top
        )
        drawMaskingTape(
            canvas = canvas,
            centerX = filmBounds.right - TAPED_FILM_TAPE_WIDTH * 0.55f,
            centerY = filmBounds.top
        )
    }

    private fun drawFilmSprocketRow(
        canvas: Canvas,
        filmBounds: RectF,
        centerY: Float
    ) {
        val holePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(250, 248, 244)
                style = Paint.Style.FILL
            }

        val margin = TAPED_FILM_PHOTO_SIDE_INSET
        val usableWidth = filmBounds.width() - margin * 2f
        val step = TAPED_FILM_SPROCKET_SIZE + TAPED_FILM_SPROCKET_GAP
        val holeCount = (usableWidth / step).toInt().coerceAtLeast(1)
        val totalHolesWidth = holeCount * step - TAPED_FILM_SPROCKET_GAP
        var x = filmBounds.left + margin + (usableWidth - totalHolesWidth) / 2f

        repeat(holeCount) {
            canvas.drawRoundRect(
                RectF(
                    x,
                    centerY - TAPED_FILM_SPROCKET_SIZE / 2f,
                    x + TAPED_FILM_SPROCKET_SIZE,
                    centerY + TAPED_FILM_SPROCKET_SIZE / 2f
                ),
                6f,
                6f,
                holePaint
            )
            x += step
        }
    }

    private fun drawMaskingTape(
        canvas: Canvas,
        centerX: Float,
        centerY: Float
    ) {
        val tapeBounds =
            RectF(
                centerX - TAPED_FILM_TAPE_WIDTH / 2f,
                centerY - TAPED_FILM_TAPE_HEIGHT / 2f,
                centerX + TAPED_FILM_TAPE_WIDTH / 2f,
                centerY + TAPED_FILM_TAPE_HEIGHT / 2f
            )
        val tapePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 214, 201, 178)
                style = Paint.Style.FILL
            }

        canvas.drawRoundRect(tapeBounds, 4f, 4f, tapePaint)

        val tapeEdgePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(90, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }

        canvas.drawRoundRect(tapeBounds, 4f, 4f, tapeEdgePaint)
    }

    private fun drawLetterPhoto(
        canvas: Canvas,
        sourceBitmap: Bitmap,
        photoBounds: RectF,
        edgeBlur: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        zoom: Float = 1f
    ) {
        val shadowBounds =
            RectF(
                photoBounds.left + 14f,
                photoBounds.top + 18f,
                photoBounds.right + 14f,
                photoBounds.bottom + 18f
            )
        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(55, 18, 12, 28)
                style = Paint.Style.FILL
            }

        canvas.drawRect(shadowBounds, shadowPaint)

        canvas.save()
        canvas.clipRect(photoBounds)
        drawCenterCroppedBitmap(
            canvas = canvas,
            bitmap = sourceBitmap,
            destinationRect = photoBounds,
            edgeBlur = edgeBlur,
            offsetX = offsetX,
            offsetY = offsetY,
            zoom = zoom
        )
        canvas.restore()

        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }

        canvas.drawRect(photoBounds, borderPaint)
    }

    /** 사진과 문구 사이의 얇은 구분선. 오래된 편지지처럼 은은한 갈색 계열로 그린다. */
    private fun drawLetterDivider(
        canvas: Canvas,
        dividerY: Float,
        left: Float,
        right: Float
    ) {
        val dividerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(130, 96, 76, 64)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }

        canvas.drawLine(left, dividerY, right, dividerY, dividerPaint)
    }

    /** 글귀 작성 창의 미리보기가 쓰는 글귀 판 자리. 사진 크기·위치와 무관하다. */
    fun messagePanelFor(layoutStyle: String): RectF =
        layoutFor(layoutStyle).messagePanel

    /** 엽서와 똑같은 글귀 판만 [LOGICAL_SIZE] 좌표로 그린다(작성 창 미리보기용, 158일차). */
    fun drawMessagePanel(
        canvas: Canvas,
        message: String,
        messageFont: String,
        layoutStyle: String,
        messageTextScale: Float
    ) {
        val layout = layoutFor(layoutStyle)
        drawMessage(
            canvas = canvas,
            message = message,
            messageFont = messageFont,
            messagePanel = layout.messagePanel,
            darkOverlay = layout.darkMessageOverlay,
            compact = layout.compactMessage,
            textScale = messageTextScale
        )
    }

    private fun drawMessage(
        canvas: Canvas,
        message: String,
        messageFont: String,
        messagePanel: RectF,
        darkOverlay: Boolean = false,
        compact: Boolean = false,
        textScale: Float = 1f
    ) {
        val normalizedMessage =
            message.trim()

        if (normalizedMessage.isBlank()) {
            return
        }

        // 147일차 D-A안 "절제된 종이 패널": 반경 8, 사진과 같은 아주 옅은
        // 접촉 그림자(+4,+8 · 알파 18). 판 위치·글자·▼는 그대로다.
        if (!darkOverlay) {
            canvas.drawRoundRect(
                RectF(
                    messagePanel.left + MESSAGE_PANEL_SHADOW_DX,
                    messagePanel.top + MESSAGE_PANEL_SHADOW_DY,
                    messagePanel.right + MESSAGE_PANEL_SHADOW_DX,
                    messagePanel.bottom + MESSAGE_PANEL_SHADOW_DY
                ),
                MESSAGE_PANEL_RADIUS,
                MESSAGE_PANEL_RADIUS,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(MESSAGE_PANEL_SHADOW_ALPHA, 18, 12, 28)
                    style = Paint.Style.FILL
                }
            )
        }

        canvas.drawRoundRect(
            messagePanel,
            MESSAGE_PANEL_RADIUS,
            MESSAGE_PANEL_RADIUS,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color =
                    if (darkOverlay) {
                        Color.argb(188, 24, 18, 30)
                    } else {
                        Color.argb(222, 255, 252, 247)
                    }
                style = Paint.Style.FILL
            }
        )

        val baseTextSize =
            when {
                compact && normalizedMessage.length <= 20 -> 50f
                compact && normalizedMessage.length <= 45 -> 46f
                compact -> 40f
                normalizedMessage.length <= 20 -> 62f
                normalizedMessage.length <= 45 -> 56f
                normalizedMessage.length <= 75 -> 50f
                else -> 44f
            }
        val clampedTextScale =
            textScale.coerceIn(0.6f, 1.4f)
        val textSize =
            baseTextSize * clampedTextScale
        val textPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color =
                    if (darkOverlay) {
                        Color.WHITE
                    } else {
                        Color.rgb(47, 37, 43)
                    }
                this.textSize = textSize
                typeface = resolveMessageTypeface(messageFont)
            }
        val horizontalPadding =
            if (compact) 100f else 130f
        val textWidth =
            (messagePanel.width() - horizontalPadding)
                .toInt()
                .coerceAtLeast(1)
        val lineSpacingExtra =
            if (compact) 7f else 10f
        val existingMaxLines =
            if (compact) 3 else 4

        val measureLayout =
            StaticLayout.Builder
                .obtain(
                    normalizedMessage,
                    0,
                    normalizedMessage.length,
                    textPaint,
                    textWidth
                )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(lineSpacingExtra, 1.08f)
                .build()
        val lineHeight =
            if (measureLayout.lineCount > 0) {
                (
                    measureLayout.getLineBottom(0) -
                            measureLayout.getLineTop(0)
                ).toFloat()
            } else {
                textSize * 1.2f
            }.coerceAtLeast(1f)

        val baseIndicatorSize =
            if (compact) 34f else 40f
        val indicatorSize =
            baseIndicatorSize * clampedTextScale
        val verticalPadding = 8f

        val availableHeightForBody =
            (
                messagePanel.height() -
                        verticalPadding * 2f
            ).coerceAtLeast(lineHeight)
        val maxVisibleLines =
            (availableHeightForBody / lineHeight)
                .toInt()
                .coerceAtLeast(1)
        val finalMaxLines =
            minOf(existingMaxLines, maxVisibleLines)

        val textLayout =
            StaticLayout.Builder
                .obtain(
                    normalizedMessage,
                    0,
                    normalizedMessage.length,
                    textPaint,
                    textWidth
                )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(lineSpacingExtra, 1.08f)
                .setMaxLines(finalMaxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setEllipsizedWidth(textWidth)
                .build()

        val bodyTop =
            messagePanel.top + verticalPadding
        val bodyBottom =
            (
                messagePanel.bottom - verticalPadding
            ).coerceAtLeast(bodyTop + lineHeight)

        val textX =
            messagePanel.centerX() - textWidth / 2f
        val textY =
            (bodyTop + bodyBottom) / 2f -
                    textLayout.height / 2f

        canvas.save()
        canvas.clipRect(
            messagePanel.left,
            bodyTop,
            messagePanel.right,
            bodyBottom
        )
        canvas.translate(textX, textY)
        textLayout.draw(canvas)
        canvas.restore()

        val indicatorPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color =
                    if (darkOverlay) {
                        Color.WHITE
                    } else {
                        Color.rgb(47, 37, 43)
                    }
                this.textSize = indicatorSize
                textAlign = Paint.Align.RIGHT
            }

        canvas.drawText(
            "▼",
            messagePanel.right - 30f,
            messagePanel.bottom - 26f,
            indicatorPaint
        )
    }

    private fun drawDate(
        canvas: Canvas,
        capturedAt: Long,
        dateFormat: String,
        datePanel: RectF,
        backgroundColorArgb: Long,
        compact: Boolean = false,
        textScale: Float = 1f
    ) {
        // 147일차 D-B안 "인쇄 날짜형": 흰 판 없이 엽서에 바로 찍힌 날짜.
        // 위치·글자 크기·형식은 그대로, 잉크는 배경 밝기로만 고른다.
        val dateText =
            formatDate(
                capturedAt = capturedAt,
                dateFormat = dateFormat
            )

        val baseDateTextSize =
            if (compact) 30f else 34f
        var renderTextSize =
            baseDateTextSize *
                    textScale.coerceIn(0.6f, 1.8f)
        val dateHorizontalPadding =
            if (compact) 32f else 40f
        val availableDateWidth =
            (datePanel.width() - dateHorizontalPadding)
                .coerceAtLeast(1f)
        val measuredWidth =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = renderTextSize
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                letterSpacing = DATE_PRINT_LETTER_SPACING
            }.measureText(dateText)

        if (measuredWidth > availableDateWidth) {
            renderTextSize *= availableDateWidth / measuredWidth
        }

        val datePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = datePrintInk(backgroundColorArgb)
                textSize = renderTextSize
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                letterSpacing = DATE_PRINT_LETTER_SPACING
            }
        val metrics =
            datePaint.fontMetrics
        val baseline =
            datePanel.centerY() -
                    (metrics.ascent + metrics.descent) / 2f

        canvas.save()
        canvas.clipRect(datePanel)
        canvas.drawText(
            dateText,
            datePanel.centerX(),
            baseline,
            datePaint
        )
        canvas.restore()
    }

    /** 인쇄 날짜 잉크: 밝은 배경은 인트로 날짜와 같은 갈색 잉크, 어두운 배경은 밝은 종이색. */
    internal fun datePrintInk(backgroundColorArgb: Long): Int {
        val color = backgroundColorArgb.toInt()
        val brightness =
            (Color.red(color) * 0.299f + Color.green(color) * 0.587f + Color.blue(color) * 0.114f) / 255f
        return if (brightness < 0.48f) {
            Color.rgb(0xEF, 0xE4, 0xD2)
        } else {
            Color.rgb(0x46, 0x39, 0x2E)
        }
    }

    private fun formatDate(
        capturedAt: Long,
        dateFormat: String
    ): String {
        val resolvedFormat =
            PostcardDateFormat
                .entries
                .firstOrNull { entry -> entry.name == dateFormat }
                ?: PostcardDateFormat.DOT

        return resolvedFormat.format(capturedAt)
    }

    private fun resolveMessageTypeface(
        messageFont: String
    ): Typeface {
        return when (messageFont) {
            "DEFAULT" ->
                Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

            "SANS_SERIF" ->
                Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

            "SERIF" ->
                Typeface.create(Typeface.SERIF, Typeface.NORMAL)

            "MONOSPACE" ->
                Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)

            "CURSIVE" ->
                Typeface.create("cursive", Typeface.NORMAL)

            else ->
                Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
    }

    // 157일차: 손그림 무늬 실험이 기존 무늬와 같은 잉크 규칙을 쓰도록 접근 범위만 internal로 열었다.
    internal fun getPatternColor(
        backgroundColorArgb: Long
    ): Int {
        val color = backgroundColorArgb.toInt()
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        val brightness =
            (red * 0.299f + green * 0.587f + blue * 0.114f) / 255f

        return if (brightness < 0.48f) {
            Color.argb(87, 255, 255, 255)
        } else {
            Color.argb(46, 61, 41, 88)
        }
    }

    private fun drawCheckerPattern(
        canvas: Canvas,
        color: Int,
        density: Float = 1f
    ) {
        val tileSize = 175f / density
        val horizontalCount = (LOGICAL_SIZE / tileSize).toInt() + 2
        val verticalCount = (LOGICAL_SIZE / tileSize).toInt() + 2
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }

        for (row in 0..verticalCount) {
            for (column in 0..horizontalCount) {
                if ((row + column) % 2 == 0) {
                    canvas.drawRect(
                        column * tileSize,
                        row * tileSize,
                        (column + 1) * tileSize,
                        (row + 1) * tileSize,
                        paint
                    )
                }
            }
        }
    }
}
