package com.postcardmemory.ui.fandeck

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * 팬덱(색 견본집)의 모양·움직임·누름 판정. Compose와 무관한 순수 계산이라 JVM 테스트로 확인한다.
 * 단위: 길이 dp, 각도 도(화면 기준 시계 방향 +), 시간 ms.
 *
 * 수치는 사용자가 확정한 목업 설정 그대로다:
 * D1 부채꼴, 펼침 각도 75°, 장 간격 28ms, 정착 감쇠비 0.72(살짝 튕김), 굴림 0.75배(묵직하게),
 * 관성 감쇠 0.007/ms, 장 사이 지연 0.28, 끝 저항(고무줄) 지수 0.8·0.5배.
 */

internal const val FAN_DECK_SPREAD_DEG = 75f
internal const val FAN_DECK_STAGGER_MS = 28f
internal const val FAN_DECK_SPRING_OMEGA = 21f
internal const val FAN_DECK_DAMPING = 0.72f
internal const val FAN_DECK_ROLL_RATIO = 0.75f
internal const val FAN_DECK_INERTIA_DECAY_PER_MS = 0.007f
internal const val FAN_DECK_STRIP_LAG = 0.28f
internal const val FAN_DECK_SLOTS = 7
internal const val FAN_DECK_CHIP_FRACTION = 0.64f
internal const val FAN_DECK_MARGIN_DP = 4f
internal const val FAN_DECK_RIVET_DP = 11f
/** 접힘 상태에서 맨 아래 장과 맨 위 장(표지)의 각도. 작은 견본집 아이콘의 두께 표현. */
internal const val FAN_DECK_CLOSED_FIRST_DEG = 2f
internal const val FAN_DECK_CLOSED_SPAN_DEG = 10f
/** 접힐 때 맨 위 장까지 포개진 뒤 아이콘 크기로 줄어들기 시작하는 여유(ms). */
internal const val FAN_DECK_CLOSE_SHRINK_DELAY_MS = 140f

/** 장 종류. 표지는 늘 맨 위(마지막), 나만의 견본지는 표지 바로 앞. */
enum class FanDeckStripKind { COMMON, MINE, COVER }

/** 표지 안 칸 배치(위에서부터 칸 번호). */
internal object FanDeckCoverSlots {
    const val CURRENT_FIRST = 0 // 0~1: 지금 색(두 칸 높이)
    const val CURRENT_TEXT = 2 // 2~3: "지금 #RRGGBB"
    const val INITIAL = 4
    const val INITIAL_TEXT = 5
    const val FREE = 6
}

/**
 * 장 길이·폭·장 수로 정해지는 모양. [stripLength]는 장 끝(바깥)에서 장 아래 끝까지, 회전축은 장 아래에서
 * [FAN_DECK_RIVET_DP] 안쪽 구멍이다.
 */
data class FanDeckLayout(
    val stripWidth: Float,
    val stripLength: Float,
    val count: Int,
    /** 접힌 아이콘의 장 폭·길이 배율(장 자체 좌표에서). */
    val closedScaleX: Float,
    val closedScaleY: Float,
    val lo: Float = 0f,
    val hi: Float = FAN_DECK_SPREAD_DEG
) {
    val margin = FAN_DECK_MARGIN_DP
    val pivotDistance = stripLength - FAN_DECK_RIVET_DP
    val slotHeight = (stripLength * FAN_DECK_CHIP_FRACTION - margin) / FAN_DECK_SLOTS
    val chipWidth = stripWidth - 2 * margin
    val chipHeight = slotHeight - 2f

    /** 회전축에 가장 가까운 칸 안쪽 반지름에서 옆 장에 덮이지 않는 최소 장 간격. */
    val minDelta: Float = run {
        val rInner = pivotDistance - (margin + slotHeight * FAN_DECK_SLOTS)
        val w = stripWidth + 2f
        (asin(min(1f, w / max(w, rInner))) * 180f / PI.toFloat())
    }
    val delta: Float = max((hi - lo) / max(1, count - 1), minDelta)
    /** 끝까지 굴리는 데 필요한 각도. 0이면 굴리지 않아도 다 펼쳐진다. */
    val phiMax: Float = max(0f, (count - 1) * delta - (hi - lo))

    fun closedAngle(i: Int): Float =
        FAN_DECK_CLOSED_FIRST_DEG + FAN_DECK_CLOSED_SPAN_DEG * i / max(1, count - 1)

    /** 장 [i]가 펼침 범위 가운데 오도록 하는 굴림 각도. */
    fun phiCentering(i: Int): Float = (lo + i * delta - (lo + hi) / 2f).coerceIn(0f, phiMax)

    /** 칸 [slot] 윗변(장 좌표, 회전축 = 0, 위쪽 음수). */
    fun slotTop(slot: Int): Float = -pivotDistance + margin + slot * slotHeight
}

