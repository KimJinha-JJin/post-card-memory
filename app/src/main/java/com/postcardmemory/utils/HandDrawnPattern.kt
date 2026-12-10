package com.postcardmemory.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import java.security.MessageDigest
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 157일차 H·I: 사용자가 그린 작은 무늬 하나. 획마다 0~1 정사각형 안의 점 목록이다.
 * 저장·비교 전에는 [HandDrawnPatternCodec.normalize]로 정규화한다(자동 정형화는 하지 않는다).
 */
data class HandDrawnPatternMotif(
    val strokes: List<List<DoodlePoint>>
) {
    val isEmpty: Boolean get() = strokes.none { it.isNotEmpty() }
    val pointCount: Int get() = strokes.sumOf { it.size }
}

/** 157일차 I: 무늬 해시(내용 식별자)와 그 내용. 화면·출력·캐시가 같은 무늬를 같은 키로 다룬다. */
data class ResolvedHandDrawnPattern(
    val hash: String,
    val motif: HandDrawnPatternMotif
)

/** 157일차 I 입력 제한(초기 구현 기준). 제한에 닿으면 새 입력만 막고 기존 획은 건드리지 않는다. */
object HandDrawnPatternLimits {
    const val MAX_STROKES = 64
    const val MAX_POINTS = 2_000

    /** 정규화 좌표 소수 셋째 자리 = 0~1000 정수 눈금. */
    const val GRID = 1000

    /** 한 획 안에서 앞 점과 이 거리보다 가까운 점은 기록하지 않는다(정규화 좌표). */
    const val MIN_STEP = 0.004f
}

/**
 * 157일차 I: 무늬 파일 형식(머리말·버전 포함)과 내용 해시, Room 참조 문자열.
 *
 * 파일:
 * ```
 * POSTCARD_HAND_MOTIF\t1\t<획 수>\t<점 수>
 * x,y;x,y;...      ← 획 하나당 한 줄, 좌표는 0~1000 정수(= 소수 셋째 자리)
 * ```
 * 해시 = 파일 전체 UTF-8 바이트의 SHA-256(소문자 64자). 같은 그림은 항상 같은 파일·같은 해시가 된다.
 * Room `backgroundPattern`에는 `HAND:<해시>`만 들어간다(스키마 무변경).
 */
object HandDrawnPatternCodec {
    const val HEADER = "POSTCARD_HAND_MOTIF"
    const val VERSION = 1
    const val REFERENCE_PREFIX = "HAND:"

    private val HASH_REGEX = Regex("[0-9a-f]{64}")

    fun isHash(value: String): Boolean = HASH_REGEX.matches(value)

    fun reference(hash: String): String = REFERENCE_PREFIX + hash

    /** `HAND:<64자 소문자 16진수>`일 때만 해시를 돌려준다. 그 밖의 값은 손그림 참조가 아니다. */
    fun hashOf(backgroundPattern: String): String? =
        backgroundPattern
            .takeIf { it.startsWith(REFERENCE_PREFIX) }
            ?.removePrefix(REFERENCE_PREFIX)
            ?.takeIf(::isHash)

    fun isReference(backgroundPattern: String): Boolean = hashOf(backgroundPattern) != null

    private fun quantize(value: Float): Int =
        (value.coerceIn(0f, 1f) * HandDrawnPatternLimits.GRID).roundToInt()

    /**
     * 좌표를 0~1로 막고 소수 셋째 자리로 맞춘 뒤, 앞 점과 [HandDrawnPatternLimits.MIN_STEP]보다 가까운
     * 점은 뺀다(획의 마지막 점은 끝 모양을 지키려고 남긴다). 숫자가 아닌 좌표의 점은 버린다.
     * 곡선 맞춤·도형 보정 같은 정형화는 하지 않는다.
     */
    fun normalize(motif: HandDrawnPatternMotif): HandDrawnPatternMotif {
        val step = HandDrawnPatternLimits.MIN_STEP * HandDrawnPatternLimits.GRID
        val strokes = motif.strokes.mapNotNull { stroke ->
            val grid = stroke
                .filter { it.x.isFinite() && it.y.isFinite() }
                .map { quantize(it.x) to quantize(it.y) }
            if (grid.isEmpty()) return@mapNotNull null
            val kept = mutableListOf(grid.first())
            for (i in 1 until grid.size) {
                val p = grid[i]
                val last = kept.last()
                val far = hypot((p.first - last.first).toDouble(), (p.second - last.second).toDouble()) >= step
                if (far || (i == grid.lastIndex && p != last)) kept += p
            }
            kept.map { (x, y) -> DoodlePoint(x / HandDrawnPatternLimits.GRID.toFloat(), y / HandDrawnPatternLimits.GRID.toFloat()) }
        }
        return HandDrawnPatternMotif(strokes)
    }

