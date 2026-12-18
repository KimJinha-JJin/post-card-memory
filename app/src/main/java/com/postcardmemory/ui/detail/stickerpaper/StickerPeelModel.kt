package com.postcardmemory.ui.detail.stickerpaper

import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * 종이 스티커를 떼는 계산(165일차 실험에서 승인 → 166일차 정식 사진 스티커에 사용). 승인된 목업
 * docs/ai/mockups/day165-sticker-peel-motion/motion.js의 수식과 조작 정책을 그대로 옮겼다.
 * 화면·자원·저장과 무관한 순수 계산이라 JVM에서 원본 수치와 대조할 수 있다.
 *
 * 좌표: 장면은 280×282, 딸기 한 장은 중심 기준 ±80. u는 떼는 방향(오른쪽 아래 붉은 끝이 +),
 * v는 그와 직각인 폭 방향이다.
 */
internal object StickerPeelGeometry {
    const val SCENE_W = 280f
    const val SCENE_H = 282f
    const val CENTER_X = 201f
    const val CENTER_Y = 103f
    const val HALF = 80
    const val SPAN = HALF * 2
    const val ANGLE = 1.05
    val COS = cos(ANGLE)
    val SIN = sin(ANGLE)

    /** 이 폭을 넘으면 박리선이 더 기울지 않는다 — 박리선은 ±80과 ±45 네 점으로 정확히 그려진다. */
    const val SKEW_LIMIT = 45.0

    fun alongPeel(x: Double, y: Double) = x * COS + y * SIN

    fun acrossPeel(x: Double, y: Double) = -x * SIN + y * COS

    /** 폭 [across] 자리에서 아직 붙어 있는 부분이 끝나는 u. 고정 영역·들린 영역이 모두 이 값 하나를 쓴다. */
    fun boundary(progress: Double, across: Double, lean: Double, span: StickerPeelSpan = StickerPeelSpan.SHEET): Double {
        val skew = (across / SKEW_LIMIT).coerceIn(-1.0, 1.0)
        return span.from - span.travel * progress + sin(PI * progress) * (5 * skew + lean * skew)
    }

    /** 마지막 6%에서 종이가 이형지에서 완전히 떨어지는 정도(0~1). */
    fun release(progress: Double) = ((progress - .94) / .06).coerceIn(0.0, 1.0)

    fun radius(across: Double, lean: Double) = 18 + (across / 16).coerceIn(-2.0, 2.0) + lean * .22

    /** 박리선에서 [length]만큼 떨어진 종이의 기울기(rad). */
    fun turn(length: Double, radius: Double) =
        min(1.92, length / radius) - ((length - 54) / 38).coerceIn(0.0, 1.0) * .63
}

/** 떼는 방향으로 종이가 놓인 범위. 크기가 다른 스티커도 끝에서 끝까지 떼어지게 한다. */
internal data class StickerPeelSpan(val from: Double, val travel: Double, val gripFrom: Double, val handTravel: Double) {
    companion object {
        /** 승인된 딸기 용지의 값. */
        val SHEET = StickerPeelSpan(from = 58.0, travel = 121.0, gripFrom = 36.0, handTravel = 118.0)

        fun of(surface: StickerPeelSurface): StickerPeelSpan {
            val length = surface.alongMax - surface.alongMin
            val travel = length + 12
            return StickerPeelSpan(surface.alongMax + 3, travel, surface.alongMax - length * .45, travel - 3)
        }
    }
}

/** 종이가 굽는 모양. 곡면·그림자 계산([StickerPeelSurface])은 떼기와 붙이기가 같이 쓰고 이 모양만 다르다. */
internal interface StickerBend {
    /** 폭 [across] 자리에서 바닥에 붙어 있는 부분이 끝나는 u. */
    fun root(across: Double): Double

    fun radius(across: Double): Double

    /** [root]에서 종이 길이로 [length]만큼 떨어진 곳의 기울기(rad). */
    fun turn(length: Double, radius: Double): Double

    /** 종이 전체가 바닥에서 떠 있을 때의 옆 이동과 높이. */
    val slide: Double
    val height: Double

    /** 인쇄면 밝기 = [ambient] + [facing]×(위를 보는 정도) + [rising]×(빛 쪽으로 선 정도). */
    val ambient: Double
    val facing: Double
    val rising: Double
}

internal class StickerPeelBend(
    private val progress: Double,
    private val lean: Double,
    private val span: StickerPeelSpan = StickerPeelSpan.SHEET
) : StickerBend {
    private val release = StickerPeelGeometry.release(progress)
    override val slide = -release * 5
    override val height = release * 3
    override val ambient = .72
    override val facing = .28
    override val rising = .23

    override fun root(across: Double) = StickerPeelGeometry.boundary(progress, across, lean, span)

    override fun radius(across: Double) = StickerPeelGeometry.radius(across, lean)

    override fun turn(length: Double, radius: Double) = StickerPeelGeometry.turn(length, radius)
}

