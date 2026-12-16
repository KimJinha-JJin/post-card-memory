package com.postcardmemory.ui.detail.inkpad

import android.graphics.BlurMaskFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * 162일차 문구 작업대(F 미니 원목 스탬프 + P1 사각 큐브 인주통) 그리기.
 *
 * 몸체·인주 명암·광택은 미리 뽑은 이미지(stationery.js → export-lab-assets.html)이고,
 * 윗면 문양·인주색·접촉 그림자·눌린 자국·점착은 여기서 그린다. 정식 앱과 디버그 조작감
 * 실험실이 같은 함수를 쓴다. 좌표는 작업대 세계 mm(x 오른쪽, y 위, z 앞), 정사영 카메라.
 */

/** 이미지 자원의 카메라·발 위치(export-lab-assets.html 추출값). */
object InkpadGeo {
    const val ASSET_PX_PER_MM = 10f
    val camR = floatArrayOf(0.84805f, 0f, -0.52992f)
    val camU = floatArrayOf(-0.24058f, 0.89101f, -0.38501f)
    val light = floatArrayOf(-0.52746f, 0.74803f, 0.40279f)
    /** 카메라를 향하는 방향(깊이 정렬용, 요 32° · 피치 27°). */
    val toCamera = floatArrayOf(0.47212f, 0.45399f, 0.75556f)

    val fFoot = Offset(172.03f, 295.54f)
    const val F_HEIGHT_MM = 24.5f
    const val F_RUBBER_HALF_MM = 11.7f
    /** 라벨 안 문양 칸 반폭: 라벨 18mm, 여백 0.16. */
    const val F_LABEL_INNER_HALF_MM = 18f * (1f - 2f * 0.16f) / 2f
    const val F_HALF_MM = 12.5f

    val p1Foot = Offset(254.92f, 214.62f)
    const val INK_TOP_MM = 15f
    const val INK_HALF_MM = 12f
    const val PAD_HALF_MM = 17.5f
    /** 인주통 단(반폭, 윗면 높이): 깔린 뚜껑 → 몸체 → 인주. stationery.js P1 치수. */
    val PAD_TIERS = listOf(17.5f to 4.4f, 16.2f to 12.4f, 13f to INK_TOP_MM)
}

/** 작업대 화면 투영. [center] 세계 좌표가 화면 가운데(세로 55%)에 온다. */
open class InkpadStage(
    val width: Float,
    val height: Float,
    val pxPerMm: Float,
    center: FloatArray,
    val padPos: FloatArray
) {
    val imageScale = pxPerMm / InkpadGeo.ASSET_PX_PER_MM
    private val origin: Offset

    init {
        val c = rawProject(center[0], center[1], center[2])
        origin = Offset(width / 2f - c.x, height * 0.55f - c.y)
    }

    private fun rawProject(x: Float, y: Float, z: Float): Offset {
        val r = InkpadGeo.camR
        val u = InkpadGeo.camU
        return Offset((x * r[0] + y * r[1] + z * r[2]) * pxPerMm, -(x * u[0] + y * u[1] + z * u[2]) * pxPerMm)
    }

    fun project(x: Float, y: Float, z: Float): Offset = origin + rawProject(x, y, z)

    /** 작업대에 놓인 도장 블록이 화면에서 차지하는 대략적인 사각형. */
    fun stampBounds(bench: FloatArray): Rect {
        val top = project(bench[0], InkpadGeo.F_HEIGHT_MM, bench[1])
        val left = project(bench[0] - InkpadGeo.F_HALF_MM, 0f, bench[1] + InkpadGeo.F_HALF_MM)
        val right = project(bench[0] + InkpadGeo.F_HALF_MM, 0f, bench[1] - InkpadGeo.F_HALF_MM)
        val bottom = project(bench[0] + InkpadGeo.F_HALF_MM, 0f, bench[1] + InkpadGeo.F_HALF_MM)
        val backTop = project(bench[0] - InkpadGeo.F_HALF_MM, InkpadGeo.F_HEIGHT_MM, bench[1] - InkpadGeo.F_HALF_MM)
        return Rect(left.x, minOf(top.y, backTop.y), right.x, bottom.y)
    }
}