    fun fitsLimits(motif: HandDrawnPatternMotif): Boolean =
        motif.strokes.size <= HandDrawnPatternLimits.MAX_STROKES &&
            motif.pointCount <= HandDrawnPatternLimits.MAX_POINTS

    /** 정규화한 뒤 비어 있거나 제한을 넘으면 null(저장하지 않는다). */
    fun encode(motif: HandDrawnPatternMotif): String? {
        val normalized = normalize(motif)
        if (normalized.isEmpty || !fitsLimits(normalized)) return null
        val lines = mutableListOf("$HEADER\t$VERSION\t${normalized.strokes.size}\t${normalized.pointCount}")
        normalized.strokes.forEach { stroke ->
            lines += stroke.joinToString(";") { "${quantize(it.x)},${quantize(it.y)}" }
        }
        return lines.joinToString("\n", postfix = "\n")
    }

    fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** 형식·버전·개수·범위·제한 중 하나라도 맞지 않으면 null. 예외를 던지지 않는다. */
    fun decode(text: String): HandDrawnPatternMotif? = runCatching {
        val lines = text.split("\n").let { if (it.lastOrNull() == "") it.dropLast(1) else it }
        val meta = lines.firstOrNull()?.split("\t") ?: return null
        if (meta.size != 4 || meta[0] != HEADER || meta[1].toIntOrNull() != VERSION) return null
        val strokeCount = meta[2].toInt()
        val pointCount = meta[3].toInt()
        if (strokeCount !in 1..HandDrawnPatternLimits.MAX_STROKES) return null
        if (pointCount !in 1..HandDrawnPatternLimits.MAX_POINTS) return null
        if (lines.size != strokeCount + 1) return null
        val strokes = lines.drop(1).map { line ->
            line.split(";").map { pair ->
                val (x, y) = pair.split(",").also { require(it.size == 2) }.map { it.toInt() }
                require(x in 0..HandDrawnPatternLimits.GRID && y in 0..HandDrawnPatternLimits.GRID)
                DoodlePoint(x / HandDrawnPatternLimits.GRID.toFloat(), y / HandDrawnPatternLimits.GRID.toFloat())
            }
        }
        if (strokes.sumOf { it.size } != pointCount) return null
        HandDrawnPatternMotif(strokes)
    }.getOrNull()
}

/**
 * 157일차 I: 화면용 무늬 층 캐시. (해시·배경색·세기·출력 크기·축척·시작점)이 같으면 한 번 그린
 * 비트맵을 다시 쓴다. 엽서용과 견본용을 따로 만들어 쓴다(개수 상한도 따로).
 *
 * 밀려난 비트맵은 recycle하지 않는다 — Compose가 이미 녹화한 그리기 명령이 아직 참조할 수 있어서,
 * 참조만 끊고 GC에 맡긴다. 저장·공유 exporter는 이 캐시를 쓰지 않고 출력 크기로 직접 그린다.
 */
class HandDrawnPatternLayerCache(private val maxEntries: Int) {
    private data class Key(
        val hash: String,
        val colorArgb: Long,
        val densityBits: Int,
        val widthPx: Int,
        val heightPx: Int,
        val scaleBits: Int,
        val originBits: Int
    )

    private val entries = object : LinkedHashMap<Key, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Bitmap>?): Boolean =
            size > maxEntries
    }

    val size: Int @Synchronized get() = entries.size

    /**
     * 픽셀 공간 (0,0)에서 시작하는 [widthPx]×[heightPx] 층. 층 안에서는 [scale]배 축척 뒤
     * 논리 좌표 [originLogical]만큼 옮겨 [HandDrawnPatternRenderer.draw]로 그린다.
     */
    @Synchronized
    fun layer(
        pattern: ResolvedHandDrawnPattern,
        backgroundColorArgb: Long,
        density: Float,
        widthPx: Int,
        heightPx: Int,
        scale: Float,
        originLogical: Float = 0f
    ): Bitmap? {
        if (widthPx <= 0 || heightPx <= 0) return null
        val key = Key(
            pattern.hash, backgroundColorArgb, density.toRawBits(), widthPx, heightPx,
            scale.toRawBits(), originLogical.toRawBits()
        )
        entries[key]?.let { return it }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.translate(-originLogical, -originLogical)
        HandDrawnPatternRenderer.draw(canvas, pattern.motif, backgroundColorArgb, density)
        entries[key] = bitmap
        return bitmap
    }
}

object HandDrawnPatternRenderer {
    /** 세기 1.0일 때 반복 칸 한 변(논리 좌표). 기존 무늬처럼 세기로 나눠 촘촘함을 바꾼다. */
    const val BASE_TILE_LOGICAL = 220f

