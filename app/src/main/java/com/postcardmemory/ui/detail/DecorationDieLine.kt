package com.postcardmemory.ui.detail

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect as AndroidRect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import com.postcardmemory.ui.components.TEXT_STICKER_OUTLINE_WIDTH_RATIO
import com.postcardmemory.ui.components.sealImageRes
import com.postcardmemory.ui.theme.GraphiteAccent
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/*
 * 167일차 선택 표시: 고른 꾸미기의 실제 가장자리에서 5dp 떨어진 점선 칼선(C안 확정값).
 * 편집 화면에만 그린다 — 저장·공유 이미지는 PostcardImageExporter가 따로 그리므로 섞이지 않는다.
 */
internal const val DIE_LINE_GAP_DP = 5f
internal const val DIE_LINE_WIDTH_DP = 1.5f
private const val DIE_LINE_UNDERLAY_WIDTH_DP = 3.5f
private const val DIE_LINE_DASH_PERIOD_DP = 9f
private const val DIE_LINE_DASH_ON_RATIO = 0.42f
private val DieLineUnderlay = Color(0xCCFFFDF7)

/** 칼선이 따라갈 모양. 값이 같으면 윤곽도 같으므로 그대로 재사용 열쇠로 쓴다. */
internal sealed interface DieLineSource {
    /** 네모 칸. 모서리 둥글기는 [cornerDp], 또는 한 변 대비 [cornerRatio]. [insetRatio]는 칸에서 들어간 만큼. */
    data class Plate(
        val cornerDp: Float = 0f,
        val cornerRatio: Float = 0f,
        val insetRatio: Float = 0f
    ) : DieLineSource

    /** 배경을 지운 사진. */
    data class Cutout(val uri: Uri) : DieLineSource

    /** 종이 테두리를 입힌 사진(가위·찢기·잡지). */
    data class Paper(val style: PhotoStickerEdgeStyle, val seed: Long) : DieLineSource

    data class Text(val text: String, val fontDp: Float) : DieLineSource

    data class Tape(val style: MaskingTapeEdgeStyle, val widthDp: Float, val heightDp: Float) : DieLineSource

    /** 윤곽을 그림에서 뽑아야 하는 도장(물결, 그림 도장). */
    data class SealMark(val type: SealType) : DieLineSource
}

internal val BasicPhotoDieLine = DieLineSource.Plate(cornerDp = 16f)
internal val LabelDieLine = DieLineSource.Plate()

internal fun photoStickerDieLine(sticker: PhotoStickerItem): DieLineSource =
    when (val style = sticker.renderedEdgeStyle()) {
        PhotoStickerEdgeStyle.DEFAULT ->
            if (sticker.isBackgroundRemoved) DieLineSource.Cutout(sticker.displayedUri) else BasicPhotoDieLine
        PhotoStickerEdgeStyle.POLAROID -> DieLineSource.Plate()
        else -> DieLineSource.Paper(style, sticker.edgeSeed)
    }

internal fun maskingTapeDieLine(tape: MaskingTapeItem): DieLineSource =
    if (tape.edgeStyle == MaskingTapeEdgeStyle.STRAIGHT) {
        DieLineSource.Plate()
    } else {
        DieLineSource.Tape(
            style = tape.edgeStyle,
            widthDp = MASKING_TAPE_BASE_WIDTH.value * tape.lengthScale,
            heightDp = MASKING_TAPE_BASE_HEIGHT.value * tape.thicknessScale
        )
    }

/** 도장 선 굵기는 한 변의 3.5%이고 선 중심이 그만큼 안쪽에 있다(SealShapes.kt). */
internal fun sealDieLine(type: SealType): DieLineSource =
    when (type) {
        SealType.CIRCLE_POSTMARK, SealType.STAR ->
            DieLineSource.Plate(cornerRatio = 0.5f - SEAL_STROKE_RATIO / 2f, insetRatio = SEAL_STROKE_RATIO / 2f)
        SealType.AIR_MAIL ->
            DieLineSource.Plate(cornerRatio = 0.12f + SEAL_STROKE_RATIO / 2f, insetRatio = SEAL_STROKE_RATIO / 2f)
        else -> DieLineSource.SealMark(type)
    }