/**
 * 작업대 자리 → 인주 위 떠 있는 자리(0..1). 먼저 제자리에서 곧게 들어 올린 뒤 인주통 위로 옮긴다(163일차 확정).
 * 앞쪽(z)으로 먼저 빠지고 옆(x)으로는 조금 늦게 움직여 옆 도장 몸체를 뚫고 지나가지 않는다.
 */
fun inkpadTravelPos(bench: FloatArray, padPos: FloatArray, fraction: Float, liftMm: Float = TRAVEL_LIFT_MM): FloatArray {
    val f = fraction.coerceIn(0f, 1f)
    val lift = cosineEase(f / TRAVEL_LIFT_END)
    val move = cosineEase((f - TRAVEL_MOVE_START) / (1f - TRAVEL_MOVE_START))
    val hover = InkpadGeo.INK_TOP_MM + PressTimeline.HOVER_MM
    return floatArrayOf(
        bench[0] + (padPos[0] - bench[0]) * move.pow(TRAVEL_SIDE_LAG),
        liftMm * lift + (hover - liftMm) * move,
        bench[1] + (padPos[1] - bench[1]) * move
    )
}

/** 옆으로 움직이기 전에 곧게 들어 올리는 높이(mm). */
const val TRAVEL_LIFT_MM = 12f
private const val TRAVEL_LIFT_END = 0.42f
private const val TRAVEL_MOVE_START = 0.36f
private const val TRAVEL_SIDE_LAG = 1.35f

/** 누르기 중 도장 위치(인주 위). */
fun inkpadPressPos(padPos: FloatArray, pose: PressPose?): FloatArray {
    val h = pose?.heightMm ?: PressTimeline.HOVER_MM
    return floatArrayOf(padPos[0], InkpadGeo.INK_TOP_MM + h, padPos[1])
}

/**
 * 작업대 한 장면. [activeIndex] 도장은 [activeWorld]에 그리고, 나머지는 작업대 자리에 둔다.
 * [pose]는 인주 표면(눌린 자국·점착) 상태 — 누르기 중이거나 그 직후 복원 중일 때만 준다.
 */
fun DrawScope.drawInkpadBench(
    stage: InkpadStage,
    stamps: List<InkStampArt>,
    benchPositions: List<FloatArray>,
    activeIndex: Int?,
    activeWorld: FloatArray?,
    pose: PressPose?,
    pad: InkPadArt,
    ink: Color,
    background: Boolean = true
) {
    if (background) {
        // 작업대(낙서 도구 트레이와 같은 종이 작업대 색)
        drawRect(Brush.verticalGradient(listOf(Color(0xFFF3ECDF), Color(0xFFE6DAC4))))
    }
    val padPos = stage.padPos
    val resting =
        benchPositions.mapIndexedNotNull { i, p -> if (activeIndex == i) null else PlacedStamp(stamps[i], floatArrayOf(p[0], 0f, p[1])) }
    val active = if (activeIndex != null && activeWorld != null) PlacedStamp(stamps[activeIndex], activeWorld) else null

    // 바닥 그림자는 모든 물체보다 먼저 — 옆 도장·인주통 몸체 위로 덧칠되지 않는다
    drawCastShadow(stage, resting.flatMap { shadowsOnLevel(stage, it.spec, it.world, 0f) }, 0f)
    if (active != null) drawCastShadow(stage, shadowsOnLevel(stage, active.spec, active.world, 0f), active.world[1])

    data class Item(val depth: Float, val draw: () -> Unit)
    val items = mutableListOf<Item>()
    val padDepth = if (pad.spec.drawFirst) Float.NEGATIVE_INFINITY else dot(floatArrayOf(padPos[0], 8f, padPos[1]), InkpadGeo.toCamera)
    items += Item(padDepth) { drawPad(stage, pad, ink, pose, active) }
    resting.forEach { stamp ->
        items += Item(dot(floatArrayOf(stamp.world[0], 12f, stamp.world[2]), InkpadGeo.toCamera)) {
            drawStamp(stage, stamp, ink, resting.filter { it !== stamp } + listOfNotNull(active), sunkIn = null)
        }
    }
    items.sortedBy { it.depth }.forEach { it.draw() }

    if (active != null) {
        val w = active.world
        val overPad = abs(w[0] - padPos[0]) < pad.spec.halfMm && abs(w[2] - padPos[1]) < pad.spec.halfMm
        drawStamp(stage, active, ink, resting, sunkIn = pad.spec.takeIf { overPad && w[1] < InkpadGeo.INK_TOP_MM })
    }
}