/**
 * 들린 종이의 인쇄면·접착면([face])과 그림자([shade])를 화소로 펼친다. 배열은 한 번만 만들어 계속 쓴다.
 *
 * @param scale 1단위당 화소 수(목업은 2, 앱 인쇄면은 4)
 * @param print 떼는 방향으로 돌려 둔 인쇄면. ARGB(알파 미리 곱하지 않음), 한 변 160×scale
 */
internal class StickerPeelSurface(private val scale: Int, private val print: IntArray) {
    val size = StickerPeelGeometry.SPAN * scale
    val face = IntArray(size * size)

    /** 흐리기까지 끝난 그림자 알파. 목업과 같은 밀도([SHADE_SCALE])이고 번질 자리로 사방 [SHADE_PAD]를 더 둔다. */
    val shade = ByteArray(SHADE_SIZE * SHADE_SIZE)
    private val rawShade = FloatArray(SHADE_SIZE * SHADE_SIZE)
    private val blurPass = FloatArray(SHADE_SIZE * SHADE_SIZE)

    // 이번 프레임에 그림자가 놓인 범위. 흐리기는 이 주변만 한다
    private var shadeTop = 0
    private var shadeBottom = -1
    private var shadeLeft = 0
    private var shadeRight = -1

    // 줄마다 계산이 독립이라 묶음으로 나눠 여러 코어가 함께 한다. 묶음은 그림자 줄을 서로 나눠 갖지 않는 폭이다
    private val band = BAND_UNITS * scale
    private val bands = size / band
    private val bandShade = IntArray(bands * 4)

    private val first = IntArray(size) { size }
    private val last = IntArray(size) { -1 }

    /** 종이가 있는 줄 범위 — 이 밖은 항상 비어 있다. */
    val firstRow: Int
    val lastRow: Int

    /** 인쇄면이 떼는 방향으로 차지하는 u 범위. */
    val alongMin: Double
    val alongMax: Double

    init {
        require(print.size == size * size)
        for (row in 0 until size) for (col in 0 until size) {
            if (print[row * size + col] ushr 24 != 0) {
                first[row] = min(first[row], col)
                last[row] = col
            }
        }
        firstRow = last.indexOfFirst { it >= 0 }
        lastRow = last.indexOfLast { it >= 0 }
        require(firstRow >= 0) { "빈 인쇄면" }
        alongMin = first.min().toDouble() / scale - StickerPeelGeometry.HALF
        alongMax = (last.max() + 1).toDouble() / scale - StickerPeelGeometry.HALF
    }

    /** 중심 기준 좌표가 반칼 안쪽인지. 윤곽은 인쇄면 알파 하나만 기준으로 삼는다. */
    fun contains(x: Double, y: Double): Boolean {
        val col = floor((StickerPeelGeometry.alongPeel(x, y) + StickerPeelGeometry.HALF) * scale).toInt()
        val row = floor((StickerPeelGeometry.acrossPeel(x, y) + StickerPeelGeometry.HALF) * scale).toInt()
        return col in 0 until size && row in 0 until size && print[row * size + col] ushr 24 > 127
    }

    fun fold(progress: Double, lean: Double) = fold(StickerPeelBend(progress, lean))

    fun fold(bend: StickerBend) {
        face.fill(0)
        rawShade.fill(0f)
        shadeTop = SHADE_SIZE
        shadeBottom = -1
        shadeLeft = SHADE_SIZE
        shadeRight = -1
        IntStream.range(firstRow / band, lastRow / band + 1).parallel().forEach { foldBand(bend, it) }
        for (i in firstRow / band..lastRow / band) {
            shadeTop = min(shadeTop, bandShade[i * 4])
            shadeBottom = max(shadeBottom, bandShade[i * 4 + 1])
            shadeLeft = min(shadeLeft, bandShade[i * 4 + 2])
            shadeRight = max(shadeRight, bandShade[i * 4 + 3])
        }
        blurShade()
    }