/** 펼침·접힘·굴림 상태. [step]을 프레임마다 부르면 각 장의 각도가 스프링으로 따라간다. */
class FanDeckMotion(layout: FanDeckLayout) {
    var layout: FanDeckLayout = layout
        private set
    var angles = FloatArray(layout.count) { layout.closedAngle(it) }
        private set
    private var velocities = FloatArray(layout.count)
    private var switchAt = FloatArray(layout.count)
    var isOpen = false
        private set
    var phi = 0f
        private set
    var phiVelocity = 0f
        private set
    /** 0 = 아이콘 크기, 1 = 펼친 크기. */
    var sizeProgress = 0f
        private set
    private var sizeVelocity = 0f
    private var closeShrinkAt = 0f
    var clockMs = 0f
        private set
    var reduceMotion = false

    var isDragging = false
        private set
    private var grabIndex: Int? = null
    private var dragPhiStart = 0f
    private var dragAccumulated = 0f

    /** 장 수가 바뀌면(나만의 견본지가 한 장 늘거나 줄면) 상태를 유지한 채 새 장 수로 맞춘다. */
    fun updateLayout(next: FanDeckLayout) {
        if (next == layout) return
        val countChanged = next.count != layout.count
        layout = next
        if (countChanged) {
            angles = FloatArray(next.count)
            velocities = FloatArray(next.count)
            switchAt = FloatArray(next.count)
        }
        phi = phi.coerceIn(0f, next.phiMax)
        for (i in 0 until next.count) {
            if (countChanged) {
                angles[i] = target(i)
                velocities[i] = 0f
            }
        }
    }

    fun target(i: Int): Float {
        val l = layout
        val openMode = if (clockMs >= switchAt[i]) isOpen else !isOpen
        if (!openMode) return l.closedAngle(i)
        val raw = l.lo + i * l.delta - phi
        return when {
            raw < l.lo -> l.lo - min((l.lo - raw) / l.delta, 4f) * 0.3f
            raw > l.hi -> l.hi + min((raw - l.hi) / l.delta, 4f) * 0.8f
            else -> raw
        }
    }

    /**
     * 펼치기/접기. 펼칠 때는 아래 장부터, 접을 때는 위 장부터 [FAN_DECK_STAGGER_MS]씩 늦게 출발한다.
     * 움직이는 도중에 다시 불러도 각 장이 지금 각도·속도에서 새 목표로 이어 간다.
     * [focusStrip]: 펼칠 때 가운데 둘 장(지금 색이 있는 장).
     */
    fun toggle(open: Boolean, focusStrip: Int? = null) {
        if (isOpen == open) return
        isOpen = open
        val n = layout.count
        if (open) {
            phi = focusStrip?.let { layout.phiCentering(it) } ?: phi.coerceIn(0f, layout.phiMax)
            phiVelocity = 0f
        }
        for (i in 0 until n) {
            val order = if (open) i else n - 1 - i
            switchAt[i] = if (reduceMotion) 0f else clockMs + order * FAN_DECK_STAGGER_MS
        }
        closeShrinkAt = if (open || reduceMotion) 0f else clockMs + (n - 1) * FAN_DECK_STAGGER_MS + FAN_DECK_CLOSE_SHRINK_DELAY_MS
        if (reduceMotion) snapToTargets()
    }