/** 세계 좌표 [world](x, y, z)에 놓인 도장. */
private class PlacedStamp(val art: InkStampArt, val world: FloatArray) {
    val spec get() = art.spec
}

private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

/** 인주색·질감이 바뀔 때만 인주 층을 다시 합성한다. 원본 ARGB는 바꾸지 않는다. */
class InkLayerCache(shade: ImageBitmap, gloss: ImageBitmap) {
    private val w = shade.width
    private val h = shade.height
    private val shadePx = IntArray(w * h).also { shade.asAndroidBitmap().getPixels(it, 0, w, 0, 0, w, h) }
    private val glossPx = IntArray(w * h).also { gloss.asAndroidBitmap().getPixels(it, 0, w, 0, 0, w, h) }
    private val shadeRef = shadeReference(shadePx)
    private var key: Pair<Long, InkLook>? = null
    private var cached: ImageBitmap? = null

    fun get(inkArgb: Long, look: InkLook): ImageBitmap {
        val k = inkArgb to look
        cached?.let { if (key == k) return it }
        val px = composeInkPixels(shadePx, glossPx, inkArgb.toInt(), look.strengthPct, look.glossPct, look.darkLift, shadeRef, INK_RELIEF_CONTRAST)
        val bmp = android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        key = k
        cached = bmp
        return bmp
    }
}