    private fun foldBand(bend: StickerBend, index: Int) {
        var shadeTop = SHADE_SIZE
        var shadeBottom = -1
        var shadeLeft = SHADE_SIZE
        var shadeRight = -1
        val half = StickerPeelGeometry.HALF
        val step = 1.0 / scale
        for (row in max(firstRow, index * band)..min(lastRow, (index + 1) * band - 1)) {
            if (last[row] < 0) continue
            val across = row * step - half
            val root = bend.root(across)
            val radius = bend.radius(across)
            val start = ceil((root + half) * scale).toInt()
            val line = row * size
            val shadeLine = (row * SHADE_SCALE / scale + SHADE_PAD) * SHADE_SIZE
            var x = start * step - half + bend.slide
            var z = bend.height
            var turn = 0.0
            var normal = 1.0
            var lift = 0.0
            var bent = 0.0
            var bendCos = 1.0
            var bendSin = 0.0
            // 단위 접선을 이어 붙이므로 말려도 인쇄 길이가 늘거나 줄지 않는다
            for (col in start..last[row]) {
                val nextTurn = bend.turn(col * step - half - root, radius)
                if (col == start) {
                    normal = cos(nextTurn)
                    lift = sin(nextTurn)
                } else if (nextTurn != turn) {
                    // 굽는 정도가 일정한 구간은 직전 방향을 같은 각도만큼 돌려 잇는다(칸마다 삼각함수를 부르지 않음)
                    if (abs(nextTurn - turn - bent) > 1e-12) {
                        bent = nextTurn - turn
                        bendCos = cos(bent)
                        bendSin = sin(bent)
                    }
                    val turned = normal * bendCos - lift * bendSin
                    lift = lift * bendCos + normal * bendSin
                    normal = turned
                }
                turn = nextTurn
                val nextX = x + normal * step
                val nextZ = z + lift * step
                // 완전히 떨어질 때 시작점이 왼쪽 여백(화소 밖)일 수 있다 — 그 자리엔 인쇄면이 없다
                val pixel = if (col >= first[row]) print[line + col] else 0
                val alpha = pixel ushr 24
                if (alpha != 0) {
                    val from = jsRound((x + half) * scale)
                    val to = jsRound((nextX + half) * scale)
                    val left = max(0, min(from, to))
                    val right = min(size, max(from, to))
                    if (left < right) {
                        val color = lit(pixel, alpha, normal, lift, bend)
                        for (j in left until right) face[line + j] = color
                    }
                    if (z > .04) {
                        val a = jsRound((x + half + z * .65) * SHADE_SCALE)
                        val b = jsRound((nextX + half + nextZ * .65) * SHADE_SCALE)
                        val value = (alpha * .37 / (1 + z * .06)).toFloat()
                        val shadeFrom = max(0, min(a, b))
                        val shadeTo = min(SHADE_SIZE - 2 * SHADE_PAD, max(a, b))
                        if (shadeFrom < shadeTo) {
                            for (j in shadeFrom until shadeTo) {
                                val at = shadeLine + SHADE_PAD + j
                                if (value > rawShade[at]) rawShade[at] = value
                            }
                            shadeTop = min(shadeTop, shadeLine / SHADE_SIZE)
                            shadeBottom = max(shadeBottom, shadeLine / SHADE_SIZE)
                            shadeLeft = min(shadeLeft, SHADE_PAD + shadeFrom)
                            shadeRight = max(shadeRight, SHADE_PAD + shadeTo - 1)
                        }
                    }
                }
                x = nextX
                z = nextZ
            }
        }
        bandShade[index * 4] = shadeTop
        bandShade[index * 4 + 1] = shadeBottom
        bandShade[index * 4 + 2] = shadeLeft
        bandShade[index * 4 + 3] = shadeRight
    }