    /** 칸 안에서 무늬가 차지하는 비율. 나머지는 이웃 무늬와의 숨 쉴 틈이다. */
    const val MOTIF_FRACTION = 0.72f

    /** 선 굵기(논리 좌표). 세기와 무관하게 고정 — 기존 선 무늬(5f)보다 살짝 굵게 손맛을 남긴다. */
    const val STROKE_LOGICAL = 7f

    /** 칸마다 기울이는 최대 각(도). */
    const val MAX_TILT_DEGREES = 10f

    const val MIN_DENSITY = 0.7f
    const val MAX_DENSITY = 1.5f

    /**
     * 157일차 I: 칸 위치(행·열)만으로 정하는 기울기. 그리는 순서·세기·출력 크기와 무관해서
     * 같은 칸은 언제 어디서 그려도 같은 각도가 된다.
     */
    fun tiltDegrees(row: Int, col: Int): Float {
        var h = (row * 73_856_093) xor (col * 19_349_663) xor 157
        h = (h xor (h ushr 13)) * 1_274_126_177
        h = h xor (h ushr 16)
        val unit = ((h.toLong() and 0xFFFF_FFFFL) % 2001L) / 1000f - 1f
        return unit * MAX_TILT_DEGREES
    }

    /** 세기에 따른 반복 칸 한 변(논리 좌표). */
    fun tileSize(density: Float): Float = BASE_TILE_LOGICAL / density.coerceIn(MIN_DENSITY, MAX_DENSITY)

    /** 엽서 한 장(LOGICAL_SIZE)에 그려지는 칸 수. 성능 확인용. */
    fun tileCount(density: Float): Int {
        var count = 0
        forEachTile(tileSize(density)) { _, _, _, _ -> count++ }
        return count
    }

    private inline fun forEachTile(tile: Float, block: (row: Int, col: Int, x: Float, y: Float) -> Unit) {
        val size = PostcardRenderSpec.LOGICAL_SIZE
        var row = -1
        while (row * tile < size + tile) {
            val offset = if (Math.floorMod(row, 2) == 1) tile / 2f else 0f
            var col = -1
            while (col * tile + offset < size + tile) {
                block(row, col, col * tile + offset, row * tile)
                col++
            }
            row++
        }
    }

    /**
     * 논리 좌표(0~[PostcardRenderSpec.LOGICAL_SIZE]) 캔버스에 무늬를 엇갈림 격자로 반복해 그린다.
     * 색은 기존 배경 무늬와 같은 규칙([PostcardRenderSpec.getPatternColor])을 쓴다.
     */
    fun draw(
        canvas: Canvas,
        motif: HandDrawnPatternMotif,
        backgroundColorArgb: Long,
        density: Float
    ) {
        if (motif.isEmpty) return
        val tile = tileSize(density)
        val motifSize = tile * MOTIF_FRACTION
        val path = motifPath(motif, motifSize)
        val dots = motif.strokes.filter { it.size == 1 }.map { it[0] }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PostcardRenderSpec.getPatternColor(backgroundColorArgb)
            style = Paint.Style.STROKE
            strokeWidth = STROKE_LOGICAL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        forEachTile(tile) { row, col, x, y ->
            canvas.save()
            canvas.translate(x + tile / 2f, y + tile / 2f)
            canvas.rotate(tiltDegrees(row, col))
            canvas.translate(-motifSize / 2f, -motifSize / 2f)
            paint.style = Paint.Style.STROKE
            canvas.drawPath(path, paint)
            if (dots.isNotEmpty()) {
                paint.style = Paint.Style.FILL
                for (d in dots) canvas.drawCircle(d.x * motifSize, d.y * motifSize, STROKE_LOGICAL / 2f, paint)
            }
            canvas.restore()
        }
    }

    /** 획을 중점 2차 곡선으로 이은 경로(점 하나짜리 획은 빼고 따로 점으로 찍는다). 저장 원본은 바꾸지 않는다. */
    internal fun motifPath(motif: HandDrawnPatternMotif, motifSize: Float): Path {
        val path = Path()
        for (stroke in motif.strokes) {
            if (stroke.size < 2) continue
            path.moveTo(stroke[0].x * motifSize, stroke[0].y * motifSize)
            for (i in 1 until stroke.size - 1) {
                val p = stroke[i]
                val n = stroke[i + 1]
                path.quadTo(
                    p.x * motifSize, p.y * motifSize,
                    (p.x + n.x) / 2f * motifSize, (p.y + n.y) / 2f * motifSize
                )
            }
            val last = stroke.last()
            path.lineTo(last.x * motifSize, last.y * motifSize)
        }
        return path
    }
}