private fun DrawScope.drawPad(
    stage: InkpadStage,
    pad: InkPadArt,
    ink: Color,
    pose: PressPose?,
    active: PlacedStamp?
) {
    val padPos = stage.padPos
    val padBody = pad.body
    val inkLayer = pad.inkLayer
    val foot = stage.project(padPos[0], 0f, padPos[1])
    val tl = foot - pad.spec.imageFoot * stage.imageScale
    val dstOffset = IntOffset(tl.x.roundToInt(), tl.y.roundToInt())
    val dstSize = IntSize((padBody.width * stage.imageScale).roundToInt(), (padBody.height * stage.imageScale).roundToInt())
    val q = FilterQuality.High
    drawImage(padBody, IntOffset.Zero, IntSize(padBody.width, padBody.height), dstOffset, dstSize, filterQuality = q)
    // 인주: 평평한 원색 → 명암(요철 세기) → 어두운 색 보정 → 광택
    drawImage(inkLayer, IntOffset.Zero, IntSize(inkLayer.width, inkLayer.height), dstOffset, dstSize, filterQuality = q)

    if (active != null) drawStampShadowOnPad(stage, pad.spec, active)
    if (pose == null || active == null) return
    val maxDent = PressTimeline.MAX_DEPTH_MM * PressTimeline.A3_DEPTH_FACTOR
    val dentRatio = (pose.dentMm / maxDent).coerceIn(0f, 1f)
    val dent = active.spec.dent
    fun ip(x: Float, z: Float, y: Float = InkpadGeo.INK_TOP_MM) = stage.project(padPos[0] + x, y, padPos[1] + z)
    val foot2 =
        Path().apply {
            dent.forEachIndexed { i, p -> ip(p.x, p.y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            close()
        }
    if (dentRatio > 0.001f) {
        // 눌린 자리: 살짝 어둡고, 둘레에 밀려난 얇은 턱이 빛을 받는다 — 출렁임 없이 천천히 되돌아온다
        drawPath(foot2, Color.Black.copy(alpha = 0.16f * dentRatio))
        drawPath(foot2, Color.White.copy(alpha = 0.28f * dentRatio), style = Stroke(width = 0.35f * stage.pxPerMm))
    }
    if (pose.tack > 0.001f) {
        // 분리 점착: 인면 가장자리와 표면 사이 가는 실 몇 가닥 + 따라 올라온 표면의 옅은 광택
        val top = InkpadGeo.INK_TOP_MM + pose.heightMm
        val strandColor = ink.copy(alpha = 0.85f * pose.tack)
        val w = 0.28f * stage.pxPerMm
        active.spec.strandX.forEach { x ->
            val z = frontEdge(dent, x)
            drawLine(strandColor, ip(x, z), ip(x, z, top), strokeWidth = w)
        }
        active.spec.strandZ.forEach { z ->
            val x = rightEdge(dent, z)
            drawLine(strandColor, ip(x, z), ip(x, z, top), strokeWidth = w)
        }
        drawPath(foot2, Color.White.copy(alpha = 0.18f * pose.tack), style = Stroke(width = 0.6f * stage.pxPerMm))
    }
}

/** 윤곽에서 x = [x]인 앞쪽(z가 큰) 가장자리. */
internal fun frontEdge(outline: List<Offset>, x: Float): Float =
    outline.indices.mapNotNull { i ->
        val a = outline[i]
        val b = outline[(i + 1) % outline.size]
        if (a.x == b.x || (a.x - x) * (b.x - x) > 0f) null else a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
    }.maxOrNull() ?: 0f

/** 윤곽에서 z = [z]인 오른쪽(x가 큰) 가장자리. */
private fun rightEdge(outline: List<Offset>, z: Float): Float = frontEdge(outline.map { Offset(it.y, it.x) }, z)

private fun DrawScope.drawStamp(
    stage: InkpadStage,
    stamp: PlacedStamp,
    ink: Color,
    /** 이 도장에 그림자를 드리울 수 있는 다른 도장들. */
    casters: List<PlacedStamp>,
    /** 인주에 눌려 들어간 상태면 그 인주통. */
    sunkIn: InkPadSpec?
) {
    val rect = stampImageBounds(stage, stamp.spec, stamp.world)
    val stampBody = stamp.art.body
    val body = {
        drawImage(
            stampBody,
            IntOffset.Zero,
            IntSize(stampBody.width, stampBody.height),
            IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
            IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
            filterQuality = FilterQuality.High
        )
        drawLabelPattern(stage, stamp, ink)
        casters.forEach { drawStampShadowOnStamp(stage, it, stamp) }
    }
    if (sunkIn != null) {
        // 인주 윗면에 닿은 앞쪽 가장자리 아래로 들어간 부분은 인주에 가려진다(눌려 들어감)
        val edge = sinkEdge(stage, stamp.spec, sunkIn)
        val clip =
            Path().apply {
                moveTo(-10_000f, -10_000f)
                lineTo(10_000f, -10_000f)
                lineTo(10_000f, edge.first().y)
                edge.forEach { lineTo(it.x, it.y) }
                lineTo(-10_000f, edge.last().y)
                close()
            }
        clipPath(clip) { body() }
    } else {
        body()
    }
}

/** 인주 윗면에 닿은 바닥 윤곽 중 화면 아래쪽 가장자리(오른쪽 끝 → 왼쪽 끝). 인주보다 넓은 바닥은 인주 가장자리까지만 본다. */
internal fun sinkEdge(stage: InkpadStage, spec: InkStampSpec, pad: InkPadSpec): List<Offset> {
    val h = pad.inkHalfMm
    val hull =
        convexHull(
            spec.base.map { stage.project(stage.padPos[0] + it.x.coerceIn(-h, h), InkpadGeo.INK_TOP_MM, stage.padPos[1] + it.y.coerceIn(-h, h)) }
        )
    val left = hull.minBy { it.x }
    val right = hull.maxBy { it.x }
    val below = hull.filter { it != left && it != right && (it.y - left.y) * (right.x - left.x) > (right.y - left.y) * (it.x - left.x) }
    return listOf(right) + below.sortedByDescending { it.x } + left
}

/**
 * 작업대와 같은 도장 한 개를 (0, 0)에 찍힐 문양을 덮도록 그린다(엽서에 찍는 장면용).
 * 엽서의 문양은 정면, 도장은 비스듬히 본 그림이라 발바닥 중심을 그대로 맞추면 눌린 동안 문양 아래쪽이
 * 삐져나온다. 그래서 몸체를 [HELD_COVER_MM]만큼 아래에 둔다. 찍히는 자리와는 무관하다.
 * 몸체 이미지에는 바닥 그림자가 없으므로 작업대와 같은 빛의 그림자를 한 번만 그린다.
 * [gapMm]은 종이에서 떠 있는 높이로, 그림자만 그만큼 아래로 떨어지고 옅어진다.
 */
internal fun DrawScope.drawHeldStamp(art: InkStampArt, ink: Color, pxPerMm: Float, gapMm: Float) {
    val stage = InkpadStage(0f, 0f, pxPerMm, floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f))
    val drop = Offset(0f, -stage.project(0f, gapMm, 0f).y)
    val outlines = shadowsOnLevel(stage, art.spec, floatArrayOf(0f, gapMm, 0f), 0f).map { outline -> outline.map { it + drop } }
    translate(top = HELD_COVER_MM * pxPerMm) {
        drawCastShadow(stage, outlines, gapMm)
        drawStamp(stage, PlacedStamp(art, floatArrayOf(0f, 0f, 0f)), ink, emptyList(), sunkIn = null)
    }
}

internal const val HELD_COVER_MM = 9f
/** 든 미니 도장의 기준점에서 몸체 맨 아래까지(내려 둔 만큼 + 발바닥 앞 모서리 7.8mm + 틈). */
internal const val HELD_BODY_BELOW_MM = HELD_COVER_MM + 9f

/** 윗면 종이 라벨의 문양을 잉크색으로 칠한다. */
private fun DrawScope.drawLabelPattern(stage: InkpadStage, stamp: PlacedStamp, ink: Color) {
    val w = stamp.world
    val y = w[1] + stamp.spec.labelY
    val z = w[2] + stamp.spec.labelZ
    val h = stamp.spec.labelHalfMm
    val tl = stage.project(w[0] - h, y, z - h)
    val tr = stage.project(w[0] + h, y, z - h)
    val bl = stage.project(w[0] - h, y, z + h)
    val bmp = stamp.art.pattern.asAndroidBitmap()
    // 문양 비율을 지키며 정사각 칸 안 가운데에 둔다
    val side = maxOf(bmp.width, bmp.height).toFloat()
    val ox = (side - bmp.width) / 2f
    val oy = (side - bmp.height) / 2f
    val m = android.graphics.Matrix()
    m.setPolyToPoly(
        floatArrayOf(-ox, -oy, side - ox, -oy, -ox, side - oy),
        0,
        floatArrayOf(tl.x, tl.y, tr.x, tr.y, bl.x, bl.y),
        0,
        3
    )
    val paint =
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(ink.toArgb(), PorterDuff.Mode.SRC_IN)
            alpha = (0.88f * 255).roundToInt()
        }
    drawIntoCanvas { it.nativeCanvas.drawBitmap(bmp, m, paint) }
}