/** 객체 칸과 칼선. [width]는 배율 1일 때의 칸 너비(dp)라서 지금 칸 너비와의 비가 곧 배율이다. */
internal class DieLineArt(val width: Float, val field: DieLineField)

/** 최근에 고른 객체의 윤곽만 기억한다(화면이 사라지면 함께 사라짐). */
internal class DieLineCache {
    private val arts = LruCache<DieLineSource, DieLineArt>(8)

    operator fun get(source: DieLineSource): DieLineArt? = arts.get(source)

    fun put(source: DieLineSource, art: DieLineArt) {
        arts.put(source, art)
    }

    suspend fun load(context: Context, source: DieLineSource): DieLineArt? =
        arts.get(source)
            ?: withContext(Dispatchers.Default) {
                try {
                    val cutout = (source as? DieLineSource.Cutout)?.let { readCutout(context, it.uri) }
                    dieLineArt(context.resources, source, cutout)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                } catch (_: OutOfMemoryError) {
                    null
                }
            }?.also { put(source, it) }

    /** 화면의 AsyncImage와 같은 로더로 줄여 읽는다. 읽기만 한다. */
    private suspend fun readCutout(context: Context, uri: Uri): Bitmap? {
        val request =
            ImageRequest.Builder(context).data(uri).size(CUTOUT_READ_SIDE).allowHardware(false).build()
        return (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
    }
}

/**
 * 고른 객체의 칼선. 객체 칸과 같은 크기로 얹되 터치는 받지 않는다. 회전·들림은 부모(또는 [modifier])를
 * 따라가므로 그때는 윤곽을 다시 계산하지 않는다.
 */
@Composable
internal fun BoxScope.DecorationDieLine(
    source: DieLineSource,
    cache: DieLineCache,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestSource by rememberUpdatedState(source)
    var art by remember { mutableStateOf(cache[source]) }
    // 그림을 읽지 못했을 때만 기본 칸 모양으로 — 무엇을 골랐는지는 항상 보여야 한다.
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(cache) {
        // 길이를 끄는 중처럼 모양이 계속 바뀌어도 하나씩 끝내고 최신 것으로 건너뛴다.
        snapshotFlow { latestSource }.conflate().collect { wanted ->
            if (wanted !is DieLineSource.Plate) {
                val loaded = cache.load(context, wanted)
                failed = loaded == null
                art = loaded
            }
        }
    }
    val plate = source as? DieLineSource.Plate ?: BasicPhotoDieLine.takeIf { failed }
    val shown = art.takeIf { plate == null }

    Spacer(
        modifier = modifier
            .matchParentSize()
            .drawWithCache {
                val paths =
                    when {
                        plate != null -> listOf(platePath(plate, size, density))
                        shown != null -> fieldPaths(shown, size, density)
                        else -> emptyList()
                    }
                val strokes =
                    paths.map { (path, length) ->
                        val dash = dieLineDash(length, density)
                        fun stroke(widthDp: Float) =
                            Stroke(widthDp * density, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash)
                        Triple(path, stroke(DIE_LINE_UNDERLAY_WIDTH_DP), stroke(DIE_LINE_WIDTH_DP))
                    }
                onDrawBehind {
                    strokes.forEach { (path, underlay, line) ->
                        drawPath(path, DieLineUnderlay, style = underlay)
                        drawPath(path, GraphiteAccent, style = line)
                    }
                }
            }
    )
}

/** 한 바퀴에 딱 떨어지게 점선 간격을 조금 늘이거나 줄인다(이음매에서 점이 겹치지 않게). */
private fun dieLineDash(length: Float, density: Float): PathEffect {
    val period = length / (length / (DIE_LINE_DASH_PERIOD_DP * density)).roundToInt().coerceAtLeast(4)
    return PathEffect.dashPathEffect(
        floatArrayOf(period * DIE_LINE_DASH_ON_RATIO, period * (1f - DIE_LINE_DASH_ON_RATIO))
    )
}

private fun platePath(plate: DieLineSource.Plate, size: Size, density: Float): Pair<Path, Float> {
    val side = size.minDimension
    val out = DIE_LINE_GAP_DP * density - plate.insetRatio * side
    val width = size.width + out * 2f
    val height = size.height + out * 2f
    val corner = plate.cornerDp * density + plate.cornerRatio * side
    val radius = if (corner > 0f) min(corner + DIE_LINE_GAP_DP * density, min(width, height) / 2f) else 0f
    val path =
        Path().apply {
            addRoundRect(RoundRect(-out, -out, size.width + out, size.height + out, CornerRadius(radius)))
        }
    return path to 2f * (width + height) - radius * (8f - 2f * PI.toFloat())
}

private fun fieldPaths(art: DieLineArt, size: Size, density: Float): List<Pair<Path, Float>> {
    val unit = size.width / art.width
    if (!(unit > 0f)) return emptyList()
    return art.field.contours(DIE_LINE_GAP_DP * density / unit).map { points ->
        val path =
            Path().apply {
                for (i in points.indices step 2) {
                    val x = size.width / 2f + points[i] * unit
                    val y = size.height / 2f + points[i + 1] * unit
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        path to dieLineLength(points) * unit
    }
}

/** 객체를 배율 1 크기로 작게 그려 윤곽을 잰다. 칠해진 곳이 없으면 null. */
internal fun dieLineArt(resources: Resources, source: DieLineSource, cutout: Bitmap? = null): DieLineArt? =
    when (source) {
        is DieLineSource.Plate -> null

        is DieLineSource.Cutout ->
            cutout?.let { bitmap ->
                measuredArt(PHOTO_SIDE, PHOTO_SIDE, close = 0f) { canvas, paint ->
                    canvas.drawBitmap(bitmap, null, fitRect(bitmap, PHOTO_SIDE), paint)
                }
            }

        is DieLineSource.Paper ->
            photoStickerPaperSpec(source.style, source.seed)?.paperOutline?.let { outline ->
                // 찢긴 잔결을 한 올씩 따라가지 않도록 얕은 굴곡은 메운다.
                measuredArt(PHOTO_SIDE, PHOTO_SIDE, close = PHOTO_SIDE * 0.117f) { canvas, paint ->
                    canvas.drawPath(polygon(outline.map { it.x * PHOTO_SIDE to it.y * PHOTO_SIDE }), paint)
                }
            }

        is DieLineSource.Tape ->
            measuredArt(source.widthDp, source.heightDp, close = source.heightDp * 0.4f) { canvas, paint ->
                canvas.drawPath(
                    polygon(maskingTapeOutlinePoints(source.widthDp, source.heightDp, source.style)), paint
                )
            }

        is DieLineSource.Text -> {
            // TextStickerContent와 같은 글꼴·외곽선·원점.
            val outline = source.fontDp * TEXT_STICKER_OUTLINE_WIDTH_RATIO
            val bounds = AndroidRect()
            val measure =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    textSize = source.fontDp * TEXT_MEASURE_SCALE
                }
            measure.getTextBounds(source.text, 0, source.text.length, bounds)
            val width = bounds.width() / TEXT_MEASURE_SCALE + outline
            val height = bounds.height() / TEXT_MEASURE_SCALE + outline
            measuredArt(width, height, close = source.fontDp * 0.6f) { canvas, _ ->
                measure.style = Paint.Style.FILL_AND_STROKE
                measure.strokeWidth = outline * TEXT_MEASURE_SCALE
                measure.strokeJoin = Paint.Join.ROUND
                canvas.scale(1f / TEXT_MEASURE_SCALE, 1f / TEXT_MEASURE_SCALE)
                canvas.drawText(
                    source.text,
                    -bounds.left + measure.strokeWidth / 2f,
                    -bounds.top + measure.strokeWidth / 2f,
                    measure
                )
            }
        }

        is DieLineSource.SealMark ->
            measuredArt(SEAL_SIDE, SEAL_SIDE, close = SEAL_SIDE * 0.24f) { canvas, paint ->
                val image = sealImageRes(source.type)
                if (image != null) {
                    val options =
                        BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            .also { BitmapFactory.decodeResource(resources, image, it) }
                    options.inJustDecodeBounds = false
                    options.inScaled = false
                    options.inSampleSize = (maxOf(options.outWidth, options.outHeight) / CUTOUT_READ_SIDE).coerceAtLeast(1)
                    BitmapFactory.decodeResource(resources, image, options)?.let { bitmap ->
                        canvas.drawBitmap(bitmap, null, fitRect(bitmap, SEAL_SIDE), paint)
                        bitmap.recycle()
                    }
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = SEAL_SIDE * SEAL_STROKE_RATIO
                    canvas.drawPath(waveCancelPath(SEAL_SIDE), paint)
                }
            }
    }

private fun measuredArt(
    width: Float,
    height: Float,
    close: Float,
    draw: (AndroidCanvas, Paint) -> Unit
): DieLineArt? {
    // 가장 작은 배율(0.5배)에서도 5dp 바깥 선이 칸 안에 들어오게 둘레를 남긴다.
    val pad = close + DIE_LINE_GAP_DP / MIN_SCALE + 3f
    val fullWidth = width + pad * 2f
    val fullHeight = height + pad * 2f
    // 긴 글자·긴 테이프는 칸을 키워 계산량을 묶는다.
    val cell = maxOf(CELL_DP, sqrt(fullWidth * fullHeight / MAX_CELLS))
    val columns = ceil(fullWidth / cell).toInt()
    val rows = ceil(fullHeight / cell).toInt()
    val bitmap = Bitmap.createBitmap(columns, rows, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(columns * rows)
    AndroidCanvas(bitmap).apply {
        scale(1f / cell, 1f / cell)
        translate((columns * cell - width) / 2f, (rows * cell - height) / 2f)
        draw(this, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = AndroidColor.BLACK })
    }
    bitmap.getPixels(pixels, 0, columns, 0, 0, columns, rows)
    bitmap.recycle()
    val filled = BooleanArray(pixels.size) { (pixels[it] ushr 24) >= PHOTO_STICKER_CUTOUT_ALPHA_THRESHOLD }
    if (filled.none { it }) return null
    return DieLineArt(width, dieLineField(columns, rows, cell, close, filled))
}

private fun fitRect(bitmap: Bitmap, side: Float): RectF {
    val fit = min(side / bitmap.width, side / bitmap.height)
    val halfWidth = bitmap.width * fit / 2f
    val halfHeight = bitmap.height * fit / 2f
    return RectF(side / 2f - halfWidth, side / 2f - halfHeight, side / 2f + halfWidth, side / 2f + halfHeight)
}

private fun polygon(points: List<Pair<Float, Float>>) =
    AndroidPath().apply {
        points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }

/** SealShapes.kt drawWaveCancel과 같은 물결 네 줄. */
private fun waveCancelPath(side: Float) =
    AndroidPath().apply {
        for (line in 1..4) {
            val y = side / 5f * line
            moveTo(0f, y)
            var x = 0f
            var up = true
            while (x < side) {
                val end = (x + side * 0.22f).coerceAtMost(side)
                quadTo(x + side * 0.11f, y + side * if (up) -0.08f else 0.08f, end, y)
                x = end
                up = !up
            }
        }
    }

private const val PHOTO_SIDE = 120f
private const val SEAL_SIDE = 90f
private const val SEAL_STROKE_RATIO = 0.035f
private const val MIN_SCALE = 0.5f
private const val CELL_DP = 0.75f
private const val MAX_CELLS = 40_000f
private const val CUTOUT_READ_SIDE = 320
/** 글자 폭을 정수 px로 재는 오차를 줄이려고 크게 재고 줄여 그린다. */
private const val TEXT_MEASURE_SCALE = 3f