    private fun lit(pixel: Int, alpha: Int, normal: Double, lift: Double, bend: StickerBend): Int {
        val r: Double
        val g: Double
        val b: Double
        if (normal < 0) { // 뒤집힌 접착면
            val k = .86 - .13 * normal
            r = 246 * k
            g = 235 * k
            b = 211 * k
        } else {
            val k = bend.ambient + bend.facing * normal + bend.rising * lift
            r = (pixel shr 16 and 255) * k
            g = (pixel shr 8 and 255) * k
            b = (pixel and 255) * k
        }
        return (alpha shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }

    /** 가로·세로로 나눈 가우스 흐리기. 여백이 흐림 반경과 같아 배열 밖을 읽지 않는다. */
    private fun blurShade() {
        shade.fill(0)
        if (shadeBottom < 0) return
        blurPass.fill(0f)
        eachRow(shadeTop, shadeBottom) { row ->
            val line = row * SHADE_SIZE
            for (from in line + shadeLeft..line + shadeRight) {
                val value = rawShade[from]
                if (value == 0f) continue
                for (k in 0..2 * SHADE_PAD) blurPass[from + k - SHADE_PAD] += value * KERNEL[k]
            }
        }
        eachRow(shadeTop - SHADE_PAD, shadeBottom + SHADE_PAD) { row ->
            val firstK = max(0, shadeTop - row + SHADE_PAD)
            val lastK = min(2 * SHADE_PAD, shadeBottom - row + SHADE_PAD)
            for (col in shadeLeft - SHADE_PAD..shadeRight + SHADE_PAD) {
                var at = (row + firstK - SHADE_PAD) * SHADE_SIZE + col
                var sum = 0f
                for (k in firstK..lastK) {
                    sum += blurPass[at] * KERNEL[k]
                    at += SHADE_SIZE
                }
                shade[row * SHADE_SIZE + col] = (sum + .5f).toInt().toByte()
            }
        }
    }

    private inline fun eachRow(from: Int, to: Int, crossinline work: (Int) -> Unit) {
        IntStream.rangeClosed(from / BLUR_BAND, to / BLUR_BAND).parallel().forEach { i ->
            for (row in max(from, i * BLUR_BAND)..min(to, (i + 1) * BLUR_BAND - 1)) work(row)
        }
    }

    companion object {
        private const val BAND_UNITS = 10
        private const val BLUR_BAND = 32
        const val SHADE_SCALE = 2
        const val SHADE_PAD = 6
        const val SHADE_SIZE = StickerPeelGeometry.SPAN * SHADE_SCALE + 2 * SHADE_PAD

        /** 목업의 blur(2px)와 같은 표준편차 2화소. */
        private val KERNEL = FloatArray(2 * SHADE_PAD + 1) { exp(-(it - SHADE_PAD) * (it - SHADE_PAD) / 8f) }
            .let { raw -> val total = raw.sum(); FloatArray(raw.size) { raw[it] / total } }

        private fun jsRound(v: Double) = floor(v + .5).toInt()

        private fun channel(v: Double) = min(255, (v + .5).toInt())
    }
}

/**
 * 손 입력 → 박리 진행 상태. 목업의 조작 정책 그대로: 붉은 끝만 잡을 수 있고, 잡은 손가락 하나만 따라가며,
 * 다 떼기 전에 놓으면 처음으로 돌아간다. 좌표는 스티커 중심 기준 장면 단위다.
 */
internal class StickerPeelSession(private val span: StickerPeelSpan = StickerPeelSpan.SHEET) {
    var progress = 0.0
        private set
    var lean = 0.0
        private set
    var target = 0.0
        private set
    private var targetLean = 0.0

    /** 끝까지 떼어 안정된 상태. 초기화 전에는 다시 잡히지 않는다. */
    var complete = false
        private set

    /** 완전 박리로 넘어간 횟수 — 한 번 떼는 동안 한 번만 는다. */
    var completions = 0
        private set

    private var gripId: Long? = null
    private var gripX = 0.0
    private var gripY = 0.0
    val held get() = gripId != null
    val moving get() = progress != target || lean != targetLean || (target == 1.0 && !complete)

    fun press(id: Long, x: Double, y: Double, onSticker: Boolean): Boolean {
        if (held || complete || target == 1.0 || progress > 0) return false
        if (!onSticker || StickerPeelGeometry.alongPeel(x, y) < span.gripFrom) return false
        gripId = id
        gripX = x
        gripY = y
        target = GRIP_LIFT
        return true
    }

    fun drag(id: Long, x: Double, y: Double) {
        if (gripId != id || complete || target == 1.0) return
        val dx = x - gripX
        val dy = y - gripY
        target = (GRIP_LIFT - StickerPeelGeometry.alongPeel(dx, dy) / span.handTravel).coerceIn(0.0, 1.0)
        targetLean = (StickerPeelGeometry.acrossPeel(dx, dy) * .19).coerceIn(-5.0, 5.0)
    }

    fun lift(id: Long) {
        if (gripId != id) return
        gripId = null
        if (target != 1.0) goBack()
    }

    /** 터치 취소·화면 이탈. 이미 다 뗀 스티커는 되돌리지 않는다. */
    fun cancel() {
        if (!held) return
        gripId = null
        if (!complete) goBack()
    }

    private fun goBack() {
        target = 0.0
        targetLean = 0.0
    }

    fun reset() {
        gripId = null
        complete = false
        progress = 0.0
        lean = 0.0
        goBack()
    }

    /** 한 프레임 진행. 더 움직일 것이 남았으면 true. */
    fun advance(dtMs: Double, reducedMotion: Boolean = false): Boolean {
        val weight = if (reducedMotion) 1.0 else 1 - exp(-min(MAX_FRAME_MS, dtMs) / SETTLE_MS)
        progress += (target - progress) * weight
        lean += (targetLean - lean) * weight
        if (abs(progress - target) < .003) progress = target
        if (abs(lean - targetLean) < .05) lean = targetLean
        if (progress == 1.0 && lean == targetLean && !complete) {
            complete = true
            completions++
        }
        return moving
    }

    companion object {
        const val GRIP_LIFT = .055
        const val SETTLE_MS = 24.0
        const val MAX_FRAME_MS = 45.0
        const val FIRST_FRAME_MS = 16.0
    }
}