// ---------------------------------------------------------------- 그림자
// 이미지 자원을 구운 빛(InkpadGeo.light, 왼쪽 위 앞)과 같은 방향으로 블록을 각 면에 투사한다.
// 받는 면(바닥, 인주통 세 단, 옆 도장 윗면·앞면)마다 그 면 안에만 그려 떠다니는 얼룩이 없다.

/** 윤곽에서 z가 [minZ] 이상인 부분. */
private fun inFrontOf(outline: List<Offset>, minZ: Float): List<Offset> =
    outline.indices.flatMap { i ->
        val a = outline[i]
        val b = outline[(i + 1) % outline.size]
        listOfNotNull(
            a.takeIf { it.y >= minZ },
            if ((a.y - minZ) * (b.y - minZ) < 0f) Offset(a.x + (b.x - a.x) * (minZ - a.y) / (b.y - a.y), minZ) else null
        )
    }

/** [w]에 놓인 부품의 꼭짓점 중 [minY]보다 높고 [minZ]보다 빛 쪽에 있는 부분. 없으면 빈 목록. */
private fun casterPoints(part: StampPart, w: FloatArray, minY: Float, minZ: Float): List<FloatArray> {
    val y0 = maxOf(w[1] + part.y0, minY)
    val y1 = w[1] + part.y1
    if (y1 <= y0) return emptyList()
    return listOf(y0 to part.lower, y1 to part.upper).flatMap { (y, outline) ->
        val points = if (minZ == Float.NEGATIVE_INFINITY) outline else inFrontOf(outline, minZ - w[2])
        points.map { floatArrayOf(w[0] + it.x, y, w[2] + it.y) }
    }
}