    fun snapToTargets() {
        for (i in 0 until layout.count) {
            angles[i] = target(i)
            velocities[i] = 0f
        }
        sizeProgress = if (isOpen) 1f else 0f
        sizeVelocity = 0f
    }

    /** 굴림 시작. [grab]은 손가락이 닿은 장(장 사이 지연의 기준). */
    fun beginDrag(grab: Int?) {
        isDragging = true
        grabIndex = grab
        dragPhiStart = phi
        dragAccumulated = 0f
        phiVelocity = 0f
    }

    /**
     * 손가락이 회전축 둘레로 돈 각도 변화(시계 방향 +). ±180° 경계를 넘을 때 튀지 않도록 호출 쪽이
     * [wrapAngleDelta]로 감싼 값을 넘긴다. 시계 반대로 돌리면 뒤쪽 장이 나온다.
     */
    fun dragBy(fingerDeltaDeg: Float) {
        dragAccumulated += fingerDeltaDeg
        val p = dragPhiStart - dragAccumulated * FAN_DECK_ROLL_RATIO
        val max = layout.phiMax
        phi = when {
            p < 0f -> -((-p).pow(0.8f)) * 0.5f
            p > max -> max + (p - max).pow(0.8f) * 0.5f
            else -> p
        }
    }

    /** 손을 뗌. [phiVelocityPerMs]는 최근 90ms의 굴림 속도. 동작 줄이기면 관성 없이 멈춘다. */
    fun endDrag(phiVelocityPerMs: Float) {
        isDragging = false
        phiVelocity = if (reduceMotion) 0f else phiVelocityPerMs
    }

    /** 굴림 위치를 바로 옮긴다(접근성 '다음 장/이전 장'). 각 장은 스프링으로 따라간다. */
    fun rollTo(target: Float) {
        phiVelocity = 0f
        phi = target.coerceIn(0f, layout.phiMax)
    }

    /** 굴러가던 견본집을 손가락으로 멈춘다. */
    fun stopInertia() {
        phiVelocity = 0f
    }

    /** 한 프레임 진행. 아직 움직이면 true. */
    fun step(dtMs: Float): Boolean {
        val dt = dtMs.coerceIn(0f, 32f)
        clockMs += dt
        var moving = false
        val l = layout
        if (!isDragging && phiVelocity != 0f) {
            phi += phiVelocity * dt
            phiVelocity *= exp(-FAN_DECK_INERTIA_DECAY_PER_MS * dt)
            if (abs(phiVelocity) < 0.002f) phiVelocity = 0f
            moving = true
        }
        if (!isDragging) {
            val c = phi.coerceIn(0f, l.phiMax)
            if (abs(c - phi) > 0.01f) {
                phi += (c - phi) * (1f - exp(-dt / 70f))
                if ((phi < 0f && phiVelocity < 0f) || (phi > l.phiMax && phiVelocity > 0f)) phiVelocity *= 0.5f
                moving = true
            } else {
                phi = c
            }
        }
        val substeps = ceil(dt / 4f).toInt().coerceAtLeast(1)
        val h = dt / 1000f / substeps
        val lagActive = (isDragging || phiVelocity != 0f) && grabIndex != null
        for (i in 0 until l.count) {
            val t = target(i)
            if (reduceMotion) {
                angles[i] = t
                velocities[i] = 0f
                continue
            }
            val lagF = if (lagActive) 1f / (1f + FAN_DECK_STRIP_LAG * abs(i - grabIndex!!)) else 1f
            val w = FAN_DECK_SPRING_OMEGA * lagF
            var a = angles[i]
            var v = velocities[i]
            repeat(substeps) {
                val acc = w * w * (t - a) - 2f * FAN_DECK_DAMPING * w * v
                v += acc * h
                a += v * h
            }
            if (abs(t - a) > 0.02f || abs(v) > 0.05f) {
                moving = true
                angles[i] = a
                velocities[i] = v
            } else {
                angles[i] = t
                velocities[i] = 0f
            }
            if (clockMs < switchAt[i]) moving = true
        }
        val sizeTarget = if (isOpen) 1f else if (clockMs >= closeShrinkAt) 0f else 1f
        if (reduceMotion) {
            sizeProgress = sizeTarget
            sizeVelocity = 0f
        } else {
            val w = FAN_DECK_SPRING_OMEGA * 1.3f
            repeat(substeps) {
                val acc = w * w * (sizeTarget - sizeProgress) - 2f * w * sizeVelocity
                sizeVelocity += acc * h
                sizeProgress += sizeVelocity * h
            }
            if (abs(sizeTarget - sizeProgress) > 0.001f) moving = true else {
                sizeProgress = sizeTarget
                sizeVelocity = 0f
            }
        }
        if (!isOpen && clockMs < closeShrinkAt) moving = true
        return moving
    }