/** 높이 [level]의 수평면에 떨어지는 그림자 윤곽들(화면 좌표, 부품마다 하나). */
internal fun shadowsOnLevel(stage: InkpadStage, spec: InkStampSpec, w: FloatArray, level: Float): List<List<Offset>> {
    val l = InkpadGeo.light
    return spec.parts
        .map { part ->
            convexHull(
                casterPoints(part, w, level, Float.NEGATIVE_INFINITY)
                    .map { p -> ((p[1] - level) / l[1]).let { t -> stage.project(p[0] - l[0] * t, level, p[2] - l[2] * t) } }
            )
        }
        .filter { it.size >= 3 }
}

/** z = [faceZ]인 앞면에 떨어지는 그림자 윤곽들(화면 좌표, 부품마다 하나). */
internal fun shadowsOnFront(stage: InkpadStage, spec: InkStampSpec, w: FloatArray, faceZ: Float): List<List<Offset>> {
    val l = InkpadGeo.light
    return spec.parts
        .map { part ->
            convexHull(
                casterPoints(part, w, Float.NEGATIVE_INFINITY, faceZ)
                    .map { p -> ((p[2] - faceZ) / l[2]).let { t -> stage.project(p[0] - l[0] * t, p[1] - l[1] * t, faceZ) } }
            )
        }
        .filter { it.size >= 3 }
}

private fun polygon(points: List<Offset>) =
    android.graphics.Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }

/** 낙서 도구에 맞춘 옅은 그림자. [gapMm]만큼 떠 있을수록 옅고 부드럽다. 여러 윤곽은 한 덩어리로 칠해 겹친 곳이 진해지지 않는다. */
private fun DrawScope.drawCastShadow(stage: InkpadStage, outlines: List<List<Offset>>, gapMm: Float, clip: android.graphics.Path? = null) {
    val path = android.graphics.Path()
    outlines.forEach { path.op(polygon(it), android.graphics.Path.Op.UNION) }
    if (path.isEmpty) return
    val gap = gapMm.coerceAtLeast(0f)
    val alpha = (0.30f - gap * 0.012f).coerceIn(0.08f, 0.30f)
    val blur = (1.0f + gap * 0.18f) * stage.pxPerMm
    if (clip != null) {
        // 받는 면에 닿지 않는 그림자는 그리지 않는다(도장이 여럿이라 대부분 여기서 끝난다)
        val from = android.graphics.RectF().also { path.computeBounds(it, true) }
        val onto = android.graphics.RectF().also { clip.computeBounds(it, true) }
        from.inset(-2f * blur, -2f * blur)
        if (!android.graphics.RectF.intersects(from, onto)) return
    }
    val paint =
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((alpha * 255).roundToInt(), 0x3B, 0x2D, 0x20)
            maskFilter = BlurMaskFilter(blur.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL)
        }
    drawIntoCanvas {
        val c = it.nativeCanvas
        c.save()
        if (clip != null) c.clipPath(clip)
        c.drawPath(path, paint)
        c.restore()
    }
}

private fun levelOutline(stage: InkpadStage, cx: Float, cz: Float, outline: List<Offset>, y: Float) =
    polygon(outline.map { stage.project(cx + it.x, y, cz + it.y) })