    /** 모든 장이 목표에 멈췄고 접힘이면 아이콘 크기까지 줄었는지. */
    fun isSettled(): Boolean =
        !isDragging && phiVelocity == 0f &&
            (0 until layout.count).all { clockMs >= switchAt[it] && abs(angles[it] - target(it)) < 0.05f && velocities[it] == 0f } &&
            sizeProgress == (if (isOpen) 1f else 0f)

    fun scaleX(): Float = layout.closedScaleX + (1f - layout.closedScaleX) * sizeProgress
    fun scaleY(): Float = layout.closedScaleY + (1f - layout.closedScaleY) * sizeProgress
}

/** 회전축에서 본 손가락 각도(위쪽 0°, 시계 방향 +). */
fun fingerAngleDeg(dx: Float, dy: Float): Float = (atan2(dx, -dy) * 180f / PI.toFloat())

/** 두 각도 차이를 -180~180으로 감싼다(경계에서 역회전·도약 방지). */
fun wrapAngleDelta(d: Float): Float {
    var x = d
    while (x > 180f) x -= 360f
    while (x < -180f) x += 360f
    return x
}

/** 화면 점(회전축 기준 dx, dy)을 장 [angleDeg]·배율의 장 좌표로. */
fun toStripLocal(dx: Float, dy: Float, angleDeg: Float, scaleX: Float, scaleY: Float): Pair<Float, Float> {
    val r = -angleDeg * PI.toFloat() / 180f
    val rx = dx * cos(r) - dy * sin(r)
    val ry = dx * sin(r) + dy * cos(r)
    return (rx / scaleX) to (ry / scaleY)
}

/** 장 좌표 → 화면 점(회전축 기준). */
fun fromStripLocal(lx: Float, ly: Float, angleDeg: Float, scaleX: Float, scaleY: Float): Pair<Float, Float> {
    val r = angleDeg * PI.toFloat() / 180f
    val x = lx * scaleX
    val y = ly * scaleY
    return (x * cos(r) - y * sin(r)) to (x * sin(r) + y * cos(r))
}

/** 점이 맨 위에 보이는 장. 위 장(인덱스 큰 장)부터 확인하므로 가려진 장은 잡히지 않는다. */
fun topStripAt(motion: FanDeckMotion, dx: Float, dy: Float): Int? {
    val l = motion.layout
    val sx = motion.scaleX()
    val sy = motion.scaleY()
    for (i in l.count - 1 downTo 0) {
        val (lx, ly) = toStripLocal(dx, dy, motion.angles[i], sx, sy)
        if (lx >= -l.stripWidth / 2 && lx <= l.stripWidth / 2 && ly >= -l.pivotDistance && ly <= FAN_DECK_RIVET_DP) return i
    }
    return null
}

/**
 * 맨 위 장 안에서 칸 번호. 칸과 칸 사이 틈·장 양옆 인쇄 여백까지 그 칸의 누름 영역으로 넓히되(작은 칸 보완),
 * 판정은 늘 맨 위 장 안에서만 하므로 옆 장의 색이 대신 잡히지 않는다.
 */
fun slotAt(layout: FanDeckLayout, localY: Float): Int? {
    val k = floor((localY - layout.slotTop(0)) / layout.slotHeight).toInt()
    return if (k in 0 until FAN_DECK_SLOTS) k else null
}