/** 인주통 단(뚜껑·몸체·인주)마다 모서리를 깎은 폭(mm). 두 인주통 이미지가 같은 값으로 만들어졌다. */
private val PAD_TIER_BEVELS = floatArrayOf(1.6f, 2.2f, 1f)

/** 깎인 모서리 때문에 배경이 보이는 뒤·왼쪽과 두 귀퉁이를 뺀 단의 윗면. 그림자가 인주통 밖에 떠 보이지 않게 한다. */
private fun tierTopOutline(half: Float, bevel: Float): List<Offset> {
    val inner = half - bevel
    return listOf(
        Offset(-inner, -inner), Offset(inner, -inner), Offset(half, -inner + 0.82f * bevel),
        Offset(half, half), Offset(-inner + 0.4f * bevel, half), Offset(-inner, inner)
    )
}

/** 인주통의 뚜껑 윗면·몸체 윗면·인주 윗면에 단마다 나눠 떨어지는 그림자(위 단에 가려진 곳은 뺀다). */
private fun DrawScope.drawStampShadowOnPad(stage: InkpadStage, pad: InkPadSpec, stamp: PlacedStamp) {
    val (px, pz) = stage.padPos
    pad.tiers.forEachIndexed { i, (half, top) ->
        val outlines = shadowsOnLevel(stage, stamp.spec, stamp.world, top)
        if (outlines.isEmpty()) return@forEachIndexed
        val clip = levelOutline(stage, px, pz, tierTopOutline(half, PAD_TIER_BEVELS[i]), top)
        pad.tiers.getOrNull(i + 1)?.let { (upperHalf, upperTop) ->
            val corners = listOf(-upperHalf, upperHalf).flatMap { x -> listOf(-upperHalf, upperHalf).map { z -> x to z } }
            val silhouette = convexHull(corners.flatMap { (x, z) -> listOf(top, upperTop).map { y -> stage.project(px + x, y, pz + z) } })
            clip.op(polygon(silhouette), android.graphics.Path.Op.DIFFERENCE)
        }
        drawCastShadow(stage, outlines, stamp.world[1] - top, clip)
    }
}

/** 다른 도장 [caster]가 도장 [stamp]의 윗면과 앞면에 드리우는 그림자. 오른쪽 면은 빛을 등져 이미지에 이미 어둡다. */
private fun DrawScope.drawStampShadowOnStamp(stage: InkpadStage, caster: PlacedStamp, stamp: PlacedStamp) {
    val c = caster.world
    val w = stamp.world
    stamp.spec.top?.let { (height, outline) ->
        val top = w[1] + height
        drawCastShadow(stage, shadowsOnLevel(stage, caster.spec, c, top), c[1] - top, levelOutline(stage, w[0], w[2], outline, top))
    }
    stamp.spec.front?.let { front ->
        val sideGap =
            (maxOf(abs(c[0] - w[0]), abs(c[2] - w[2])) - caster.spec.baseHalfMm - stamp.spec.baseHalfMm).coerceAtLeast(0f)
        val faceZ = w[2] + front.z
        val face =
            listOf(-front.halfX to front.y0, front.halfX to front.y0, front.halfX to front.y1, -front.halfX to front.y1)
                .map { (x, y) -> stage.project(w[0] + x, w[1] + y, faceZ) }
        drawCastShadow(stage, shadowsOnFront(stage, caster.spec, c, faceZ), sideGap, polygon(face))
    }
}

internal fun convexHull(points: List<Offset>): List<Offset> {
    val p = points.sortedWith(compareBy({ it.x }, { it.y }))
    if (p.size < 3) return p
    fun cross(o: Offset, a: Offset, b: Offset) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val lower = mutableListOf<Offset>()
    for (pt in p) {
        while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), pt) <= 0f) lower.removeAt(lower.size - 1)
        lower += pt
    }
    val upper = mutableListOf<Offset>()
    for (pt in p.asReversed()) {
        while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), pt) <= 0f) upper.removeAt(upper.size - 1)
        upper += pt
    }
    return lower.dropLast(1) + upper.dropLast(1)
}
